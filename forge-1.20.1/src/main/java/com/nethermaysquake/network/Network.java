package com.nethermaysquake.network;

import java.util.function.BiConsumer;
import java.util.function.Function;

import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.goop.Goop;
import com.nethermaysquake.goop.network.EntityDamagePayload;
import com.nethermaysquake.goop.network.EntityDeathPayload;
import com.nethermaysquake.goop.network.EntityLandPayload;
import com.nethermaysquake.goop.network.ServerConnectionPayload;
import com.nethermaysquake.net.DesolationConfirmPayload;
import com.nethermaysquake.net.DesolationConfirmedPayload;
import com.nethermaysquake.net.EthanAnimPayload;
import com.nethermaysquake.net.EthanMusicPayload;
import com.offhandparry.net.ArmSelectPayload;
import com.offhandparry.net.ArmSwapPayload;
import com.offhandparry.net.KnuckleBlastPayload;
import com.offhandparry.net.KnuckleReleasePayload;
import com.offhandparry.net.ParryHitPayload;
import com.offhandparry.net.ParryPayload;
import com.offhandparry.net.ThrowAnvilPayload;
import com.offhandparry.net.WhiplashPayload;
import com.offhandparry.net.WhiplashSpawnPayload;
import com.offhandparry.parry.AnvilParry;
import com.offhandparry.parry.ParryManager;
import com.offhandparry.parry.WhiplashManager;

import dev.ultramovement.movement.SlidePose;
import dev.ultramovement.net.DashPayload;
import dev.ultramovement.net.MaceHitPayload;
import dev.ultramovement.net.SlamImpactPayload;
import dev.ultramovement.net.SlidePayload;
import dev.ultramovement.survival.SurvivalHandler;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** One Forge SimpleChannel carrying every packet the mod uses. */
public final class Network {
	private static final String PROTOCOL = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
			.named(new ResourceLocation("nethermaysquake", "main"))
			.networkProtocolVersion(() -> PROTOCOL)
			.clientAcceptedVersions(PROTOCOL::equals)
			.serverAcceptedVersions(PROTOCOL::equals)
			.simpleChannel();

	private static int nextId;

	private Network() {
	}

	public static void register() {
		// Client to server.
		server(ParryPayload.class, ParryPayload::write, ParryPayload::read, (msg, player) ->
				ParryManager.requestParry(player, msg.arm()));
		server(ArmSwapPayload.class, ArmSwapPayload::write, ArmSwapPayload::read, (msg, player) ->
				ParryManager.requestSwap(player, msg.arm()));
		server(WhiplashPayload.class, WhiplashPayload::write, WhiplashPayload::read, (msg, player) -> {
			if (msg.cancel()) {
				ParryManager.cancelWhiplash(player);
			} else {
				ParryManager.requestWhiplash(player);
			}
		});
		server(KnuckleReleasePayload.class, KnuckleReleasePayload::write, KnuckleReleasePayload::read,
				(msg, player) -> ParryManager.releaseKnuckle(player));
		server(ThrowAnvilPayload.class, ThrowAnvilPayload::write, ThrowAnvilPayload::read, (msg, player) ->
				AnvilParry.throwAnvil(player, msg.chargeTicks()));
		server(DesolationConfirmedPayload.class, DesolationConfirmedPayload::write,
				DesolationConfirmedPayload::read, (msg, player) -> BelowlandCompat.runDesolationConfirmed(player));
		server(DashPayload.class, DashPayload::write, DashPayload::read, (msg, player) ->
				SurvivalHandler.grantDashInvulnerability(player, msg.invulnerableTicks()));
		server(SlidePayload.class, SlidePayload::write, SlidePayload::read, (msg, player) ->
				SlidePose.setSliding(player, msg.sliding()));
		server(SlamImpactPayload.class, SlamImpactPayload::write, SlamImpactPayload::read, (msg, player) ->
				SurvivalHandler.slamImpact(player, msg.chargeTicks(), msg.power(), msg.damageMultiplier()));

		// Server to client.
		client(KnuckleBlastPayload.class, KnuckleBlastPayload::write, KnuckleBlastPayload::read);
		client(ParryHitPayload.class, ParryHitPayload::write, ParryHitPayload::read);
		client(WhiplashSpawnPayload.class, WhiplashSpawnPayload::write, WhiplashSpawnPayload::read);
		client(ArmSelectPayload.class, ArmSelectPayload::write, ArmSelectPayload::read);
		client(DesolationConfirmPayload.class, DesolationConfirmPayload::write, DesolationConfirmPayload::read);
		client(EthanAnimPayload.class, EthanAnimPayload::write, EthanAnimPayload::read);
		client(EthanMusicPayload.class, EthanMusicPayload::write, EthanMusicPayload::read);
		client(MaceHitPayload.class, MaceHitPayload::write, MaceHitPayload::read);
		client(ServerConnectionPayload.class, ServerConnectionPayload::write, ServerConnectionPayload::read);
		client(EntityDamagePayload.class, EntityDamagePayload::write, EntityDamagePayload::read);
		client(EntityDeathPayload.class, EntityDeathPayload::write, EntityDeathPayload::read);
		client(EntityLandPayload.class, EntityLandPayload::write, EntityLandPayload::read);
	}

	private static <T> void server(Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
			Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {
		CHANNEL.registerMessage(nextId++, type, encoder, decoder, (msg, ctx) -> {
			NetworkEvent.Context context = ctx.get();
			context.enqueueWork(() -> {
				ServerPlayer player = context.getSender();
				if (player != null) {
					handler.accept(msg, player);
				}
			});
			context.setPacketHandled(true);
		});
	}

	private static <T> void client(Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
			Function<FriendlyByteBuf, T> decoder) {
		CHANNEL.registerMessage(nextId++, type, encoder, decoder, (msg, ctx) -> {
			NetworkEvent.Context context = ctx.get();
			context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
					() -> () -> ClientPacketDispatcher.handle(msg)));
			context.setPacketHandled(true);
		});
	}

	public static boolean isRemotePresent(net.minecraft.network.Connection connection) {
		return connection != null && CHANNEL.isRemotePresent(connection);
	}

	public static void sendToServer(Object payload) {
		CHANNEL.sendToServer(payload);
	}

	public static void sendToPlayer(ServerPlayer player, Object payload) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
	}

	public static void sendToTracking(Entity entity, Object payload) {
		CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), payload);
	}

	public static void sendToTrackingEntity(Entity entity, Object payload) {
		CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), payload);
	}

	public static void sendToPlayersNear(Level level, double x, double y, double z, double radius,
			Object payload) {
		CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(null, x, y, z, radius,
				level.dimension())), payload);
	}
}
