package com.nethermaysquake.goop.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;

public record EntityDamagePayload(int entityId, ResourceLocation damageTypeId, float amount) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(entityId);
		buf.writeResourceLocation(damageTypeId);
		buf.writeFloat(amount);
	}

	public static EntityDamagePayload read(FriendlyByteBuf buf) {
		return new EntityDamagePayload(buf.readVarInt(), buf.readResourceLocation(), buf.readFloat());
	}
}
