package com.offhandparry.net;

import com.offhandparry.OffhandParry;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The held punch paid off and the knuckleblaster's shockwave just went off, so the arm can jolt back
 * and start reloading.
 */
public record KnuckleBlastPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<KnuckleBlastPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("knuckle_blast"));
	public static final StreamCodec<ByteBuf, KnuckleBlastPayload> STREAM_CODEC =
			StreamCodec.unit(new KnuckleBlastPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
