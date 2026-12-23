package com.offhandparry.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * Right click with an anvil in hand was let go after charging. The server throws the anvil in its
 * falling state, faster the longer the button was held.
 *
 * @param chargeTicks ticks the right click was held, up to the charge cap
 */
public record ThrowAnvilPayload(int chargeTicks) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(chargeTicks);
	}

	public static ThrowAnvilPayload read(FriendlyByteBuf buf) {
		return new ThrowAnvilPayload(buf.readVarInt());
	}
}
