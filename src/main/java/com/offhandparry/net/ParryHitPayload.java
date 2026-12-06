package com.offhandparry.net;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent to the player whose parry actually connected, to trigger the hit flash and freeze frame.
 * {@code deflect} picks the animation: true for parried projectiles, TNT and boosted shots; false
 * for a melee parry, which keeps the custom clip. {@code arm} is the one that punched.
 */
public record ParryHitPayload(boolean deflect, ArmType arm) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ParryHitPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("parry_hit"));
	public static final StreamCodec<ByteBuf, ParryHitPayload> STREAM_CODEC = StreamCodec.of(
			(buffer, payload) -> {
				buffer.writeBoolean(payload.deflect());
				buffer.writeByte(payload.arm().ordinal());
			},
			buffer -> new ParryHitPayload(buffer.readBoolean(), ArmType.byOrdinal(buffer.readByte())));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
