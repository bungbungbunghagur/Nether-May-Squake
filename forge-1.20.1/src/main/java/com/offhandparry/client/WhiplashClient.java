package com.offhandparry.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;
import com.offhandparry.net.WhiplashSpawnPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * Draws the whiplash as a fishing rod would be drawn: a thin line from the throwing player's hand to
 * a bobbing float, the vanilla fishing hook texture, thrown out to whatever the spear caught.
 *
 * <p>The bob is really thrown: it takes the flight the server gave it to reach its target, that
 * target is drawn travelling on the line, and only once the winch is done does the bob come back to
 * the hand - which is also when the first-person arm reels in.</p>
 */
public final class WhiplashClient {
	/** Vanilla's own bob, off the same texture the fishing rod uses. */
	private static final ResourceLocation BOB_TEXTURE =
			ResourceLocation.withDefaultNamespace("textures/entity/fishing_hook.png");
	private static final RenderType BOB_TYPE = RenderType.entityCutout(BOB_TEXTURE);
	private static final RenderType LINE_TYPE = RenderType.lineStrip();
	/** The line is pale rather than vanilla's near-black, so it reads as a whiplash in a fight. */
	private static final int LINE_COLOR = 0xFFE4E4E4;
	/** How long the bob takes to come home once the winch lets go, matching the arm's reel. */
	private static final long REEL_MILLIS = ArmType.WHIPLASH_REEL_TICKS * 50L;
	/** Segments the line is drawn in, so it can sag the way a fishing line does. */
	private static final int SEGMENTS = 16;

	private static final Map<Integer, Chain> CHAINS = new HashMap<>();

	private WhiplashClient() {
	}

	public static void register() {
		MinecraftForge.EVENT_BUS.addListener(WhiplashClient::onClientTick);
		MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, WhiplashClient::onRenderLevel);
	}

	public static void onSpawn(WhiplashSpawnPayload payload) {
		Minecraft client = Minecraft.getInstance();

		// Only the local player's throw drives the first-person arm out.
		if (client.player != null && payload.shooter() == client.player.getId()) {
			OffhandParryClient.onWhiplashChain(payload.end(), payload.attached(), payload.flightMillis());
		}

		if (payload.end()) {
			Chain chain = CHAINS.get(payload.shooter());

			if (chain != null) {
				chain.beginReel(System.currentTimeMillis());
				// The winch has the spear: the throw sound stops here rather than running on.
				chain.stopThrowSound(client);
			}

			return;
		}

		long now = System.currentTimeMillis();
					Chain chain = new Chain(payload.target(),
				new Vec3(payload.x(), payload.y(), payload.z()),
				now, Math.max(1L, payload.flightMillis()),
				now + payload.durationMillis(), payload.hitSurface());

		CHAINS.put(payload.shooter(), chain);

		Entity shooter = client.level == null ? null : client.level.getEntity(payload.shooter());

		if (shooter != null) {
			chain.startThrowSound(client, shooter);
		}
	}

	/** The thrower cut the whiplash: the bob goes now, without the reel home. */
	public static void cancelLocal() {
		Minecraft client = Minecraft.getInstance();

		if (client.player != null) {
			Chain chain = CHAINS.remove(client.player.getId());

			if (chain != null) {
				chain.stopThrowSound(client);
			}
		}
	}

	/** Drops any bob that has finished coming home, in case its removal never arrived. */
	private static void onClientTick(ClientTickEvent event) {
		if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
			return;
		}
		if (CHAINS.isEmpty()) {
			return;
		}

		long now = System.currentTimeMillis();
		Minecraft client = Minecraft.getInstance();
		Iterator<Map.Entry<Integer, Chain>> chains = CHAINS.entrySet().iterator();
		ClientLevel level = client.level;

		while (chains.hasNext()) {
			Map.Entry<Integer, Chain> entry = chains.next();
			Chain chain = entry.getValue();
			Entity shooter = level == null ? null : level.getEntity(entry.getKey());

			// The spear has reached whatever it was thrown at, so the throw is over and the winch
			// takes it from here - a whiff reels home from the same moment.
			if (chain.flightOver(now)) {
				chain.stopThrowSound(client);

				// The hook has reached the block it struck: clink on the hook itself.
				if (chain.hitSurface && !chain.clinkPlayed) {
					chain.clinkPlayed = true;
					Vec3 tip = chain.tip(level);
					playClink(client, tip);
				}
			}

			if (shooter == null || (chain.reeling() && now > chain.reelAt + REEL_MILLIS)
					|| now > chain.outUntil + REEL_MILLIS + 1000L) {
				chain.stopThrowSound(client);
				chains.remove();
			}
		}
	}

	private static void onRenderLevel(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
				|| CHAINS.isEmpty()) {
			return;
		}

		ClientLevel level = Minecraft.getInstance().level;

		if (level == null) {
			return;
		}

		Vec3 camera = event.getCamera().getPosition();
		PoseStack pose = event.getPoseStack();
		MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();

		pose.pushPose();
		pose.translate(-camera.x, -camera.y, -camera.z);

		long now = System.currentTimeMillis();

		// 1.20.1's buffer source shares one builder for render types that are not fixed, and
		// fetching a second buffer flushes and reformats the first one. Draw all lines first,
		// then the bobs and held items, so each buffer is used before the next one is fetched.
		VertexConsumer lines = buffers.getBuffer(LINE_TYPE);

		for (Map.Entry<Integer, Chain> entry : CHAINS.entrySet()) {
			Entity shooter = level.getEntity(entry.getKey());

			if (shooter == null) {
				continue;
			}

			Chain chain = entry.getValue();
			Vec3 hand = handPosition(shooter, event);
			Vec3 tip = chain.tip(level);
			Vec3 at = chain.bobAt(now, hand, tip);

			if (at == null) {
				continue;
			}

			// The line hangs between the bob and the hand exactly as a fishing line does.
			PoseStack.Pose matrix = pose.last();

			for (int i = 0; i < SEGMENTS; i++) {
				line(lines, matrix, sag(at, hand, i / (float) SEGMENTS),
						sag(at, hand, (i + 1) / (float) SEGMENTS));
			}
		}

		buffers.endBatch(LINE_TYPE);

		for (Map.Entry<Integer, Chain> entry : CHAINS.entrySet()) {
			Entity shooter = level.getEntity(entry.getKey());

			if (shooter == null) {
				continue;
			}

			Chain chain = entry.getValue();
			Vec3 hand = handPosition(shooter, event);
			Vec3 tip = chain.tip(level);
			Vec3 at = chain.bobAt(now, hand, tip);

			if (at == null) {
				continue;
			}

			VertexConsumer bob = buffers.getBuffer(BOB_TYPE);
			bob(bob, pose, event, at);
			hookedItem(pose, event, buffers, level, shooter, at);
		}

		pose.popPose();
		buffers.endBatch();
	}

	/** Plays the hook's clink at the hook position, not at the player. */
	private static void playClink(Minecraft client, Vec3 at) {
		client.getSoundManager().play(new SimpleSoundInstance(
				OffhandParry.WHIPLASH_CLINK.get().getLocation(),
				SoundSource.PLAYERS,
				1.0F,
				1.0F,
				RandomSource.create(),
				false,
				0,
				SoundInstance.Attenuation.LINEAR,
				at.x,
				at.y,
				at.z,
				false
		));
	}

	/**
	 * The thrower's offhand item rides the bob, so the held item leaves the hand and flies out on
	 * the line the way ULTRAKILL's whiplash spear does.
	 */
	private static void hookedItem(PoseStack pose, RenderLevelStageEvent event,
			MultiBufferSource buffers, ClientLevel level, Entity shooter, Vec3 at) {
		if (!(shooter instanceof Player player)) {
			return;
		}

		ItemStack stack = player.getOffhandItem();

		if (stack.isEmpty()) {
			return;
		}

		pose.pushPose();
		pose.translate(at.x, at.y, at.z);
		pose.mulPose(event.getCamera().rotation());
		pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		pose.scale(0.6F, 0.6F, 0.6F);
		Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
				LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
		pose.popPose();
	}

	/**
	 * The offhand arm's own hand: vanilla's own rod-line anchor, so the line is tied to the arm that
	 * threw it rather than to a point in front of the eyes. It still runs out to wherever the
	 * crosshair was pointing, which is what the server aimed the throw at.
	 */
	private static Vec3 handPosition(Entity shooter, RenderLevelStageEvent event) {
		float partial = event.getPartialTick();
		Vec3 eye = shooter.getEyePosition(partial);

		if (!(shooter instanceof Player player)) {
			return eye.add(0.0D, -0.35D, 0.0D);
		}

		Minecraft client = Minecraft.getInstance();
		// The offhand is the other side from the main arm.
		int side = player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;

		if (player == client.player && client.options.getCameraType().isFirstPerson()) {
			double scale = 960.0D / Math.max(1, client.options.fov().get());
			Vec3 offset = event.getCamera().getNearPlane()
					.getPointOnPlane(side * 0.525F, -0.1F)
					.scale(scale);

			return eye.add(offset);
		}

		float yaw = Mth.lerp(partial, player.yBodyRotO, player.yBodyRot)
				* (float) (Math.PI / 180.0D);
		double sin = Mth.sin(yaw);
		double cos = Mth.cos(yaw);
		float scale = player.getScale();
		double lateral = side * 0.35D * scale;
		double forward = 0.8D * scale;
		// The real pose, not the slide's dummy crouch: a slide must not drop the hand.
		float crouch = player.getPose() == Pose.CROUCHING ? -0.1875F : 0.0F;

		return eye.add(-cos * lateral - sin * forward, crouch - 0.45D * scale,
				-sin * lateral + cos * forward);
	}

	/**
	 * A point on the line, from the bob ({@code f = 0}) to the hand ({@code f = 1}), sagging the way
	 * vanilla's fishing line does.
	 */
	private static Vec3 sag(Vec3 bob, Vec3 hand, float f) {
		double hang = (f * f + f) * 0.5D;

		return new Vec3(bob.x + (hand.x - bob.x) * f,
				bob.y + (hand.y - bob.y) * hang,
				bob.z + (hand.z - bob.z) * f);
	}

	/** The fishing bob: a billboard quad off vanilla's own texture, facing the camera. */
	private static void bob(VertexConsumer vertices, PoseStack pose, RenderLevelStageEvent event,
			Vec3 at) {
		pose.pushPose();
		pose.translate(at.x, at.y, at.z);
		pose.scale(0.5F, 0.5F, 0.5F);
		pose.mulPose(event.getCamera().rotation());
		// Vanilla's own bob faces the camera this way; without the half turn the quad is culled.
		pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		PoseStack.Pose quad = pose.last();

		bobVertex(vertices, quad, -0.5F, -0.5F, 0.0F, 1.0F);
		bobVertex(vertices, quad, 0.5F, -0.5F, 1.0F, 1.0F);
		bobVertex(vertices, quad, 0.5F, 0.5F, 1.0F, 0.0F);
		bobVertex(vertices, quad, -0.5F, 0.5F, 0.0F, 0.0F);

		pose.popPose();
	}

	private static void bobVertex(VertexConsumer vertices, PoseStack.Pose pose,
			float x, float y, float u, float v) {
		vertices.vertex(pose.pose(), x, y, 0.0F)
				.color(0xFFFFFFFF)
				.uv(u, v)
				.overlayCoords(OverlayTexture.NO_OVERLAY)
				.uv2(LightTexture.FULL_BRIGHT)
				.normal(pose.normal(), 0.0F, 1.0F, 0.0F)
				.endVertex();
	}

	private static void line(VertexConsumer vertices, PoseStack.Pose matrix, Vec3 from, Vec3 to) {
		Vec3 direction = to.subtract(from);

		if (direction.lengthSqr() < 1.0E-8D) {
			return;
		}

		direction = direction.normalize();

		for (Vec3 point : new Vec3[] { from, to }) {
			vertices.vertex(matrix.pose(), (float) point.x, (float) point.y, (float) point.z)
					.color(LINE_COLOR)
					.normal(matrix.normal(), (float) direction.x, (float) direction.y,
							(float) direction.z)
					.endVertex();
		}
	}

	/**
	 * One thrown bob: where it was born, how long its flight lasts, and where it is going. Once the
	 * winch is done it comes home over {@link #REEL_MILLIS}.
	 */
	private static final class Chain {
		private final int target;
		private final Vec3 point;
		private final long bornAt;
		private final long flightMillis;
		private final long outUntil;
		/** When the spear stops flying out, which is also when it stops sounding. */
		private final long flightOverAt;
		/** True when the hook struck a block, so the clink plays there on arrival. */
		private final boolean hitSurface;
		/** Set once the hook's clink has played, so it sounds only once. */
		private boolean clinkPlayed;
		/** The throw's own sound, held so the reel can cut it short. */
		private SoundInstance throwSound;
		private long reelAt;
		private Vec3 reelFrom;
		private boolean reeling;

		private Chain(int target, Vec3 point, long bornAt, long flightMillis, long outUntil,
				boolean hitSurface) {
			this.target = target;
			this.point = point;
			this.bornAt = bornAt;
			this.flightMillis = flightMillis;
			this.outUntil = outUntil;
			this.flightOverAt = bornAt + flightMillis;
			this.hitSurface = hitSurface;
		}

		/**
		 * The throw, heard from wherever the thrower is. It is started here rather than on the server
		 * so it can be stopped the moment the spear is pulled back, instead of playing on over the
		 * reel for the length of the sound.
		 */
		private void startThrowSound(Minecraft client, Entity shooter) {
			SoundInstance sound = new SimpleSoundInstance(
					OffhandParry.WHIPLASH_THROW.get().getLocation(),
					SoundSource.PLAYERS,
					1.0F,
					1.0F,
					RandomSource.create(),
					false,
					0,
					SoundInstance.Attenuation.LINEAR,
					shooter.getX(),
					shooter.getY(),
					shooter.getZ(),
					false
			);

			client.getSoundManager().play(sound);
			throwSound = sound;
		}

		private void stopThrowSound(Minecraft client) {
			if (throwSound != null) {
				client.getSoundManager().stop(throwSound);
				throwSound = null;
			}
		}

		/** True once the spear has arrived: the pull, and the reel of a whiff, start from here. */
		private boolean flightOver(long now) {
			return now >= flightOverAt;
		}

		/** Whatever it caught: an entity that is followed while it is being reeled, or a block. */
		private Vec3 tip(ClientLevel level) {
			if (target >= 0) {
				Entity entity = level.getEntity(target);

				if (entity != null) {
					return entity.getBoundingBox().getCenter();
				}
			}

			return point;
		}

		private void beginReel(long now) {
			if (!reeling) {
				reeling = true;
				reelAt = now;
			}
		}

		private boolean reeling() {
			return reeling;
		}

		/** The bob's place on the line: flying out, held at the catch, or on its way home. */
		private Vec3 bobAt(long now, Vec3 hand, Vec3 tip) {
			long elapsed = now - bornAt;

			if (elapsed < flightMillis) {
				float flown = Mth.clamp(elapsed / (float) flightMillis, 0.0F, 1.0F);

				return hand.add(tip.subtract(hand).scale(ease(flown)));
			}

			if (!reeling) {
				if (now < outUntil) {
					return tip;
				}

				// Never told the pull was over: the whiff has run its reach, so come home anyway.
				beginReel(outUntil);
			}

			if (reelFrom == null) {
				reelFrom = tip;
			}

			float reeled = Mth.clamp((now - reelAt) / (float) REEL_MILLIS, 0.0F, 1.0F);

			return reelFrom.add(hand.subtract(reelFrom).scale(ease(reeled)));
		}

		private static float ease(float t) {
			return 1.0F - (1.0F - t) * (1.0F - t);
		}
	}
}
