package com.offhandparry.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * The held punch paid off and the knuckleblaster's shockwave just went off, so the arm can jolt back
 * and start reloading.
 */
public record KnuckleBlastPayload() {
	public void write(FriendlyByteBuf buf) {

	}

	public static KnuckleBlastPayload read(FriendlyByteBuf buf) {
		return new KnuckleBlastPayload();
	}
}
