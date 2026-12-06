package com.offhandparry.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.offhandparry.arm.ArmType;

import net.minecraft.client.Minecraft;

/** Which arm each player has out, as far as this client knows. */
public final class ArmClientState {
	private static final Map<UUID, ArmType> ARMS = new HashMap<>();
	private static ArmType local = ArmType.FEEDBACKER;

	private ArmClientState() {
	}

	public static ArmType of(UUID player) {
		return ARMS.getOrDefault(player, ArmType.FEEDBACKER);
	}

	/** The arm this player has out right now, for the first-person viewmodel. */
	public static ArmType local() {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null) {
			return local;
		}

		return of(client.player.getUUID());
	}

	public static void set(UUID player, ArmType arm) {
		ARMS.put(player, arm);

		Minecraft client = Minecraft.getInstance();

		if (client.player != null && client.player.getUUID().equals(player)) {
			local = arm;
		}
	}

	/** Optimistic local swap, so the viewmodel changes on the key press, not a round trip later. */
	public static void setLocal(ArmType arm) {
		local = arm;

		Minecraft client = Minecraft.getInstance();

		if (client.player != null) {
			ARMS.put(client.player.getUUID(), arm);
		}
	}

	public static void clear() {
		ARMS.clear();
		local = ArmType.FEEDBACKER;
	}
}
