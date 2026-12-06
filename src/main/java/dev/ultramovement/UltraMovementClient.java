package dev.ultramovement;

import dev.ultramovement.client.DashIndicatorLayer;
import dev.ultramovement.movement.ClientMovement;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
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

	private UltraMovementClient() {
	}

	public static void init(IEventBus modBus) {
		modBus.addListener(UltraMovementClient::registerKeys);
		modBus.addListener(UltraMovementClient::registerGuiLayers);
		NeoForge.EVENT_BUS.addListener(UltraMovementClient::onClientTick);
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
}
