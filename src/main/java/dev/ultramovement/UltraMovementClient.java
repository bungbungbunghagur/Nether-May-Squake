package dev.ultramovement;

import dev.ultramovement.client.DashIndicatorLayer;
import dev.ultramovement.client.MaceClient;
import dev.ultramovement.movement.ClientMovement;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import org.lwjgl.glfw.GLFW;

/**
 * Client-only setup for the movement half. Referenced exclusively behind a dist check so dedicated
 * servers never load it. The settings screen is registered once, by the merged mod, not here.
 */
public final class UltraMovementClient {
	public static KeyMapping dashKey;
	/** Set only by a real button press, never by the key repeat of a held button. */
	private static boolean dashPressPending;

	private UltraMovementClient() {
	}

	public static void init(IEventBus modBus) {
		modBus.addListener(UltraMovementClient::registerKeys);
		modBus.addListener(UltraMovementClient::registerGuiLayers);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onClientTick);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onKeyInput);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onMouseInput);
		MaceClient.register();
	}

	private static void registerKeys(RegisterKeyMappingsEvent event) {
		dashKey = new KeyMapping("key.ultramovement.dash", GLFW.GLFW_KEY_LEFT_ALT, "category.ultramovement");
		event.register(dashKey);
	}

	private static void registerGuiLayers(RegisterGuiLayersEvent event) {
		event.registerAbove(VanillaGuiLayers.CROSSHAIR, UltraMovement.id("dash_charges"), new DashIndicatorLayer());
	}

	private static void onClientTick(ClientTickEvent.Post event) {
		ClientMovement.tick(Minecraft.getInstance());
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
		if (client.player == null || client.screen != null || dashKey == null) {
			return;
		}
		if (dashKey.getKey().equals(key)) {
			dashPressPending = true;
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
}
