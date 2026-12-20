package com.nethermaysquake.net;

import com.nethermaysquake.NetherMaySquake;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server asks the client to confirm using Desolation near Ethan's Ingot. */
public record DesolationConfirmPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DesolationConfirmPayload> TYPE =
            new CustomPacketPayload.Type<>(NetherMaySquake.id("desolation_confirm"));
    public static final StreamCodec<ByteBuf, DesolationConfirmPayload> STREAM_CODEC =
            StreamCodec.unit(new DesolationConfirmPayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
