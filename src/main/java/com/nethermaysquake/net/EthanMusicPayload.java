package com.nethermaysquake.net;

import com.nethermaysquake.NetherMaySquake;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells clients to start or stop a boss intro or fight music track. */
public record EthanMusicPayload(boolean play, boolean intro, boolean pheely)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<EthanMusicPayload> TYPE =
            new CustomPacketPayload.Type<>(NetherMaySquake.id("ethan_music"));
    public static final StreamCodec<ByteBuf, EthanMusicPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, EthanMusicPayload::play,
            ByteBufCodecs.BOOL, EthanMusicPayload::intro,
            ByteBufCodecs.BOOL, EthanMusicPayload::pheely,
            EthanMusicPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
