package com.offhandparry.net;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A punch was thrown, and which arm threw it. */
public record ParryPayload(ArmType arm) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ParryPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("parry"));
	public static final StreamCodec<ByteBuf, ParryPayload> STREAM_CODEC = StreamCodec.of(
			(buffer, payload) -> buffer.writeByte(payload.arm().ordinal()),
			buffer -> new ParryPayload(ArmType.byOrdinal(buffer.readByte())));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
