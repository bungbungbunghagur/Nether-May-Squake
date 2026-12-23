package dev.ultramovement.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * Sent when a slam hits the ground, with the run-up it banked. Movement is client driven,
 * but damage is resolved on the server, so the impact has to be reported.
 */
public record SlamImpactPayload(int chargeTicks, boolean power, float damageMultiplier) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(chargeTicks);
		buf.writeBoolean(power);
		buf.writeFloat(damageMultiplier);
	}

	public static SlamImpactPayload read(FriendlyByteBuf buf) {
		return new SlamImpactPayload(buf.readVarInt(), buf.readBoolean(), buf.readFloat());
	}
}
