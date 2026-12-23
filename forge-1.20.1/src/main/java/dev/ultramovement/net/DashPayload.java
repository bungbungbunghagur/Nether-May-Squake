package dev.ultramovement.net;


import net.minecraft.network.FriendlyByteBuf;

/**
 * Sent from the client when a dash starts so the server can grant damage immunity.
 * Movement itself is client driven, but damage is resolved on the server.
 */
public record DashPayload(int invulnerableTicks) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(invulnerableTicks);
	}

	public static DashPayload read(FriendlyByteBuf buf) {
		return new DashPayload(buf.readVarInt());
	}
}
