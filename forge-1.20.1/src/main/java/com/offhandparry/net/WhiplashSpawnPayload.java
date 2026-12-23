package com.offhandparry.net;


import net.minecraft.network.FriendlyByteBuf;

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
public record WhiplashSpawnPayload(int shooter, int target, double x, double y, double z, int flightMillis, int durationMillis, boolean end, boolean attached, boolean hitSurface) {
	public void write(FriendlyByteBuf buf) {
		buf.writeInt(shooter);
		buf.writeInt(target);
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeInt(flightMillis);
		buf.writeInt(durationMillis);
		buf.writeBoolean(end);
		buf.writeBoolean(attached);
		buf.writeBoolean(hitSurface);
	}

	public static WhiplashSpawnPayload read(FriendlyByteBuf buf) {
		return new WhiplashSpawnPayload(buf.readInt(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
	}
}
