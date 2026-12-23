package com.nethermaysquake.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

/**
 * Hooks the settings screen into the mod list, but only when Cloth Config is there to build it.
 * Without Cloth Config the button is simply absent and the config file still works on its own.
 */
public final class ConfigScreens {
	private static final String CLOTH_CONFIG = "cloth_config";

	private ConfigScreens() {
	}

	public static void register() {
		if (!ModList.get().isLoaded(CLOTH_CONFIG)) {
			return;
		}

		ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory(
						(minecraft, parent) -> NetherMaySquakeConfigScreen.create(parent)));
	}
}
