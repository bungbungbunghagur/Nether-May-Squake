package com.offhandparry.client;

import java.util.HashSet;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;
import com.nethermaysquake.config.NetherMaySquakeConfig;
import com.offhandparry.mixin.ItemInHandRendererAccess;
import com.offhandparry.mixin.LivingEntityRendererAccessor;
import com.offhandparry.net.ArmSwapPayload;
import com.offhandparry.net.KnuckleReleasePayload;
import com.offhandparry.net.ParryPayload;
import com.offhandparry.net.WhiplashPayload;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

import org.lwjgl.glfw.GLFW;

/**
 * Client side of the parry: the keys, the cooldowns, the flash / freeze frame, and the deflect clip.
 *
 * <p>A melee parry and a miss play the custom clip, started on the press. A parried projectile,
 * TNT or boosted shot drops it for vanilla's offhand punch.</p>
 *
 * <p>The offhand arm wears the arm skin of whichever arm is out: only that arm part is drawn with
 * the arm texture, so the rest of the player keeps their own skin.</p>
 */
public final class OffhandParryClient {
	public static final String PARRY_KEY_NAME = "key.offhandparry.parry";
	public static final String FEEDBACKER_KEY_NAME = "key.offhandparry.feedbacker";
	public static final String SWAP_KEY_NAME = "key.offhandparry.swap";
	public static final String KNUCKLE_KEY_NAME = "key.offhandparry.knuckleblaster";
	public static final String WHIPLASH_KEY_NAME = "key.offhandparry.whiplash";
	private static final long FLASH_MILLIS = 500L;
	/** Peak opacity of the flash, so it never blanks the screen completely. */
	private static final float FLASH_ALPHA = 0.45F;
	private static final long FREEZE_MILLIS = 500L;
	/**
	 * How far the clip lifts the arm out of vanilla's low first-person corner, in blocks. Vanilla never
	 * draws an empty offhand hand, so its own resting place is well below the middle of the screen.
	 */
	private static final float HAND_LIFT = 0.50F;
	/**
	 * The parried-projectile punch stays where vanilla puts the main hand: lowering it to the
	 * main hand's own height is what keeps that one animation reading like a plain punch.
	 */
	private static final float PUNCH_LIFT = 0.08F;
	/**
	 * How far the held offhand item moves from vanilla's anchor onto the front of the hand, in
	 * blocks: outward toward the offhand side, slightly up and forward to the hand end of the arm.
	 */
	private static final float ITEM_HAND_X = 0.15F;
	private static final float ITEM_HAND_Y = 0.03F;
	private static final float ITEM_HAND_Z = -0.33F;
	/** Tilt of the resting offhand item around its hand anchor, in degrees. */
	private static final float ITEM_HAND_TILT = 0.0F;
	/** The knuckleblaster is thrown straight out, so it sits highest of all. */
	private static final float KNUCKLE_LIFT = 0.54F;
	/** How long the punch arc runs, matching vanilla's six-tick swing, in milliseconds. */
	private static final long PUNCH_MILLIS = 300L;
	/** The knuckleblaster stays thrown out this long, waiting on the held button (0.7s). */
	private static final long KNUCKLE_HOLD_MILLIS = 700L;
	/** The shell-ejecting reload starts a moment after the blast. */
	private static final long RELOAD_DELAY_MILLIS = 500L;
	/** The fist snapping straight out at the start of a knuckleblaster punch. */
	private static final long KNUCKLE_OUT_MILLIS = 110L;
	/** The jolt back when the shockwave goes off, or when the button is let go too soon. */
	private static final long KNUCKLE_JOLT_MILLIS = 220L;
	/** The whiplash's wind-up: the arm draws back before it throws. */
	private static final long WHIPLASH_WINDUP_MILLIS = 80L;
	/** The throw itself: the arm snaps out along the aim. */
	private static final long WHIPLASH_THROW_MILLIS = 130L;
	/** How long a whiff stays out before the winch starts hauling it home. */
	private static final long WHIPLASH_MISS_HOLD_MILLIS = 110L;
	/** The reel: the arm is drawn back past its rest pose and settles, on the bob's own clock. */
	private static final long WHIPLASH_REEL_MILLIS = ArmType.WHIPLASH_REEL_TICKS * 50L;
	/** How long the reload clip takes: the same 0.42s as before the overhaul. */
	private static final long RELOAD_MIN_MILLIS = 420L;

	public static KeyMapping parryKey;
	public static KeyMapping feedbackerKey;
	public static KeyMapping swapKey;
	public static KeyMapping knuckleKey;
	public static KeyMapping whiplashKey;

	/** {@link System#currentTimeMillis()} when the custom clip started; it runs from there. */
	private static long animStartMillis;
	/** Whether the custom clip is the one being shown, rather than vanilla's swing. */
	private static boolean clipActive;
	/** Wall-clock time the hit-stop paused the clip at, or a non-positive value while running. */
	private static long clipPausedAtMillis = -1L;
	/** Total time the clip has spent paused, subtracted from its clock. */
	private static long clipPausedTotalMillis;
	/** Wall-clock start of the punch after a deflect parry; 0 when none is playing. */
	private static long punchStartMillis;
	/** Wall-clock start of the knuckleblaster's punch; 0 when the fist is not out. */
	private static long knucklePunchMillis;
	/** Wall-clock start of the jolt back; 0 while the fist is still held out. */
	private static long knuckleJoltMillis;
	/** The arm thrown out by the knuckleblaster punch. */
	private static ArmType knuckleArm = ArmType.KNUCKLEBLASTER;
	/** The key holding the knuckleblaster out, so letting go can cancel the blast. */
	private static KeyMapping knuckleHoldKey;
	/** Last tick's state of each key, so a held button never lands a second punch. */
	private static boolean feedbackerWasDown;
	private static boolean knuckleWasDown;
	private static boolean whiplashWasDown;
	private static boolean parryWasDown;
	/**
	 * Keys whose actual press has not been turned into a punch yet. Only a real press lands here:
	 * the key repeat the operating system sends while a button is held is a different event, so it
	 * can never throw a second punch, whatever the fist and however the key is bound.
	 */
	private static final Set<KeyMapping> PRESSES = new HashSet<>();
	/** Keys that have delivered a real press, so they are read from the queue above rather than clicks. */
	private static final Set<KeyMapping> RAW_PRESSED = new HashSet<>();
	/** Wall-clock start of the whiplash throw; 0 when the arm is not out. */
	private static long whiplashStartMillis;
	/** Whether the spear caught anything; a whiff reels in as soon as it has flown out. */
	private static boolean whiplashLatched;
	/** When the pull ends, so the arm stays out for as long as the winch is working. */
	private static long whiplashChainEndMillis;
	/** How long the spear takes to reach its target, in milliseconds; 0 until the server says. */
	private static long whiplashFlightMillis;
	/** Wall-clock start of the knuckleblaster reload, which runs to the end of its cooldown. */
	private static long reloadStartMillis;
	/** How long the reload lasts, in milliseconds: the rest of the arm's cooldown. */
	private static long reloadDurationMillis;
	/** The arm being reloaded; only the knuckleblaster reloads. */
	private static ArmType reloadArm = ArmType.KNUCKLEBLASTER;
	/** The arm the running clip is being thrown with. */
	private static ArmType clipArm = ArmType.FEEDBACKER;
	/** The arm the deflect punch is being thrown with. */
	private static ArmType punchArm = ArmType.FEEDBACKER;
	/** Per-arm cooldowns, matching the server so a press only goes out when it can land. */
	private static final int[] COOLDOWNS = new int[ArmType.values().length];
	/** Shared punch exhaustion meter mirrored on the client, same rules as the server. */
	private static double exhaustion = ArmType.EXHAUSTION_MAX;
	/** True once the current knuckleblaster punch fired its shockwave. */
	private static boolean knuckleBlasted;
	private static long flashUntil;
	private static long freezeUntil;

	private OffhandParryClient() {
	}

	public static void init(IEventBus modBus) {
		modBus.addListener(OffhandParryClient::registerKeys);
		modBus.addListener(OffhandParryClient::registerParticles);
		modBus.addListener(OffhandParryClient::onAddLayers);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onClientTick);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onRenderHand);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onRenderGui);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onRenderPlayerPre);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onRenderPlayerPost);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onKeyInput);
		NeoForge.EVENT_BUS.addListener(OffhandParryClient::onMouseInput);
		NeoForge.EVENT_BUS.addListener(AnvilThrowClient::onClientTick);
		WhiplashClient.register();
	}

	private static void registerKeys(RegisterKeyMappingsEvent event) {
		// ULTRAKILL defaults: Feedbacker F, Knuckleblaster G, Whiplash R, Dash Left Shift.
		// The shared parry key and the swap key stay unbound.
		parryKey = new KeyMapping(PARRY_KEY_NAME, GLFW.GLFW_KEY_UNKNOWN, "key.categories.gameplay");
		feedbackerKey = new KeyMapping(FEEDBACKER_KEY_NAME, GLFW.GLFW_KEY_F, "key.categories.gameplay");
		swapKey = new KeyMapping(SWAP_KEY_NAME, GLFW.GLFW_KEY_UNKNOWN, "key.categories.gameplay");
		knuckleKey = new KeyMapping(KNUCKLE_KEY_NAME, GLFW.GLFW_KEY_G, "key.categories.gameplay");
		whiplashKey = new KeyMapping(WHIPLASH_KEY_NAME, GLFW.GLFW_KEY_R, "key.categories.gameplay");
		event.register(parryKey);
		event.register(feedbackerKey);
		event.register(swapKey);
		event.register(knuckleKey);
		event.register(whiplashKey);
	}

	/** Puts the arm skin layer on every player renderer, so it shows in the world too. */
	private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
		for (PlayerSkin.Model skin : event.getSkins()) {
			EntityRenderer<? extends Player> renderer = event.getSkin(skin);

			if (renderer instanceof PlayerRenderer playerRenderer) {
				((LivingEntityRendererAccessor) playerRenderer).offhandparry$addLayer(
						new ArmSkinLayer(playerRenderer));
			}
		}
	}

	/**
	 * The player's sleeve sits a quarter-block over the arm, which would swallow the arm skin whole.
	 * It is hidden only while that player is being drawn, so the skin shows in its place.
	 */
	private static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
		// Only client players are ever rendered, whatever type the event itself carries.
		AbstractClientPlayer player = (AbstractClientPlayer) event.getEntity();

		if (!NetherMaySquakeConfig.armSkins() || player.isSpectator() || player.isInvisible()) {
			return;
		}

		// The offhand arm and its sleeve step aside; the arm skin layer draws the arm in its place.
		PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
		HumanoidArm side = ArmSkinLayer.offhand(player);

		ArmSkinLayer.arm(model, side).visible = false;
		ArmSkinLayer.sleeve(model, side).visible = false;
	}

	/** Puts the arm and sleeve back exactly as the player's own render expects them. */
	private static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
		AbstractClientPlayer player = (AbstractClientPlayer) event.getEntity();

		if (!NetherMaySquakeConfig.armSkins() || player.isSpectator()) {
			return;
		}

		ArmSkinLayer.restore(event.getRenderer().getModel(), player);
	}

	private static void registerParticles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(OffhandParry.PARRIABLE.get(), ParryableIndicatorParticle.Provider::new);
	}

	private static void onClientTick(ClientTickEvent.Post event) {
		for (int i = 0; i < COOLDOWNS.length; i++) {
			if (COOLDOWNS[i] > 0) {
				COOLDOWNS[i]--;
			}
		}

		Minecraft client = Minecraft.getInstance();

		if (client.player == null || client.player.isDeadOrDying()) {
			exhaustion = ArmType.EXHAUSTION_MAX;
		} else {
			exhaustion = Math.min(ArmType.EXHAUSTION_MAX,
					exhaustion + ArmType.EXHAUSTION_REGEN_PER_TICK);
		}

		while (swapKey != null && swapKey.consumeClick()) {
			if (client.player == null || client.getConnection() == null) {
				continue;
			}

			ArmType next = ArmClientState.local().other();
			ArmClientState.setLocal(next);
			// Reload cancel: swapping arms skips the Knuckleblaster's reload animation.
			COOLDOWNS[ArmType.KNUCKLEBLASTER.ordinal()] = 0;
			reloadStartMillis = 0L;
			PacketDistributor.sendToServer(new ArmSwapPayload(next));
			client.player.displayClientMessage(Component.translatable(next.translationKey()), true);
		}

		// Each arm has its own key, and both work whatever the punch key is bound to. Only the
		// press that starts a hold counts: keeping the button down, or the keyboard repeating it,
		// must never throw a second punch.
		if (feedbackerKey != null && pressed(feedbackerKey, feedbackerWasDown)) {
			tryPunch(ArmType.FEEDBACKER, feedbackerKey);
		}
		feedbackerWasDown = feedbackerKey != null && feedbackerKey.isDown();

		if (knuckleKey != null && pressed(knuckleKey, knuckleWasDown)) {
			tryPunch(ArmType.KNUCKLEBLASTER, knuckleKey);
		}
		knuckleWasDown = knuckleKey != null && knuckleKey.isDown();

		// The whiplash is not one of the two fists: it has its own key and never becomes the arm
		// that is worn, which is how ULTRAKILL has it.
		if (whiplashKey != null && pressed(whiplashKey, whiplashWasDown)) {
			launchWhiplash();
		}
		whiplashWasDown = whiplashKey != null && whiplashKey.isDown();

		trackWhiplash();

		// The plain punch key still throws whichever arm is out, for anyone who prefers one key.
		if (parryKey != null && pressed(parryKey, parryWasDown)) {
			tryPunch(ArmClientState.local(), parryKey);
		}
		parryWasDown = parryKey != null && parryKey.isDown();

		// Letting go of the punch before the blast is what keeps a tap from leaving a shockwave.
		checkKnuckleRelease();

		// While an offhand animation plays, vanilla's swing would put its own punch on top of it.
		boolean offhandBusy = animationSeconds() >= 0.0F || whiplashStartMillis > 0L
				|| knucklePunchMillis > 0L || punchStartMillis > 0L;
		if (offhandBusy && client.player != null) {
			LocalPlayer player = client.player;
			player.swinging = false;
			player.swingTime = 0;
			player.attackAnim = 0.0F;
			player.oAttackAnim = 0.0F;
		}
	}

	/**
	 * One press of a key, never its held state. The queued clicks are always drained, so a repeat
	 * from holding the button down is swallowed rather than landing another punch.
	 */
	private static boolean pressed(KeyMapping key, boolean wasDown) {
		boolean clicked = false;

		while (key.consumeClick()) {
			clicked = true;
		}

		if (RAW_PRESSED.contains(key)) {
			// Only the press that started the hold is waiting here; a held button has nothing.
			return PRESSES.remove(key);
		}

		// Before any raw press has come through, fall back to the click counter.
		return clicked && !wasDown;
	}

	/**
	 * A key's real press. The operating system's key repeat arrives as its own action, so holding a
	 * button down cannot put a second punch in this queue.
	 */
	private static void onKeyInput(InputEvent.Key event) {
		if (event.getAction() != GLFW.GLFW_PRESS) {
			return;
		}

		rawPress(InputConstants.getKey(event.getKey(), event.getScanCode()));
	}

	private static void onMouseInput(InputEvent.MouseButton.Pre event) {
		if (event.getAction() != GLFW.GLFW_PRESS) {
			return;
		}

		rawPress(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
	}

	private static void rawPress(InputConstants.Key raw) {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || client.screen != null) {
			return;
		}

		for (KeyMapping key : new KeyMapping[] { feedbackerKey, knuckleKey, whiplashKey, parryKey }) {
			if (key != null && key.getKey().equals(raw)) {
				RAW_PRESSED.add(key);
				PRESSES.add(key);
			}
		}
	}

	private static void launchWhiplash() {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || client.getConnection() == null) {
			return;
		}

		// Still out - pulling something in, being pulled in, or coming home: only a hooked whiplash
		// may be cut short. A whiff flies its full reach and comes home on its own.
		if (whiplashStartMillis > 0L || whiplashHolding()) {
			if (whiplashLatched) {
				cancelWhiplash();
			}

			return;
		}

		if (COOLDOWNS[ArmType.WHIPLASH.ordinal()] > 0) {
			return;
		}

		COOLDOWNS[ArmType.WHIPLASH.ordinal()] = ArmType.WHIPLASH.cooldownTicks();
		whiplashStartMillis = System.currentTimeMillis();
		whiplashLatched = false;
		whiplashChainEndMillis = 0L;
		whiplashFlightMillis = 0L;
		PacketDistributor.sendToServer(new WhiplashPayload(false));
	}

	/**
	 * Cuts the whiplash short: the chain goes, the arm drops back to rest at once, and the cooldown
	 * is cleared so the next press can throw again straight away. The server is told as well, so
	 * the pull really stops instead of just vanishing from this screen.
	 */
	private static void cancelWhiplash() {
		resetWhiplash();
		COOLDOWNS[ArmType.WHIPLASH.ordinal()] = 0;
		WhiplashClient.cancelLocal();
		PacketDistributor.sendToServer(new WhiplashPayload(true));
	}

	private static void tryPunch(ArmType arm, KeyMapping key) {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || client.getConnection() == null
				|| COOLDOWNS[arm.ordinal()] > 0) {
			return;
		}

		// The shared meter must be at or above 1 point to punch.
		if (exhaustion < ArmType.EXHAUSTION_THRESHOLD) {
			return;
		}

		if (arm.knuckleblaster()) {
			// Still out from the last press, snapping back, or reloading: one punch at a time.
			if (knucklePunchMillis > 0L || knuckleReloading()) {
				return;
			}
			exhaustion = Math.max(-0.5D, exhaustion - ArmType.EXHAUSTION_KNUCKLE_COST);

			// Out and held: the blast, the jolt and the reload all hang off the button. Its clock
			// starts when the button comes up, so the shockwave always lands inside the cooldown.
			startKnuckle(arm, key);
		} else {
			exhaustion = Math.max(-0.5D, exhaustion - ArmType.EXHAUSTION_FEEDBACKER_COST);
			COOLDOWNS[arm.ordinal()] = arm.cooldownTicks();
			// Reload cancel: a Feedbacker punch skips the Knuckleblaster's reload animation.
			reloadStartMillis = 0L;
			// The press swings the custom clip right away; a deflect parry swaps it for vanilla's punch.
			startClip(arm);
		}

		PacketDistributor.sendToServer(new ParryPayload(arm));
	}

	/**
	 * The button came up. The cooldown starts here, not on the press, so the shockwave that lands
	 * 0.7s later still falls inside it. If the blast never went off, the fist just comes back.
	 */
	private static void checkKnuckleRelease() {
		if (knuckleHoldKey == null || knuckleHoldKey.isDown()) {
			return;
		}

		knuckleHoldKey = null;
		// A plain tap leaves only the 0.87s punch animation lock. A blast that went off is
		// already locked by its reload animation; after that the exhaustion meter takes over.
		if (!knuckleBlasted) {
			COOLDOWNS[ArmType.KNUCKLEBLASTER.ordinal()] = Math.max(
					COOLDOWNS[ArmType.KNUCKLEBLASTER.ordinal()], ArmType.KNUCKLE_TAP_LOCK_TICKS);
		}
		// The server needs the release either way: it holds the arm until the button is up.
		PacketDistributor.sendToServer(new KnuckleReleasePayload());

		if (knucklePunchMillis <= 0L || knuckleJoltMillis > 0L) {
			return;
		}

		// No shockwave, so nothing to reload: the fist just comes back.
		startKnuckleJolt(false);
	}

	/** Current shared punch meter, for the HUD. 2 is full and 1 is the punch threshold. */
	public static double getExhaustion() {
		return exhaustion;
	}

	/** The held punch paid off: jolt the fist back, then play the reload clip. */
	public static void onKnuckleBlast() {
		if (knucklePunchMillis <= 0L || knuckleJoltMillis > 0L) {
			return;
		}

		knuckleBlasted = true;
		startKnuckleJolt(true);
	}

	/**
	 * The parry connected: flash the screen and freeze the game for half a second. A melee parry
	 * restarts the custom clip; a deflect parry (projectile, TNT, boosted shot) drops it and plays
	 * vanilla's punch instead.
	 */
	public static void onParriedHit(boolean deflect, ArmType arm) {
		long now = System.currentTimeMillis();

		if (deflect) {
			clipActive = false;

			if (arm.knuckleblaster()) {
				// It is already out and stays out; its jolt comes with the shockwave.
				punchStartMillis = 0L;
			} else {
				punchArm = arm;

				// The hit-stop stops the client's ticks, so the punch is drawn on our own clock,
				// starting the moment the freeze ends: nothing else can steal that from it.
				punchStartMillis = now + FREEZE_MILLIS;
			}
		} else if (clipActive) {
			// Hold the arm where the swing connected; the rest of the punch plays once the freeze ends.
			clipPausedAtMillis = now;
		}

		flashUntil = now + FLASH_MILLIS;
		freezeUntil = now + FREEZE_MILLIS;
	}

	private static void startClip(ArmType arm) {
		animStartMillis = System.currentTimeMillis();
		clipPausedAtMillis = -1L;
		clipPausedTotalMillis = 0L;
		clipActive = true;
		clipArm = arm;
		// A new swing replaces any punch still playing out from a previous hit-stop.
		punchStartMillis = 0L;
	}

	/** The same white flash a parry gets, played when a mace hits a mob. */
	public static void onMaceHitFlash() {
		flashUntil = System.currentTimeMillis() + FLASH_MILLIS;
	}

	/** True while the hit-stop freeze frame is running. */
	public static boolean isFreezeFrameActive() {
		return System.currentTimeMillis() < freezeUntil;
	}

	/** Seconds into the custom clip, or a negative value when it is not playing. */
	private static float animationSeconds() {
		if (!clipActive) {
			return -1.0F;
		}

		long now = System.currentTimeMillis();

		// The freeze frame stops the client's ticks, so the clip is held here instead of running on.
		if (clipPausedAtMillis > 0L && now >= freezeUntil) {
			clipPausedTotalMillis += freezeUntil - clipPausedAtMillis;
			clipPausedAtMillis = -1L;
		}

		long elapsed = now - animStartMillis - clipPausedTotalMillis;

		if (clipPausedAtMillis > 0L) {
			elapsed -= now - clipPausedAtMillis;
		}

		if (elapsed < 0L || elapsed >= ParryAnim.DEFLECT.durationMillis()) {
			clipActive = false;

			return -1.0F;
		}

		return elapsed / 1000.0F;
	}

	/** White flash over the whole screen, fading out over the half second after the parry. */
	private static void onRenderGui(RenderGuiEvent.Post event) {
		long remaining = flashUntil - System.currentTimeMillis();

		if (remaining <= 0L) {
			return;
		}

		float strength = Mth.clamp(remaining / (float) FLASH_MILLIS, 0.0F, 1.0F);
		int alpha = Math.round(FLASH_ALPHA * strength * 255.0F);

		if (alpha <= 0) {
			return;
		}

		GuiGraphics graphics = event.getGuiGraphics();
		graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (alpha << 24) | 0xFFFFFF);
	}

	/**
	 * Throws the offhand out along the deflect clip. With an item in hand the item follows the clip;
	 * with an empty hand the arm is drawn here, wearing its arm skin instead of the player's own.
	 */
	private static void onRenderHand(RenderHandEvent event) {
		if (event.getHand() != InteractionHand.OFF_HAND) {
			return;
		}

		float seconds = animationSeconds();

		if (seconds < 0.0F) {
			// The whiplash is thrown and pulled straight back, so it comes before everything else.
			float[] whiplash = whiplashSample();

			if (whiplash != null) {
				renderWhiplash(event, whiplash);

				return;
			}

			// The knuckleblaster is held straight out until its blast, so it comes before the rest.
			float knuckle = knuckleExtension();

			if (knuckle >= 0.0F) {
				renderKnuckle(event, knuckle);

				return;
			}

			float punch = punchProgress();

			if (punch >= 0.0F) {
				renderPunch(event, punch);

				return;
			}

			// Nothing is being thrown, so the arm may still be re-cocking after a knuckleblaster punch.
			float reload = reloadProgress();

			if (reload >= 0.0F) {
				renderReload(event, reload);

				return;
			}

			Minecraft client = Minecraft.getInstance();
			LocalPlayer player = client.player;

			// Even at rest, the offhand hand is drawn under a held item, so the item reads as
			// held instead of floating in the corner on its own.
			if (player != null && !event.getItemStack().isEmpty()
					&& !player.isScoping() && !player.isInvisible()) {
				drawRestingOffhandArm(event, player);
				renderRestingItem(event, player);
				event.setCanceled(true);
			}

			return;
		}

		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null) {
			return;
		}

		// A left-handed player's offhand is the right arm, so the whole clip is mirrored.
		boolean mirror = player.getMainArm() == HumanoidArm.LEFT;
		float[] hand = ParryAnim.DEFLECT.sample(seconds, mirror);

		PoseStack pose = event.getPoseStack();

		if (!event.getItemStack().isEmpty()) {
			pose.translate(0.0F, HAND_LIFT, 0.0F);
			applyClip(pose, hand, mirror);
			pose.pushPose();
			drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
					0.0F, event.getEquipProgress(), clipArm);
			pose.popPose();
			renderHeldItem(pose, event, player, event.getEquipProgress());
			event.setCanceled(true);
			return;
		}

		if (player.isScoping() || player.isInvisible()) {
			return;
		}

		float visibility = ParryAnim.DEFLECT.visibility(seconds);

		pose.pushPose();
		pose.translate(0.0F, HAND_LIFT * visibility, 0.0F);
		applyClip(pose, hand, mirror);

		drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				0.0F, event.getEquipProgress(), clipArm);

		pose.popPose();

		// Vanilla would draw the same arm again after this event, with its own swing on top.
		event.setCanceled(true);
	}

	/**
	 * The deflect punch, drawn on wall-clock time through vanilla's own arm punch. The hit-stop stops
	 * the game's ticks and Better Combat takes over the player's swing state, so a plain offhand swing
	 * can pass by without the arm ever moving; this cannot, because it does not need a tick to play.
	 */
	private static void renderPunch(RenderHandEvent event, float progress) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null) {
			return;
		}

		PoseStack pose = event.getPoseStack();

		// The offhand arm sits low in the corner, so the punch is lifted into view.
		pose.translate(0.0F, PUNCH_LIFT, 0.0F);

		if (!event.getItemStack().isEmpty()) {
			drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
					progress, event.getEquipProgress(), punchArm);
			pose.pushPose();
			float side = player.getMainArm() == HumanoidArm.LEFT ? 1.0F : -1.0F;
			float root = Mth.sqrt(progress);
			float drop = -0.3F * Mth.sin(root * (float) Math.PI);
			float lift = 0.4F * Mth.sin(root * (float) Math.PI * 2.0F);
			float back = -0.4F * Mth.sin(progress * (float) Math.PI);
			pose.translate(side * drop, lift, back);
			applyPunchSwing(pose, player, progress);
			renderHeldItem(pose, event, player, event.getEquipProgress());
			pose.popPose();
			event.setCanceled(true);

			return;
		}

		if (player.isScoping() || player.isInvisible()) {
			return;
		}

		drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				progress, event.getEquipProgress(), punchArm);

		// Vanilla would draw the same arm again after this event.
		event.setCanceled(true);
	}

	/** The vanilla hand-jab swing, so a held item punches with the arm. */
	private static void applyPunchSwing(PoseStack pose, LocalPlayer player, float progress) {
		int i = player.getMainArm() == HumanoidArm.LEFT ? 1 : -1;
		float f = Mth.sin(progress * progress * (float) Math.PI);
		pose.mulPose(Axis.YP.rotationDegrees(i * (45.0F + f * -20.0F)));
		float g = Mth.sin(Mth.sqrt(progress) * (float) Math.PI);
		pose.mulPose(Axis.ZP.rotationDegrees(i * g * -20.0F));
		pose.mulPose(Axis.XP.rotationDegrees(g * -80.0F));
		pose.mulPose(Axis.YP.rotationDegrees(i * -45.0F));
	}

	/** 0..1 through the punch arc on wall clock, or a negative value when no punch is playing. */
	private static float punchProgress() {
		if (punchStartMillis <= 0L) {
			return -1.0F;
		}

		long elapsed = System.currentTimeMillis() - punchStartMillis;

		if (elapsed < 0L) {
			// The hit-stop is still running.
			return -1.0F;
		}

		if (elapsed >= PUNCH_MILLIS) {
			punchStartMillis = 0L;

			return -1.0F;
		}

		return elapsed / (float) PUNCH_MILLIS;
	}

	/**
	 * The reload starts as the punch clip ends and runs out exactly when the cooldown does, so the arm
	 * is busy for the whole wait and ready the moment it can punch again.
	 */
	/** Throws the knuckleblaster out and holds it there, waiting on the button. */
	private static void startKnuckle(ArmType arm, KeyMapping key) {
		knucklePunchMillis = System.currentTimeMillis();
		knuckleJoltMillis = 0L;
		knuckleBlasted = false;
		knuckleArm = arm;
		knuckleHoldKey = key;
		// A punch thrown while the last reload is still running takes the arm over from it.
		reloadStartMillis = 0L;
	}

	/**
	 * The fist snaps back after the blast, then the reload takes over and runs out with the cooldown:
	 * the arm is busy for the whole wait and ready the moment it can punch again.
	 */
	private static void startKnuckleJolt(boolean blasted) {
		long now = System.currentTimeMillis();

		knuckleJoltMillis = now;

		if (!blasted) {
			// Nothing was fired, so there is nothing to reload.
			return;
		}

		// The reload starts half a second after the blast and always plays at the pre-overhaul
		// speed, independent of the longer arm cooldown.
		reloadStartMillis = now + RELOAD_DELAY_MILLIS;
		reloadDurationMillis = RELOAD_MIN_MILLIS;
		reloadArm = knuckleArm;
	}

	/**
	 * How far the knuckleblaster is thrown out, 0 at rest: it snaps straight out, holds there until
	 * the shockwave, then jolts back through the rest pose.
	 */
	private static float knuckleExtension() {
		if (knucklePunchMillis <= 0L) {
			return -1.0F;
		}

		long now = System.currentTimeMillis();

		if (knuckleJoltMillis > 0L) {
			float t = (now - knuckleJoltMillis) / (float) KNUCKLE_JOLT_MILLIS;

			if (t >= 1.0F) {
				knucklePunchMillis = 0L;
				knuckleJoltMillis = 0L;

				return -1.0F;
			}

			float left = 1.0F - t;

			return left * left;
		}

		long elapsed = now - knucklePunchMillis;

		// The blast never came (a server that disagreed about the cooldown): do not stay stuck out.
		if (elapsed > KNUCKLE_HOLD_MILLIS + 500L) {
			startKnuckleJolt(false);

			return 1.0F;
		}

		if (elapsed < KNUCKLE_OUT_MILLIS) {
			float out = elapsed / (float) KNUCKLE_OUT_MILLIS;

			return 1.0F - (1.0F - out) * (1.0F - out);
		}

		return 1.0F;
	}

	/**
	 * True while the arm is thrown out or holding a catch: the winch is busy, so it cannot throw
	 * again until it starts reeling the spear home.
	 */
	private static void resetWhiplash() {
		whiplashStartMillis = 0L;
		whiplashLatched = false;
		whiplashChainEndMillis = 0L;
		whiplashFlightMillis = 0L;
	}

	/**
	 * When the pullback animation begins: the moment the whiplash starts to come home. A whiff
	 * turns back once the spear has flown its flight, and a catch comes home once the winch lets
	 * go, which the server reports with the end of the pull. Negative while a catch is still being
	 * pulled and the arm is holding its last throw frame.
	 */
	private static long whiplashReelStart() {
		long throwEnd = whiplashStartMillis + WHIPLASH_WINDUP_MILLIS + WHIPLASH_THROW_MILLIS;

		if (whiplashLatched) {
			return whiplashChainEndMillis > 0L ? Math.max(throwEnd, whiplashChainEndMillis) : -1L;
		}

		long pullback = whiplashFlightMillis > 0L
				? whiplashStartMillis + whiplashFlightMillis
				: throwEnd + WHIPLASH_MISS_HOLD_MILLIS;

		// The throw always finishes first, so the pullback never plays on top of it.
		return Math.max(throwEnd, pullback);
	}

	private static boolean whiplashHolding() {
		if (whiplashStartMillis <= 0L) {
			return false;
		}

		long reelStart = whiplashReelStart();

		// A catch still on the winch is holding the arm out. Once the reel starts, the bob is on
		// its way home and the arm does not reset until it is back in the hand.
		return reelStart < 0L || System.currentTimeMillis() < reelStart + WHIPLASH_REEL_MILLIS;
	}

	/**
	 * The spear's chain for the local player: a hit holds the arm out for as long as the winch
	 * works, and the end of the pull is what starts the reel.
	 */
	public static void onWhiplashChain(boolean end, boolean attached, int flightMillis) {
		if (whiplashStartMillis <= 0L) {
			return;
		}

		if (end) {
			if (whiplashLatched) {
				// The catch is home: the arm lets go of the throw and starts its pullback now.
				whiplashChainEndMillis = System.currentTimeMillis();
			} else {
				// A whiff was taken away early, so there is nothing to reel in.
				resetWhiplash();
			}

			COOLDOWNS[ArmType.WHIPLASH.ordinal()] = 0;
		} else {
			whiplashLatched = attached;
			whiplashFlightMillis = flightMillis;

			if (attached) {
				whiplashChainEndMillis = 0L;
			}
		}
	}

	/**
	 * A whiff has no chain to say how long it lasts, so the client waits the throw out, then holds
	 * the key down for the time the spear takes to come home - the same 0.8s the server enforces.
	 */
	private static void trackWhiplash() {
		if (whiplashStartMillis <= 0L || whiplashLatched) {
			return;
		}

		long elapsed = System.currentTimeMillis() - whiplashStartMillis;

		if (elapsed < WHIPLASH_WINDUP_MILLIS + WHIPLASH_THROW_MILLIS) {
			return;
		}

		int spent = (int) (elapsed / 50L);
		int left = Math.max(0, ArmType.WHIPLASH_PULLBACK_TICKS - spent);
		COOLDOWNS[ArmType.WHIPLASH.ordinal()] = Math.max(COOLDOWNS[ArmType.WHIPLASH.ordinal()], left);
	}

	/**
	 * The throw on wall clock: {reach, cock, shudder}, or null when the arm is not throwing. Reach is
	 * how far the arm is thrown out, cock how far it is wound back before the throw and hauled back
	 * past rest during the reel, and shudder the winch's vibration while the arm is out.
	 */
	private static float[] whiplashSample() {
		if (whiplashStartMillis <= 0L) {
			return null;
		}

		long now = System.currentTimeMillis();
		long elapsed = now - whiplashStartMillis;
		long windupEnd = WHIPLASH_WINDUP_MILLIS;
		long throwEnd = windupEnd + WHIPLASH_THROW_MILLIS;
		long reelStart = whiplashReelStart();

		if (reelStart >= 0L && now >= reelStart + WHIPLASH_REEL_MILLIS) {
			resetWhiplash();

			return null;
		}

		float reach;
		float cock;
		float shudder = 0.0F;

		if (elapsed < windupEnd) {
			// Wind-up on its own: the arm draws back before the throw starts.
			float wind = elapsed / (float) windupEnd;
			cock = 1.0F - (1.0F - wind) * (1.0F - wind);
			reach = 0.0F;
		} else if (elapsed < throwEnd) {
			// The throw on its own: from wound back to straight out, with no pullback in it.
			float thrown = (elapsed - windupEnd) / (float) WHIPLASH_THROW_MILLIS;
			cock = 1.0F - thrown;
			reach = 1.0F - (1.0F - thrown) * (1.0F - thrown);
		} else if (reelStart < 0L || now < reelStart) {
			// Hold the throw's last frame until the whiplash starts its pullback. A catch still
			// being pulled keeps the winch's shudder; a whiff holds still.
			reach = 1.0F;
			cock = 0.0F;
			shudder = whiplashLatched ? 0.009F * Mth.sin(now * 0.045F) : 0.0F;
		} else {
			float reel = (now - reelStart) / (float) WHIPLASH_REEL_MILLIS;
			reach = (1.0F - reel) * (1.0F - reel);
			// The hand is hauled back past its rest pose, then settles.
			cock = 0.55F * Mth.sin(reel * Mth.PI);
		}

		return new float[] { reach, cock, shudder };
	}

	/** The whiplash's arm: wound back, thrown out along the aim, then hauled home. */
	private static void renderWhiplash(RenderHandEvent event, float[] sample) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null) {
			return;
		}

		PoseStack pose = event.getPoseStack();
		boolean mirror = player.getMainArm() == HumanoidArm.LEFT;

		if (!event.getItemStack().isEmpty()) {
			// The item rides the whiplash bob, so only the throwing arm is drawn in the hand here.
			pose.translate(0.0F, HAND_LIFT, 0.0F);
			applyWhiplash(pose, sample, mirror);
			pose.pushPose();
			drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
					0.0F, event.getEquipProgress(), ArmType.WHIPLASH);
			pose.popPose();
			event.setCanceled(true);

			return;
		}

		if (player.isScoping() || player.isInvisible()) {
			return;
		}

		pose.pushPose();
		pose.translate(0.0F, HAND_LIFT, 0.0F);
		applyWhiplash(pose, sample, mirror);

		drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				0.0F, event.getEquipProgress(), ArmType.WHIPLASH);

		pose.popPose();

		event.setCanceled(true);
	}

	/**
	 * Along the aim and pivoting on the hand: the throw goes forward, the wind-up and the reel draw
	 * the arm back toward the shoulder, and the whole thing yaws and rolls as it goes so it reads as
	 * a thrown spear rather than a hand held up.
	 */
	private static void applyWhiplash(PoseStack pose, float[] sample, boolean mirror) {
		float reach = sample[0];
		float cock = sample[1];
		float shudder = sample[2];
		float side = mirror ? 1.0F : -1.0F;
		// Vanilla puts the first-person hand at about (0.56, -0.60, -0.72).
		float anchorX = mirror ? -0.56F : 0.56F;
		float anchorY = -0.60F;
		float anchorZ = -0.72F;

		// Out along the aim, a little toward the middle of the screen, with the winch's shudder.
		pose.translate(side * 0.12F * reach, -0.02F * reach, -0.52F * reach + shudder);
		// Wind-up and reel both pull the arm back and up toward the shoulder.
		pose.translate(0.0F, 0.12F * cock, 0.16F * cock);

		pose.translate(anchorX, anchorY, anchorZ);
		pose.mulPose(Axis.XP.rotationDegrees(-34.0F * reach + 26.0F * cock));
		pose.mulPose(Axis.YP.rotationDegrees(-side * 12.0F * reach));
		pose.mulPose(Axis.ZP.rotationDegrees(-side * 8.0F * reach));
		pose.translate(-anchorX, -anchorY, -anchorZ);
	}

	/** The held-out knuckleblaster, drawn here rather than by vanilla so it can stay out. */
	private static void renderKnuckle(RenderHandEvent event, float extension) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null) {
			return;
		}

		PoseStack pose = event.getPoseStack();
		boolean mirror = player.getMainArm() == HumanoidArm.LEFT;

		pose.translate(0.0F, KNUCKLE_LIFT * extension, 0.0F);

		if (!event.getItemStack().isEmpty()) {
			applyKnuckle(pose, extension, mirror);
			pose.pushPose();
			drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
					0.0F, event.getEquipProgress(), knuckleArm);
			pose.popPose();
			renderHeldItem(pose, event, player, event.getEquipProgress());
			event.setCanceled(true);

			return;
		}

		if (player.isScoping() || player.isInvisible()) {
			return;
		}

		applyKnuckle(pose, extension, mirror);

		drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				0.0F, event.getEquipProgress(), knuckleArm);

		event.setCanceled(true);
	}

	/**
	 * Along the aim rather than up: the fist goes out in front and a little toward the middle of the
	 * screen, so it reads as a jab from the corner instead of a hand held up.
	 */
	private static void applyKnuckle(PoseStack pose, float extension, boolean mirror) {
		float anchorX = mirror ? -0.56F : 0.56F;
		float anchorY = -0.60F;
		float anchorZ = -0.72F;

		pose.translate(-anchorX * 0.18F * extension, 0.05F * extension, -0.26F * extension);
		pose.translate(anchorX, anchorY, anchorZ);
		pose.mulPose(Axis.XP.rotationDegrees(-20.0F * extension));
		pose.translate(-anchorX, -anchorY, -anchorZ);
	}

	/** True while the knuckleblaster's reload clip is still due or playing. */
	private static boolean knuckleReloading() {
		if (reloadStartMillis <= 0L) {
			return false;
		}

		if (System.currentTimeMillis() >= reloadStartMillis + reloadDurationMillis) {
			reloadStartMillis = 0L;

			return false;
		}

		return true;
	}

	/** 0..1 through the reload on wall clock, or a negative value when none is running. */
	private static float reloadProgress() {
		if (reloadStartMillis <= 0L) {
			return -1.0F;
		}

		long elapsed = System.currentTimeMillis() - reloadStartMillis;

		if (elapsed < 0L) {
			// The punch clip is still playing.
			return -1.0F;
		}

		if (elapsed >= reloadDurationMillis) {
			reloadStartMillis = 0L;

			return -1.0F;
		}

		return elapsed / (float) reloadDurationMillis;
	}

	/**
	 * Draws the arm dropping away and re-cocking itself. The dipped arm is drawn here, so vanilla's
	 * own offhand draw is cancelled for as long as it is off its rest pose.
	 */
	private static void renderReload(RenderHandEvent event, float progress) {
		float height = reloadHeight(progress);

		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null) {
			return;
		}

		PoseStack pose = event.getPoseStack();
		boolean mirror = player.getMainArm() == HumanoidArm.LEFT;
		// Slides up from below the screen so the reload does not pop into place.
		float slide = Math.min(1.0F, progress / 0.06F);

		if (!event.getItemStack().isEmpty()) {
			pose.translate(0.0F, -0.5F * (1.0F - slide), 0.0F);
			applyReload(pose, progress, height, mirror);
			pose.pushPose();
			drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
					0.0F, event.getEquipProgress(), reloadArm);
			pose.popPose();
			renderHeldItem(pose, event, player, event.getEquipProgress());
			event.setCanceled(true);

			return;
		}

		if (player.isScoping() || player.isInvisible()) {
			return;
		}

		// The arm is lifted off the bottom of the screen, then slides the last part of the way in.
		pose.translate(0.0F, HAND_LIFT - 0.5F * (1.0F - slide), 0.0F);
		applyReload(pose, progress, height, mirror);

		drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				0.0F, event.getEquipProgress(), reloadArm);

		// Vanilla would draw the arm again at rest, over the reload.
		event.setCanceled(true);
	}

	/**
	 * The ULTRAKILL reload: the fist is thrown up above the hand, then hauled straight back down
	 * past its rest pose and settles. Returns 1 while it is up, negative while it is below rest.
	 */
	private static float reloadHeight(float progress) {
		if (progress < 0.3F) {
			float up = progress / 0.3F;

			return 1.0F - (1.0F - up) * (1.0F - up);
		}

		if (progress < 0.62F) {
			float down = (progress - 0.3F) / 0.32F;

			return 1.0F - 1.3F * down * down;
		}

		float settle = (progress - 0.62F) / 0.38F;

		return -0.3F * (1.0F - settle * settle);
	}

	/** Moves the fist straight up, then straight down, with a rattle while the arm works. */
	private static void applyReload(PoseStack pose, float progress, float height, boolean mirror) {
		float anchorX = mirror ? -0.56F : 0.56F;
		float anchorY = -0.60F;
		float anchorZ = -0.72F;
		float rattle = Mth.sin(progress * Mth.PI * 9.0F) * 0.012F * (1.0F - Math.abs(height));

		pose.translate(0.0F, 0.30F * height + rattle, -0.06F * Math.abs(height));
		pose.translate(anchorX, anchorY, anchorZ);
		pose.mulPose(Axis.XP.rotationDegrees(18.0F * height));
		pose.translate(-anchorX, -anchorY, -anchorZ);
	}

	/** Draws the held offhand item flat and facing the player, on the hand anchor. */
	private static void renderHeldItem(PoseStack pose, RenderHandEvent event, LocalPlayer player,
			float equipProgress) {
		float side = player.getMainArm() == HumanoidArm.LEFT ? 1.0F : -1.0F;
		pose.pushPose();
		pose.translate(side * 0.56F + side * ITEM_HAND_X,
				-0.52F + equipProgress * -0.6F + ITEM_HAND_Y, -0.72F + ITEM_HAND_Z);
		drawFlatItem(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				event.getItemStack(), side);
		pose.popPose();
	}

	/** The resting item sits flat on the front of the resting arm's hand. */
	private static void renderRestingItem(RenderHandEvent event, LocalPlayer player) {
		renderHeldItem(event.getPoseStack(), event, player, event.getEquipProgress());
	}

	/** Renders the item as a flat sprite facing the player, upright in the screen plane. */
	private static void drawFlatItem(PoseStack pose, MultiBufferSource buffers, int light,
			LocalPlayer player, ItemStack stack, float side) {
		pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		pose.mulPose(Axis.ZP.rotationDegrees(-side * ITEM_HAND_TILT));
		pose.scale(0.5F, 0.5F, 0.5F);
		Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, ItemDisplayContext.FIXED,
				false, pose, buffers, player.level(), light, OverlayTexture.NO_OVERLAY, 0);
	}

	/** Draws the resting offhand arm with vanilla's own first-person rotation and position. */
	private static void drawRestingOffhandArm(RenderHandEvent event, LocalPlayer player) {
		PoseStack pose = event.getPoseStack();
		pose.pushPose();
		drawOffhandArm(pose, event.getMultiBufferSource(), event.getPackedLight(), player,
				0.0F, event.getEquipProgress(), ArmClientState.local());
		pose.popPose();
	}

	/**
	 * The offhand arm, with the arm skin on it when the arm skins are turned on. Only this arm part
	 * gets the arm texture, so the rest of the player keeps their own skin.
	 */
	private static void drawOffhandArm(PoseStack pose, MultiBufferSource buffers, int light,
			LocalPlayer player, float swingProgress, float equipProgress, ArmType arm) {
		HumanoidArm side = player.getMainArm().getOpposite();

		if (!NetherMaySquakeConfig.armSkins()) {
			((ItemInHandRendererAccess) Minecraft.getInstance().gameRenderer.itemInHandRenderer)
					.offhandparry$renderPlayerArm(pose, buffers, light, equipProgress, swingProgress, side);

			return;
		}

		// Slim players get the slim arm skin, wide players the wide one.
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;

		ArmSkinRenderer.drawFirstPerson(pose, buffers, light, side, swingProgress, equipProgress,
				ArmTextures.of(arm, slim), slim);
	}

	/**
	 * Plays the clip on the pose stack. The rotations pivot around where the hand actually sits, not
	 * around the camera origin - rotating about the origin swung the whole arm across the view and
	 * through the near plane, which drew it enormous and distorted.
	 */
	private static void applyClip(PoseStack pose, float[] hand, boolean mirror) {
		// Vanilla puts the first-person hand at about (0.56, -0.60, -0.72).
		float anchorX = mirror ? -0.56F : 0.56F;
		float anchorY = -0.60F;
		float anchorZ = -0.72F;

		// The offset is applied first, in camera space, so the thrust really goes forward.
		pose.translate(hand[0], hand[1], hand[2]);
		pose.translate(anchorX, anchorY, anchorZ);
		pose.mulPose(Axis.XP.rotationDegrees(hand[3]));
		pose.mulPose(Axis.YP.rotationDegrees(hand[4]));
		pose.mulPose(Axis.ZP.rotationDegrees(hand[5]));
		pose.translate(-anchorX, -anchorY, -anchorZ);
	}
}
