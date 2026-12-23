package com.offhandparry.net;

import com.offhandparry.arm.ArmType;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/** Which arm a player has equipped, sent to everyone who can see them (and to themselves). */
public record ArmSelectPayload(java.util.UUID player, ArmType arm) {
	public void write(FriendlyByteBuf buf) {
		buf.writeLong(player.getMostSignificantBits());
		buf.writeLong(player.getLeastSignificantBits());
		buf.writeByte(arm.ordinal());
	}

	public static ArmSelectPayload read(FriendlyByteBuf buf) {
		return new ArmSelectPayload(new UUID(buf.readLong(), buf.readLong()), ArmType.byOrdinal(buf.readByte()));
	}
}
