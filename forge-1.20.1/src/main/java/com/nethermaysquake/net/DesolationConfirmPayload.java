package com.nethermaysquake.net;


import net.minecraft.network.FriendlyByteBuf;

/** Server asks the client to confirm using Desolation near Ethan's Ingot. */
public record DesolationConfirmPayload() {
	public void write(FriendlyByteBuf buf) {

	}

	public static DesolationConfirmPayload read(FriendlyByteBuf buf) {
		return new DesolationConfirmPayload();
	}
}
