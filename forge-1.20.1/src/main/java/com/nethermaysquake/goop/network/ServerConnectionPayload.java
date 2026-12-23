package com.nethermaysquake.goop.network;


import net.minecraft.network.FriendlyByteBuf;

public record ServerConnectionPayload() {
	public void write(FriendlyByteBuf buf) {

	}

	public static ServerConnectionPayload read(FriendlyByteBuf buf) {
		return new ServerConnectionPayload();
	}
}
