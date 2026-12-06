package com.offhandparry.net;

import com.offhandparry.OffhandParry;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The whiplash key was pressed. The server does the aiming, from where the player really looks.
 *
 * @param cancel true when the key was pressed again while the whiplash is still out, which cuts
 *               the pull and resets the arm on the spot
 */
public record WhiplashPayload(boolean cancel) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WhiplashPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("whiplash"));
	public static final StreamCodec<ByteBuf, WhiplashPayload> STREAM_CODEC = StreamCodec.of(
			(buffer, payload) -> buffer.writeBoolean(payload.cancel()),
			buffer -> new WhiplashPayload(buffer.readBoolean()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
