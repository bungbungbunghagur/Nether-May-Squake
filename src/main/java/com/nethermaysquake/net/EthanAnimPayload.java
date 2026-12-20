package com.nethermaysquake.net;

import com.nethermaysquake.NetherMaySquake;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells nearby clients which attack animation Ethan Prime is playing, so his vanilla humanoid
 * model moves for each Minos move. Animation ids are shared through this class.
 */
public record EthanAnimPayload(int entityId, int anim, int durationTicks)
        implements CustomPacketPayload {
    public static final int PUNCH_RIGHT = 1;
    public static final int PUNCH_LEFT = 2;
    public static final int KICK_RIGHT = 3;
    public static final int KICK_LEFT = 4;
    public static final int DROPKICK = 5;
    public static final int DIVE = 6;
    public static final int SLAM = 7;
    public static final int UPPERCUT = 8;
    public static final int OVERHEAD = 9;
    public static final int SERPENT_THROW = 10;
    /** Belowland's phase 2 enrage transition, played when Ethan reaches 0 HP the first time. */
    public static final int PHASE_TRANSITION = 11;
    /** Minos Prime outro pose while he floats up and breaks apart. */
    public static final int OUTRO = 12;

    public static final CustomPacketPayload.Type<EthanAnimPayload> TYPE =
            new CustomPacketPayload.Type<>(NetherMaySquake.id("ethan_anim"));
    public static final StreamCodec<ByteBuf, EthanAnimPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EthanAnimPayload::entityId,
            ByteBufCodecs.VAR_INT, EthanAnimPayload::anim,
            ByteBufCodecs.VAR_INT, EthanAnimPayload::durationTicks,
            EthanAnimPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
