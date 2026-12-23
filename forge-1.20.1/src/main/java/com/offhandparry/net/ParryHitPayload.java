package com.offhandparry.net;

import com.offhandparry.arm.ArmType;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Sent to the player whose parry actually connected, to trigger the hit flash and freeze frame.
 * {@code deflect} picks the animation: true for parried projectiles, TNT and boosted shots; false
 * for a melee parry, which keeps the custom clip. {@code arm} is the one that punched.
 */
public record ParryHitPayload(boolean deflect, ArmType arm) {
	public void write(FriendlyByteBuf buf) {
		buf.writeBoolean(deflect);
		buf.writeByte(arm.ordinal());
	}

	public static ParryHitPayload read(FriendlyByteBuf buf) {
		return new ParryHitPayload(buf.readBoolean(), ArmType.byOrdinal(buf.readByte()));
	}
}
