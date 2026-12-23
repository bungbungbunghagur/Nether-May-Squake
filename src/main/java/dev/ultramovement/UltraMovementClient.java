package dev.ultramovement;

import com.nethermaysquake.config.MovementConfig;
import com.nethermaysquake.goop.client.GoopClient;
import dev.ultramovement.client.DashIndicatorLayer;
import dev.ultramovement.client.MaceClient;
import dev.ultramovement.client.UltraHudLayer;
import dev.ultramovement.movement.ClientMovement;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import org.lwjgl.glfw.GLFW;

/**
 * Client-only setup for the movement half. Referenced exclusively behind a dist check so dedicated
 * servers never load it. The settings screen is registered once, by the merged mod, not here.
 */
public final class UltraMovementClient {
	public static KeyMapping dashKey;
	/** Current camera roll in degrees, smoothed toward the strafe direction. */
	private static float cameraRoll;
	private static long lastRollNanos;
	/** Set only by a real button press, never by the key repeat of a held button. */
	private static boolean dashPressPending;
	/** Set only by a real jump press, never by the key repeat of a held button. */
	private static boolean jumpPressPending;

	private UltraMovementClient() {
	}

	public static void init(IEventBus modBus) {
		modBus.addListener(UltraMovementClient::registerKeys);
		modBus.addListener(UltraMovementClient::registerGuiLayers);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onClientTick);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onMovementInput);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onKeyInput);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onMouseInput);
		NeoForge.EVENT_BUS.addListener(UltraHudLayer::onRenderLevelStage);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onCameraAngles);
		GoopClient.init(modBus);
		MaceClient.register();
	}

	private static void registerKeys(RegisterKeyMappingsEvent event) {
		dashKey = new KeyMapping("key.ultramovement.dash", GLFW.GLFW_KEY_LEFT_SHIFT, "category.ultramovement");
		event.register(dashKey);
	}

	private static void registerGuiLayers(RegisterGuiLayersEvent event) {
		event.registerAbove(VanillaGuiLayers.CROSSHAIR, UltraMovement.id("dash_charges"), new DashIndicatorLayer());
		event.registerAbove(VanillaGuiLayers.HOTBAR, UltraMovement.id("ultrakill_hud"), new UltraHudLayer());
		event.registerAboveAll(UltraMovement.id("ultrakill_hud_overlay"), UltraHudLayer.overlayLayer());
	}

	private static void onClientTick(ClientTickEvent.Post event) {
		ClientMovement.tick(Minecraft.getInstance());
	}

	/**
	 * Rolls the camera a little when the player moves sideways. Horizontal velocity is projected
	 * onto the camera's right vector, so moving forward or standing still gives no roll.
	 */
	private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		long now = System.nanoTime();
		float dt = lastRollNanos == 0L ? 0.016F : Math.min(0.1F, (now - lastRollNanos) / 1.0E9F);
		lastRollNanos = now;
		if (player == null || !client.options.getCameraType().isFirstPerson()
				|| !MovementConfig.get().headRolling) {
			cameraRoll *= Math.max(0.0F, 1.0F - dt * 10.0F);
			return;
		}
		float yawRad = (float) Math.toRadians(event.getYaw());
		var velocity = player.getDeltaMovement();
		float strafe = (float) (-(velocity.x * Math.cos(yawRad) + velocity.z * Math.sin(yawRad)));
		float target = Mth.clamp(strafe * 3.0F, -6.0F, 6.0F);
		cameraRoll += (target - cameraRoll) * (1.0F - (float) Math.exp(-dt * 9.0F));
		if (Math.abs(cameraRoll) > 0.01F) {
			event.setRoll(event.getRoll() + cameraRoll);
		}
	}

	private static void onMovementInput(MovementInputUpdateEvent event) {
		if (event.getEntity() instanceof LocalPlayer player && ClientMovement.suppressHeldGroundJump(player)) {
			event.getInput().jumping = false;
		}
	}

	private static void onKeyInput(InputEvent.Key event) {
		if (event.getAction() == GLFW.GLFW_PRESS) {
			rawPress(InputConstants.getKey(event.getKey(), event.getScanCode()));
		}
	}

	private static void onMouseInput(InputEvent.MouseButton.Pre event) {
		if (event.getAction() == GLFW.GLFW_PRESS) {
			rawPress(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
		}
	}

	private static void rawPress(InputConstants.Key key) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.screen != null) {
			return;
		}
		if (dashKey != null && dashKey.getKey().equals(key)) {
			dashPressPending = true;
		}
		if (client.options.keyJump != null && client.options.keyJump.getKey().equals(key)) {
			jumpPressPending = true;
		}
	}

	/**
	 * One real press of the dash button. The queued vanilla clicks are always drained so the OS key
	 * repeat from holding the button down can never throw a second dash.
	 */
	public static boolean consumeDashPress() {
		if (dashKey != null) {
			while (dashKey.consumeClick()) {
				// Drained on purpose: only rawPress may make a dash.
			}
		}
		if (dashPressPending) {
			dashPressPending = false;
			return true;
		}
		return false;
	}

	/**
	 * One real press of the jump button. Vanilla click events are drained because the OS key repeat
	 * of a held key also sends them, which would make a held jump count as a fresh press.
	 */
	public static boolean consumeJumpPress() {
		Minecraft client = Minecraft.getInstance();
		if (client.options.keyJump != null) {
			while (client.options.keyJump.consumeClick()) {
				// Drained on purpose: only a real press may jump.
			}
		}
		if (jumpPressPending) {
			jumpPressPending = false;
			return true;
		}
		return false;
	}

	public static void clearJumpPress() {
		jumpPressPending = false;
	}
}
