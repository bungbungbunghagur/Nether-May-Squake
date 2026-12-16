package dev.ultramovement.net;

import dev.ultramovement.UltraMovement;
import dev.ultramovement.client.MaceClient;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A mace swing landed on a mob. The client freezes the game for a moment, letting the player turn
 * the camera, and only after that freeze fires the wind burst along the direction now looked at.
 */
public record MaceHitPayload(double x, double y, double z) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MaceHitPayload> TYPE =
            new CustomPacketPayload.Type<>(UltraMovement.id("mace_hit"));

    public static final StreamCodec<ByteBuf, MaceHitPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, MaceHitPayload::x,
            ByteBufCodecs.DOUBLE, MaceHitPayload::y,
            ByteBufCodecs.DOUBLE, MaceHitPayload::z,
            MaceHitPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MaceHitPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            context.enqueueWork(() -> MaceClient.onMaceHit(payload.x(), payload.y(), payload.z()));
        }
    }
}
