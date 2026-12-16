package com.offhandparry.net;

import com.offhandparry.OffhandParry;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Right click with an anvil in hand was let go after charging. The server throws the anvil in its
 * falling state, faster the longer the button was held.
 *
 * @param chargeTicks ticks the right click was held, up to the charge cap
 */
public record ThrowAnvilPayload(int chargeTicks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ThrowAnvilPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("throw_anvil"));
	public static final StreamCodec<ByteBuf, ThrowAnvilPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ThrowAnvilPayload::chargeTicks,
			ThrowAnvilPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
