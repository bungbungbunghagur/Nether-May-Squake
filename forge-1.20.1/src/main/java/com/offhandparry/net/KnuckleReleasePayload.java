package com.offhandparry.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * The punch button came up before the blast. The server cancels the knuckleblaster's shockwave, so a
 * tap is only a punch and only a held punch leaves a blast behind.
 */
public record KnuckleReleasePayload() {
	public void write(FriendlyByteBuf buf) {

	}

	public static KnuckleReleasePayload read(FriendlyByteBuf buf) {
		return new KnuckleReleasePayload();
	}
}
