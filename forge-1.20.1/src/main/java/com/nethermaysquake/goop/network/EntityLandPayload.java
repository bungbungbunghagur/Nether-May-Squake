package com.nethermaysquake.goop.network;


import net.minecraft.network.FriendlyByteBuf;

public record EntityLandPayload(int entityId, float fallDistance) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(entityId);
		buf.writeFloat(fallDistance);
	}

	public static EntityLandPayload read(FriendlyByteBuf buf) {
		return new EntityLandPayload(buf.readVarInt(), buf.readFloat());
	}
}
