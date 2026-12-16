package com.offhandparry.net;

import com.offhandparry.OffhandParry;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The chain of a whiplash: where it ends, and how long it stays out. Sent again with {@code end}
 * set when the pull finishes early, so the chain does not hang in the air.
 *
 * @param shooter        entity id of the player holding the arm
 * @param target         entity id it caught, or -1 when it caught a block
 * @param x              where a block was caught, in world coordinates
 * @param flightMillis   how long the bob takes to reach what it caught, in milliseconds
 * @param durationMillis how long the chain stays out, in milliseconds
 * @param attached       true when the spear hooked a mob, fence or wall; false on a whiff
 * @param hitSurface     true when a whiff struck a block surface, so the hook clinks there
 */
public record WhiplashSpawnPayload(int shooter, int target, double x, double y, double z,
		int flightMillis, int durationMillis, boolean end, boolean attached, boolean hitSurface)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WhiplashSpawnPayload> TYPE =
			new CustomPacketPayload.Type<>(OffhandParry.id("whiplash_spawn"));
	public static final StreamCodec<ByteBuf, WhiplashSpawnPayload> STREAM_CODEC = StreamCodec.of(
			(buffer, payload) -> {
				buffer.writeInt(payload.shooter());
				buffer.writeInt(payload.target());
				buffer.writeDouble(payload.x());
				buffer.writeDouble(payload.y());
				buffer.writeDouble(payload.z());
				buffer.writeInt(payload.flightMillis());
				buffer.writeInt(payload.durationMillis());
				buffer.writeBoolean(payload.end());
				buffer.writeBoolean(payload.attached());
				buffer.writeBoolean(payload.hitSurface());
			},
			buffer -> new WhiplashSpawnPayload(buffer.readInt(), buffer.readInt(),
					buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
					buffer.readInt(), buffer.readInt(), buffer.readBoolean(), buffer.readBoolean(),
					buffer.readBoolean()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
