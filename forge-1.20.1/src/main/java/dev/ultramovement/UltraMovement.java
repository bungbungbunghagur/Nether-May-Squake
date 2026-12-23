package dev.ultramovement;

import com.nethermaysquake.goop.network.ServerConnectionPayload;
import com.nethermaysquake.goop.particle.ParticleEffects;
import com.nethermaysquake.network.Network;

import com.nethermaysquake.NetherMaySquake;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

import org.slf4j.Logger;

/**
 * The movement half of Nether May Squake: dash, slide, wall jump, slam and blood healing.
 *
 * <p>It used to be its own mod ({@code ultramovement}); the resource namespace is left as it was, so
 * the sounds and the slam damage type keep working untouched. It is started by
 * {@link NetherMaySquake} rather than by its own {@code @Mod}.</p>
 */
public final class UltraMovement {
	/** Resource namespace of everything this half registers: sounds, damage type, walk speed id. */
	public static final String NAMESPACE = "ultramovement";
	public static final Logger LOGGER = NetherMaySquake.LOGGER;

	private UltraMovement() {
	}

	public static void init(IEventBus modBus) {
		ModSounds.init(modBus);
		ParticleEffects.PARTICLE_TYPES.register(modBus);
		MinecraftForge.EVENT_BUS.addListener(UltraMovement::onPlayerLoggedIn);

		if (FMLEnvironment.dist == Dist.CLIENT) {
			UltraMovementClient.init(modBus);
		}
	}

	/** Tells the joining client that this server handles Goop blood emitters itself. */
	private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			Network.sendToPlayer(player, new ServerConnectionPayload());
		}
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(NAMESPACE, path);
	}
}
