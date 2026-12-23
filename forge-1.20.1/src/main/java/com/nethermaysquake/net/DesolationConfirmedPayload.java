package com.nethermaysquake.net;


import net.minecraft.network.FriendlyByteBuf;

/** Client said Yes to the Desolation popup, so the release should go through. */
public record DesolationConfirmedPayload() {
	public void write(FriendlyByteBuf buf) {

	}

	public static DesolationConfirmedPayload read(FriendlyByteBuf buf) {
		return new DesolationConfirmedPayload();
	}
}
