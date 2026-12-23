package com.offhandparry.net;

import com.offhandparry.arm.ArmType;
import net.minecraft.network.FriendlyByteBuf;

/** Pressing the swap key: the player wants the other arm out. */
public record ArmSwapPayload(ArmType arm) {
	public void write(FriendlyByteBuf buf) {
		buf.writeByte(arm.ordinal());
	}

	public static ArmSwapPayload read(FriendlyByteBuf buf) {
		return new ArmSwapPayload(ArmType.byOrdinal(buf.readByte()));
	}
}
