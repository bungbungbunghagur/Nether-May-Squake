package dev.ultramovement.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * Tells the server that the player is sliding. The server resolves block collisions for
 * every movement packet, so it needs the same 0.6 tall hitbox or it pushes the player
 * straight back out of the gap they slid into.
 */
public record SlidePayload(boolean sliding) {
	public void write(FriendlyByteBuf buf) {
		buf.writeBoolean(sliding);
	}

	public static SlidePayload read(FriendlyByteBuf buf) {
		return new SlidePayload(buf.readBoolean());
	}
}
