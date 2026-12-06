package com.offhandparry.net;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Pressing the swap key: the player wants the other arm out. */
public record ArmSwapPayload(ArmType arm) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ArmSwapPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("arm_swap"));
	public static final StreamCodec<ByteBuf, ArmSwapPayload> STREAM_CODEC = StreamCodec.of(
			(buffer, payload) -> buffer.writeByte(payload.arm().ordinal()),
			buffer -> new ArmSwapPayload(ArmType.byOrdinal(buffer.readByte())));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
