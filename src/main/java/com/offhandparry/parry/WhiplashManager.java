package com.offhandparry.parry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;
import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.config.NetherMaySquakeConfig;
import com.offhandparry.net.WhiplashSpawnPayload;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The whiplash: the green arm, a spear on a winch. It flies straight out from the eyes and latches
 * onto whatever it reaches first. Light things are reeled in; anything heavy winds the player in
 * instead - the weight being the target's own height, the way ULTRAKILL weighs its demons.
 *
 * <p>Blocks are not walls to climb on: the spear only bites into iron bars, fences and walls, so an
 * ordinary block is a whiff like any other. A whiff still has to be reeled back in before the arm
 * may throw again.</p>
 *
 * <p>The spear is thrown rather than snapped into place: it takes a moment to cross its reach, and
 * the pull only starts once the bob has actually arrived. A whiff flies the whole way out first,
 * then comes home, which is what gives the arm its pullback cooldown.</p>
 *
 * <p>Both the throw and the winch run fast, and the arm resets the moment the bob touches the
 * player's hitbox: a catch that is home is no reason to keep the whiplash waiting.</p>
 */
public final class WhiplashManager {
	/** How far the spear reaches, in blocks. */
	private static final double RANGE = 100.0D;
	/** Speed the spear flies out at, in blocks per tick: full reach takes about a third of a second. */
	private static final double SPEAR_SPEED = 3.5D;
	/** Shortest flight, so a target right in front of the player is still seen to be thrown at. */
	private static final int MIN_FLIGHT_TICKS = 3;
	/** Speed the player is wound in at, in blocks per tick. */
	private static final double PLAYER_PULL_SPEED = 1.6D;
	/** Speed a caught mob or item is reeled in at, in blocks per tick. */
	private static final double ENTITY_PULL_SPEED = 1.5D;
	/**
	 * Anything taller than this is heavy and winds the player in; everything else is light and gets
	 * pulled instead. Two blocks covers the ordinary mobs (zombies, players, skeletons), leaving the
	 * golems, wardens, ghasts and bosses on the heavy side.
	 */
	private static final float HEAVY_HEIGHT = 2.0F;
	/** ULTRAKILL's hook does 0.2 damage. */
	private static final float HOOK_DAMAGE = 0.2F;
	/**
	 * Longest a pull runs, in ticks (3s). It is only a guard against a catch that never gets home,
	 * such as a mob wedged behind a wall; an ordinary pull ends when the catch reaches the player.
	 */
	private static final int MAX_TICKS = 60;
	/** Extra life given to the chain, so it disappears after the pull rather than before it. */
	private static final int CHAIN_TAIL_MILLIS = 120;
	/** A punch may cut a whiplash that has not hooked anything this soon after the throw (1s). */
	private static final int CANCEL_WINDOW_TICKS = 20;

	private static final Map<UUID, Hook> HOOKS = new HashMap<>();
	/** Whiffs whose spear is still on its way back. */
	private static final List<Pullback> PULLBACKS = new ArrayList<>();
	/** The tick each player last threw a whiplash, so a fresh whiff can still be cancelled. */
	private static final Map<UUID, Long> THROWN_AT = new HashMap<>();
	private static long tick;

	private WhiplashManager() {
	}

	/**
	 * Throws the spear: it flies out, latches onto what it reaches, and then the winch starts.
	 *
	 * @return how many ticks the arm is out of action for. A whiff flies the whole way out and is
	 *         reeled back in, which is longer than the arm's own cooldown; a hit only waits on that
	 *         cooldown, because the pull already holds the arm out. Zero when nothing was thrown.
	 */
	public static int fire(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || player.isSpectator()) {
			return 0;
		}

		THROWN_AT.put(player.getUUID(), tick);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F).normalize();
		Vec3 end = eye.add(look.scale(RANGE));

		// The throw sound is played by the client from the spawn packet below, so it can be cut the
		// moment the spear bites instead of running on into the reel. The whoosh belongs to the
		// pull instead, and only when the winch is moving the player.

		Entity target = rayTarget(player, eye, end);
		BlockHitResult block = pickStrikeBlock(level, player, eye, end);
		boolean hitBlock = block.getType() != HitResult.Type.MISS;
		Vec3 blockPoint = hitBlock ? block.getLocation() : end;
		double blockDistance = hitBlock ? eye.distanceTo(blockPoint) : Double.MAX_VALUE;

		boolean blockHitFirst = hitBlock && (target == null
				|| blockDistance <= eye.distanceTo(target.getBoundingBox().getCenter()));

		// Only when the spear strikes the block itself, not when the block merely stands behind
		// whatever it did catch.
		if (blockHitFirst) {
			BlockState hitState = level.getBlockState(block.getBlockPos());
			if (hitState.getBlock() instanceof LeverBlock || hitState.getBlock() instanceof ButtonBlock) {
				activateInteractable(level, player, block, hitState);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
						blockPoint.x, blockPoint.y, blockPoint.z, 8, 0.15D, 0.15D, 0.15D, 0.05D);
				level.playSound(null, blockPoint.x, blockPoint.y, blockPoint.z,
						OffhandParry.WHIPLASH_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
				int flight = flightTicks(eye.distanceTo(blockPoint));
				PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
						new WhiplashSpawnPayload(player.getId(), -1,
								blockPoint.x, blockPoint.y, blockPoint.z, flight * 50, flight * 50,
								false, false, false));
				return flight + ArmType.WHIPLASH_REEL_TICKS;
			}
			placeOffhandBlock(player, level, block);
		}

		if (target != null && eye.distanceTo(target.getBoundingBox().getCenter()) <= blockDistance) {
			Vec3 centre = target.getBoundingBox().getCenter();
			Hook hook = new Hook(player, target, null, flightTicks(eye.distanceTo(centre)));

			HOOKS.put(player.getUUID(), hook);
			send(player, hook, centre);

			return ArmType.WHIPLASH.cooldownTicks();
		}

		if (hitBlock && grabbable(level, block.getBlockPos())) {
			Hook hook = new Hook(player, null, block.getLocation(),
					flightTicks(eye.distanceTo(block.getLocation())));

			HOOKS.put(player.getUUID(), hook);
			send(player, hook, block.getLocation());

			return ArmType.WHIPLASH.cooldownTicks();
		}

		// Nothing worth biting: the spear runs its full reach, cracks into whatever stopped it and
		// is hauled home from there.
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
				blockPoint.x, blockPoint.y, blockPoint.z, 6, 0.2D, 0.2D, 0.2D, 0.05D);

		int flight = flightTicks(eye.distanceTo(blockPoint));

		// The winch starts the moment the bob is as far out as it is going, matching the reel the
		// client plays as the spear comes home. The clink is played by each client on the hook
		// itself when the hook reaches the struck block, so it is heard there and never at the
		// thrower's ears.
		PULLBACKS.add(new Pullback(player, tick + flight));
		PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
				new WhiplashSpawnPayload(player.getId(), -1,
						blockPoint.x, blockPoint.y, blockPoint.z, flight * 50, flight * 50,
						false, false, hitBlock));

		return flight + ArmType.WHIPLASH_REEL_TICKS;
	}

	/** How many ticks the spear takes to cross a distance. */
	private static int flightTicks(double distance) {
		return Math.max(MIN_FLIGHT_TICKS, (int) Math.ceil(distance / SPEAR_SPEED));
	}

	/** Tells everyone who can see the thrower where the spear is heading, and for how long. */
	private static void send(ServerPlayer player, Hook hook, Vec3 tip) {
		PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
				new WhiplashSpawnPayload(player.getId(),
						hook.target == null ? -1 : hook.target.getId(),
						tip.x, tip.y, tip.z, 						hook.flightTicks * 50,
						(hook.flightTicks + MAX_TICKS) * 50 + CHAIN_TAIL_MILLIS, false, true, false));
	}

	/**
	 * Only iron bars, fences and walls can be hooked: the whiplash is for swinging off railings and
	 * over fences, not for climbing any block face the player happens to aim at.
	 */
	private static boolean grabbable(ServerLevel level, net.minecraft.core.BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		return state.is(Blocks.IRON_BARS) || state.is(Blocks.LADDER)
				|| state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS);
	}

	/**
	 * Levers and buttons have no collision shape, so the ordinary collider ray passes straight
	 * through them. Check their outline shape as well and take it when it is the nearer hit.
	 */
	private static BlockHitResult pickStrikeBlock(ServerLevel level, ServerPlayer player,
			Vec3 eye, Vec3 end) {
		BlockHitResult collider = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, player));
		BlockHitResult outline = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
				ClipContext.Fluid.NONE, player));
		if (outline.getType() == HitResult.Type.MISS) {
			return collider;
		}
		BlockState state = level.getBlockState(outline.getBlockPos());
		if (!(state.getBlock() instanceof LeverBlock) && !(state.getBlock() instanceof ButtonBlock)) {
			return collider;
		}
		if (collider.getType() == HitResult.Type.MISS
				|| eye.distanceTo(outline.getLocation()) <= eye.distanceTo(collider.getLocation())) {
			return outline;
		}
		return collider;
	}

	/** Flips a lever or force-presses a button caught by the spear, as if used by hand. */
	private static void activateInteractable(ServerLevel level, ServerPlayer player, BlockHitResult hit,
			BlockState state) {
		net.minecraft.core.BlockPos pos = hit.getBlockPos();
		if (state.getBlock() instanceof ButtonBlock button) {
			button.press(state, level, pos, player);
			return;
		}
		boolean powered = !state.getValue(LeverBlock.POWERED);
		level.setBlock(pos, state.setValue(LeverBlock.POWERED, powered), 3);
		level.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
				SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, powered ? 0.6F : 0.5F);
		level.gameEvent(player,
				powered ? GameEvent.BLOCK_ACTIVATE : GameEvent.BLOCK_DEACTIVATE, pos);
	}

	/**
	 * Puts the block held in the offhand onto the face the spear struck. Ordinary blocks only when
	 * the player turned that on, since a hook that builds unasked is a surprise; torches and
	 * lanterns go on by default, because a wall the hook bites into is a wall worth lighting.
	 */
	private static void placeOffhandBlock(ServerPlayer player, ServerLevel level, BlockHitResult hit) {
		ItemStack stack = player.getOffhandItem();

		if (!(stack.getItem() instanceof BlockItem blockItem) || !placementWanted(blockItem)
				|| !level.mayInteract(player, hit.getBlockPos())) {
			return;
		}

		// Vanilla's own placement, so slabs, stairs, torches and lanterns all face the right way.
		BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.OFF_HAND,
				stack.copyWithCount(1), hit);

		if (blockItem.place(context).consumesAction()) {
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}

			player.swing(InteractionHand.OFF_HAND, true);
		}
	}

	private static boolean placementWanted(BlockItem item) {
		if (NetherMaySquakeConfig.whiplashPlaceBlocks()) {
			return true;
		}

		return NetherMaySquakeConfig.whiplashPlaceLights()
				&& (item.getBlock() instanceof TorchBlock || item.getBlock() instanceof LanternBlock);
	}

	/**
	 * The nearest thing on the spear's line that nothing solid stops the spear from reaching: the
	 * living, which get reeled in or wind the player in, and loose items, which are simply reeled
	 * in.
	 */
	private static Entity rayTarget(ServerPlayer player, Vec3 eye, Vec3 end) {
		ServerLevel level = (ServerLevel) player.level();
		AABB sweep = new AABB(eye, end).inflate(1.0D);
		Entity best = null;
		double closest = Double.MAX_VALUE;

		for (Entity candidate : level.getEntities(player, sweep, WhiplashManager::catchable)) {
			var hit = candidate.getBoundingBox().inflate(0.3D).clip(eye, end);

			if (hit.isEmpty()) {
				continue;
			}

			double distance = eye.distanceTo(hit.get());

			if (distance < closest) {
				closest = distance;
				best = candidate;
			}
		}

		return best;
	}

	/** Anything alive, loose items, and parried anvils: the winch takes whatever it can haul. */
	private static boolean catchable(Entity entity) {
		if (entity.isSpectator()) {
			return false;
		}

		return entity instanceof ItemEntity
				|| entity instanceof LivingEntity living && living.isAlive()
				|| AnvilParry.isMarkedAnvil(entity);
	}

	/** Winds the player or the catch in, a tick at a time, until the pull is over. */
	public static void tick() {
		tick++;
		flushPullbacks();

		if (HOOKS.isEmpty()) {
			return;
		}

		Iterator<Map.Entry<UUID, Hook>> hooks = HOOKS.entrySet().iterator();

		while (hooks.hasNext()) {
			Hook hook = hooks.next().getValue();
			ServerPlayer player = hook.player;

			if (player.isRemoved() || !(player.level() instanceof ServerLevel level)
					|| player.isSpectator()) {
				hooks.remove();
				finish(hook);
				continue;
			}

			// The spear is still on its way out: the catch only happens when it gets there.
			if (tick < hook.arriveAt) {
				if (hook.target != null && (hook.target.isRemoved() || !hook.target.isAlive())) {
					hooks.remove();
					finish(hook);
				}

				continue;
			}

			if (!hook.landed) {
				hook.landed = true;
				land(hook, level, player);
			}

			if (hook.pullTicks++ >= MAX_TICKS) {
				hooks.remove();
				finish(hook);
				continue;
			}

			Vec3 to;

			if (hook.target != null) {
				if (hook.target.isRemoved() || !hook.target.isAlive()) {
					hooks.remove();
					finish(hook);
					continue;
				}

				Vec3 centre = hook.target.getBoundingBox().getCenter();

				// Only stop once the catch is actually at the player, not two blocks short of them.
				// A pulled anvil is not parried on arrival: the player has to parry it themselves.
				if (arrived(player, hook.target)) {
					hooks.remove();
					finish(hook);
					// The bob is on the player's own hitbox: the arm is ready again on this tick.
					ParryManager.whiplashHome(player);
					continue;
				}

				// Heavy things stay put and wind the player in; light things come to the player.
				if (pullsPlayer(hook.target)) {
					pullPlayer(player, centre.subtract(player.getEyePosition()).normalize());
				} else {
					// Aimed at the chest rather than the eyes, so a hauled item lands at the
					// player's feet instead of in their face.
					Vec3 motion = player.getEyePosition().add(0.0D, -0.45D, 0.0D)
							.subtract(hook.target.position().add(0.0D, hook.target.getBbHeight() * 0.5D, 0.0D))
							.normalize().scale(ENTITY_PULL_SPEED);

					hook.target.setDeltaMovement(motion);
					hook.target.hasImpulse = true;
					hook.target.hurtMarked = true;
					hook.target.fallDistance = 0.0F;
				}

				continue;
			}

			to = hook.point.subtract(player.getEyePosition());

			// The bob touches the player's hitbox: the hook is home and the arm resets at once.
			if (player.getBoundingBox().inflate(0.35D).contains(hook.point) || to.length() < 1.0D) {
				hooks.remove();
				finish(hook);
				ParryManager.whiplashHome(player);
				continue;
			}

			pullPlayer(player, to.normalize());
		}
	}

	/** True when the catch is heavy enough to pull the player in instead. The Prime bosses always are. */
	private static boolean pullsPlayer(Entity target) {
		return target.getBbHeight() > HEAVY_HEIGHT || BelowlandCompat.isBelowlandEthan(target)
				|| com.nethermaysquake.compat.SisyphusPrime.isBoss(target)
				|| com.nethermaysquake.compat.SisyphusPrime.isPheely(target);
	}

	/** A catch is home once its own box is touching the player's body. */
	private static boolean arrived(ServerPlayer player, Entity target) {
		return target.getBoundingBox().inflate(0.25D).intersects(player.getBoundingBox());
	}

	/** The spear arrives: it bites, and the winch takes the slack. */
	private static void land(Hook hook, ServerLevel level, ServerPlayer player) {
		Vec3 tip = hook.target != null ? hook.target.getBoundingBox().getCenter() : hook.point;

		// The spear bites for a token amount; the point of it is the pull.
		if (hook.target instanceof LivingEntity living) {
			boolean hit = ModDamage.dealUltraDamage(living, ModDamage.of(player, ModDamage.WHIPLASH), HOOK_DAMAGE);
			if (hit) {
				dev.ultramovement.survival.BloodHeal.healTarget(player, living,
						dev.ultramovement.survival.BloodHeal.WHIPLASH);
			}
		}

		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z,
				10, 0.2D, 0.2D, 0.2D, 0.08D);
		level.playSound(null, tip.x, tip.y, tip.z, OffhandParry.WHIPLASH_CATCH.get(),
				SoundSource.PLAYERS, 1.0F, 1.0F);
		// The pull runs 0.8s, which is how long the reel cue was cut to.
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				OffhandParry.WHIPLASH_PULL.get(), SoundSource.PLAYERS, 0.9F, 1.0F);

		// The whoosh is the air going past you: it only belongs to a catch that winds the player in.
		// A light mob being reeled towards you leaves you standing still, so nothing whooshes.
		boolean windsPlayer = hook.target == null || pullsPlayer(hook.target);

		if (windsPlayer) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					OffhandParry.WHIPLASH_WHOOSH.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
		}
	}

	/** The winch reeling a whiff home: the same cue as pulling a mob back in, just with no catch. */
	private static void flushPullbacks() {
		if (PULLBACKS.isEmpty()) {
			return;
		}

		Iterator<Pullback> pullbacks = PULLBACKS.iterator();

		while (pullbacks.hasNext()) {
			Pullback pullback = pullbacks.next();

			if (tick < pullback.at()) {
				continue;
			}

			pullbacks.remove();
			ServerPlayer player = pullback.player();

			if (player.isRemoved() || !(player.level() instanceof ServerLevel level)) {
				continue;
			}

			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					OffhandParry.WHIPLASH_PULL.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
			Vec3 hand = player.getEyePosition()
					.add(player.getViewVector(1.0F).scale(0.5D))
					.add(0.0D, -0.25D, 0.0D);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z,
					4, 0.12D, 0.12D, 0.12D, 0.04D);
		}
	}

	/**
	 * Moves the player along the chain. Server players take their movement from their own client, so
	 * the velocity is set and marked, which is what makes the server send it as knockback.
	 */
	private static void pullPlayer(ServerPlayer player, Vec3 direction) {
		player.setDeltaMovement(direction.scale(PLAYER_PULL_SPEED));
		player.hasImpulse = true;
		player.hurtMarked = true;
		player.fallDistance = 0.0F;
		player.resetFallDistance();
	}

	/**
	 * Cuts the whiplash short: nothing pulls any more, the chain goes, and any whiff cue still
	 * waiting to play is dropped rather than sounding after the arm has reset.
	 */
	public static boolean cancel(ServerPlayer player) {
		Hook hook = HOOKS.remove(player.getUUID());

		if (hook != null) {
			PULLBACKS.removeIf(pullback -> pullback.player() == player);
			finish(hook);
			return true;
		}

		// A whiff is not hooked on anything, but a punch right after the throw still cuts it.
		Long thrownAt = THROWN_AT.get(player.getUUID());

		if (thrownAt == null || tick - thrownAt > CANCEL_WINDOW_TICKS) {
			return false;
		}

		if (!PULLBACKS.removeIf(pullback -> pullback.player() == player)) {
			return false;
		}

		sendRemoval(player);
		return true;
	}

	/** Takes the chain away from everyone who can see it, without pulling anything. */
	private static void finish(Hook hook) {
		sendRemoval(hook.player);
	}

	private static void sendRemoval(ServerPlayer player) {
		PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
				new WhiplashSpawnPayload(player.getId(), -1, 0.0D, 0.0D, 0.0D, 0, 0, true, false, false));
	}

	public static void forgetPlayer(ServerPlayer player) {
		PULLBACKS.removeIf(pullback -> pullback.player() == player);
		HOOKS.remove(player.getUUID());
		THROWN_AT.remove(player.getUUID());
	}

	public static void clear() {
		HOOKS.clear();
		PULLBACKS.clear();
		THROWN_AT.clear();
		tick = 0L;
	}

	/** A whiff whose spear is still coming back. */
	private record Pullback(ServerPlayer player, long at) {
	}

	private static final class Hook {
		private final ServerPlayer player;
		private final Entity target;
		private final Vec3 point;
		private final int flightTicks;
		private final long arriveAt;
		private int pullTicks;
		private boolean landed;

		private Hook(ServerPlayer player, Entity target, Vec3 point, int flightTicks) {
			this.player = player;
			this.target = target;
			this.point = point;
			this.flightTicks = flightTicks;
			this.arriveAt = tick + flightTicks;
		}
	}
}
