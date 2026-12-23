package com.nethermaysquake;

import com.nethermaysquake.client.ConfigScreens;
import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.config.MovementConfig;
import com.nethermaysquake.config.NetherMaySquakeConfig;
import com.nethermaysquake.network.Network;

import dev.ultramovement.UltraMovement;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.ModLoadingContext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Nether May Squake: ULTRA Arms (parry, Feedbacker, Knuckleblaster, Whiplash) and UltraMovement
 * (dash, slide, wall jump, slam, blood healing) in one mod.
 *
 * <p>Forge 1.20.1 backport. Both halves used to be their own mod with their own config file and
 * screen. They keep their own code and their own resource namespaces, but boot from here, share
 * this one config file ({@code config/nethermaysquake-common.toml}) and one settings screen.</p>
 */
@Mod(NetherMaySquake.MOD_ID)
public class NetherMaySquake {
	public static final String MOD_ID = "nethermaysquake";
	public static final Logger LOGGER = LoggerFactory.getLogger("Nether May Squake");

	public NetherMaySquake() {
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, NetherMaySquakeConfig.SPEC);

		modBus.addListener(this::onConfigLoaded);
		modBus.addListener(this::onConfigReloaded);

		Network.register();
		com.offhandparry.OffhandParry.init(modBus);
		UltraMovement.init(modBus);

		if (FMLEnvironment.dist.isClient()) {
			// Only adds a screen when Cloth Config is installed; otherwise there is no button.
			ConfigScreens.register();
		}

		if (BelowlandCompat.isBelowlandLoaded()) {
			// Ethan's phase 2 is set to 1024 HP, the vanilla max-health cap.
			BelowlandCompat.raiseMaxHealthLimit();
		}

		LOGGER.info("Nether May Squake loaded: ULTRA Arms + UltraMovement (Forge 1.20.1).");
	}

	/** The movement code reads typed fields, so the file is copied into them as soon as it is there. */
	private void onConfigLoaded(ModConfigEvent.Loading event) {
		if (event.getConfig().getSpec() == NetherMaySquakeConfig.SPEC) {
			MovementConfig.syncFromSpec();
		}
	}

	/** Hand edits in the toml and {@code /reload} land here. */
	private void onConfigReloaded(ModConfigEvent.Reloading event) {
		if (event.getConfig().getSpec() == NetherMaySquakeConfig.SPEC) {
			MovementConfig.syncFromSpec();
		}
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}
}
