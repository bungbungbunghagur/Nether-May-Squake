package dev.ultramovement;

import com.nethermaysquake.goop.network.EntityDamagePayload;
import com.nethermaysquake.goop.network.EntityDeathPayload;
import com.nethermaysquake.goop.network.EntityLandPayload;
import com.nethermaysquake.goop.network.ServerConnectionPayload;
import com.nethermaysquake.goop.particle.ParticleEffects;
import dev.ultramovement.net.DashPayload;
import dev.ultramovement.net.MaceHitPayload;
import dev.ultramovement.net.SlamImpactPayload;
import dev.ultramovement.net.SlidePayload;

import com.nethermaysquake.NetherMaySquake;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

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
		modBus.addListener(UltraMovement::registerPayloads);
		NeoForge.EVENT_BUS.addListener(UltraMovement::onPlayerLoggedIn);

		if (FMLEnvironment.dist == Dist.CLIENT) {
			UltraMovementClient.init(modBus);
		}
	}

	/** Tells the joining client that this server handles Goop blood emitters itself. */
	private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			PacketDistributor.sendToPlayer(player, new ServerConnectionPayload());
		}
	}

	private static void registerPayloads(RegisterPayloadHandlersEvent event) {
					event.registrar("1")
				.playToServer(DashPayload.TYPE, DashPayload.STREAM_CODEC, DashPayload::handle)
				.playToServer(SlidePayload.TYPE, SlidePayload.STREAM_CODEC, SlidePayload::handle)
				.playToServer(SlamImpactPayload.TYPE, SlamImpactPayload.STREAM_CODEC, SlamImpactPayload::handle)
				.playToClient(MaceHitPayload.TYPE, MaceHitPayload.STREAM_CODEC, MaceHitPayload::handle)
				.playToClient(ServerConnectionPayload.TYPE, ServerConnectionPayload.STREAM_CODEC, ServerConnectionPayload::handle)
				.playToClient(EntityDamagePayload.TYPE, EntityDamagePayload.STREAM_CODEC, EntityDamagePayload::handle)
				.playToClient(EntityDeathPayload.TYPE, EntityDeathPayload.STREAM_CODEC, EntityDeathPayload::handle)
				.playToClient(EntityLandPayload.TYPE, EntityLandPayload.STREAM_CODEC, EntityLandPayload::handle);
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
	}
}
