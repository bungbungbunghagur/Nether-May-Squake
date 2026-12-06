package com.offhandparry.net;

import java.util.UUID;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Which arm a player has equipped, sent to everyone who can see them (and to themselves). */
public record ArmSelectPayload(UUID player, ArmType arm) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ArmSelectPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("arm_select"));
	public static final StreamCodec<ByteBuf, ArmSelectPayload> STREAM_CODEC = StreamCodec.of(
			(buffer, payload) -> {
				buffer.writeLong(payload.player().getMostSignificantBits());
				buffer.writeLong(payload.player().getLeastSignificantBits());
				buffer.writeByte(payload.arm().ordinal());
			},
			buffer -> new ArmSelectPayload(new UUID(buffer.readLong(), buffer.readLong()),
					ArmType.byOrdinal(buffer.readByte())));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
