package dev.ultramovement.net;

import dev.ultramovement.UltraMovement;
import dev.ultramovement.survival.SurvivalHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent from the client when a dash starts so the server can grant damage immunity.
 * Movement itself is client driven, but damage is resolved on the server.
 */
public record DashPayload(int invulnerableTicks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DashPayload> TYPE =
            new CustomPacketPayload.Type<>(UltraMovement.id("dash"));

    public static final StreamCodec<ByteBuf, DashPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DashPayload::invulnerableTicks,
            DashPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DashPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SurvivalHandler.grantDashInvulnerability(player, payload.invulnerableTicks());
        }
    }
}
