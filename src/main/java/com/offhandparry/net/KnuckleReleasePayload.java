package com.offhandparry.net;

import com.offhandparry.OffhandParry;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The punch button came up before the blast. The server cancels the knuckleblaster's shockwave, so a
 * tap is only a punch and only a held punch leaves a blast behind.
 */
public record KnuckleReleasePayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<KnuckleReleasePayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("knuckle_release"));
	public static final StreamCodec<ByteBuf, KnuckleReleasePayload> STREAM_CODEC =
			StreamCodec.unit(new KnuckleReleasePayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
