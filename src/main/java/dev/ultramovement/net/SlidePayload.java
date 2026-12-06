package dev.ultramovement.net;

import dev.ultramovement.UltraMovement;
import dev.ultramovement.movement.SlidePose;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Tells the server that the player is sliding. The server resolves block collisions for
 * every movement packet, so it needs the same 0.6 tall hitbox or it pushes the player
 * straight back out of the gap they slid into.
 */
public record SlidePayload(boolean sliding) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SlidePayload> TYPE =
            new CustomPacketPayload.Type<>(UltraMovement.id("slide"));

    public static final StreamCodec<ByteBuf, SlidePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SlidePayload::sliding,
            SlidePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlidePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SlidePose.setSliding(player, payload.sliding());
        }
    }
}
