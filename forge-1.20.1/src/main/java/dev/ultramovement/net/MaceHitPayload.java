package dev.ultramovement.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * A mace swing landed on a mob. The client freezes the game for a moment, letting the player turn
 * the camera, and only after that freeze fires the wind burst along the direction now looked at.
 */
public record MaceHitPayload(double x, double y, double z) {
	public void write(FriendlyByteBuf buf) {
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
	}

	public static MaceHitPayload read(FriendlyByteBuf buf) {
		return new MaceHitPayload(buf.readDouble(), buf.readDouble(), buf.readDouble());
	}
}
