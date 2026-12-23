package com.offhandparry.net;

import com.offhandparry.arm.ArmType;
import net.minecraft.network.FriendlyByteBuf;

/** A punch was thrown, and which arm threw it. */
public record ParryPayload(ArmType arm) {
	public void write(FriendlyByteBuf buf) {
		buf.writeByte(arm.ordinal());
	}

	public static ParryPayload read(FriendlyByteBuf buf) {
		return new ParryPayload(ArmType.byOrdinal(buf.readByte()));
	}
}
