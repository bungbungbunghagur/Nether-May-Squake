package com.nethermaysquake.net;


import net.minecraft.network.FriendlyByteBuf;

/** Tells clients to start or stop a boss intro or fight music track. */
public record EthanMusicPayload(boolean play, boolean intro, boolean pheely) {
	public void write(FriendlyByteBuf buf) {
		buf.writeBoolean(play);
		buf.writeBoolean(intro);
		buf.writeBoolean(pheely);
	}

	public static EthanMusicPayload read(FriendlyByteBuf buf) {
		return new EthanMusicPayload(buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
	}
}
