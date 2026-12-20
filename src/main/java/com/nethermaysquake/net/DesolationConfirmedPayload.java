package com.nethermaysquake.net;

import com.nethermaysquake.NetherMaySquake;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client said Yes to the Desolation popup, so the release should go through. */
public record DesolationConfirmedPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DesolationConfirmedPayload> TYPE =
            new CustomPacketPayload.Type<>(NetherMaySquake.id("desolation_confirmed"));
    public static final StreamCodec<ByteBuf, DesolationConfirmedPayload> STREAM_CODEC =
            StreamCodec.unit(new DesolationConfirmedPayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
