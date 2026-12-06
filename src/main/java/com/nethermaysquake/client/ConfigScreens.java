package com.nethermaysquake.client;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Hooks the settings screen into the mod list, but only when Cloth Config is there to build it.
 * Without Cloth Config the button is simply absent and the config file still works on its own.
 */
public final class ConfigScreens {
	private static final String CLOTH_CONFIG = "cloth_config";

	private ConfigScreens() {
	}

	public static void register(ModContainer container) {
		if (!ModList.get().isLoaded(CLOTH_CONFIG)) {
			return;
		}

		container.registerExtensionPoint(IConfigScreenFactory.class,
				(mod, parent) -> NetherMaySquakeConfigScreen.create(parent));
	}
}
