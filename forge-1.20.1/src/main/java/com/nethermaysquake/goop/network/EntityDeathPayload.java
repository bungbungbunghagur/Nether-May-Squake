package com.nethermaysquake.goop.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;

public record EntityDeathPayload(int entityId, ResourceLocation damageTypeId) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(entityId);
		buf.writeResourceLocation(damageTypeId);
	}

	public static EntityDeathPayload read(FriendlyByteBuf buf) {
		return new EntityDeathPayload(buf.readVarInt(), buf.readResourceLocation());
	}
}
