package dev.ultramovement;

import dev.ultramovement.net.DashPayload;
import dev.ultramovement.net.MaceHitPayload;
import dev.ultramovement.net.SlamImpactPayload;
import dev.ultramovement.net.SlidePayload;

import com.nethermaysquake.NetherMaySquake;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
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
		modBus.addListener(UltraMovement::registerPayloads);

		if (FMLEnvironment.dist == Dist.CLIENT) {
			UltraMovementClient.init(modBus);
		}
	}

	private static void registerPayloads(RegisterPayloadHandlersEvent event) {
					event.registrar("1")
				.playToServer(DashPayload.TYPE, DashPayload.STREAM_CODEC, DashPayload::handle)
				.playToServer(SlidePayload.TYPE, SlidePayload.STREAM_CODEC, SlidePayload::handle)
				.playToServer(SlamImpactPayload.TYPE, SlamImpactPayload.STREAM_CODEC, SlamImpactPayload::handle)
				.playToClient(MaceHitPayload.TYPE, MaceHitPayload.STREAM_CODEC, MaceHitPayload::handle);
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
	}
}
