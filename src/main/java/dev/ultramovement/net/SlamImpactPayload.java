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
 * Sent when a slam hits the ground, with the run-up it banked. Movement is client driven,
 * but damage is resolved on the server, so the impact has to be reported.
 */
public record SlamImpactPayload(int chargeTicks, boolean power, float damageMultiplier)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SlamImpactPayload> TYPE =
            new CustomPacketPayload.Type<>(UltraMovement.id("slam_impact"));

    public static final StreamCodec<ByteBuf, SlamImpactPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SlamImpactPayload::chargeTicks,
            ByteBufCodecs.BOOL, SlamImpactPayload::power,
            ByteBufCodecs.FLOAT, SlamImpactPayload::damageMultiplier,
            SlamImpactPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlamImpactPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SurvivalHandler.slamImpact(player, payload.chargeTicks(), payload.power(),
                    payload.damageMultiplier());
        }
    }
}
