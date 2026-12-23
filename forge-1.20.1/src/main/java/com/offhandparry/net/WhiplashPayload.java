package com.offhandparry.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * The whiplash key was pressed. The server does the aiming, from where the player really looks.
 *
 * @param cancel true when the key was pressed again while the whiplash is still out, which cuts
 *               the pull and resets the arm on the spot
 */
public record WhiplashPayload(boolean cancel) {
	public void write(FriendlyByteBuf buf) {
		buf.writeBoolean(cancel);
	}

	public static WhiplashPayload read(FriendlyByteBuf buf) {
		return new WhiplashPayload(buf.readBoolean());
	}
}
