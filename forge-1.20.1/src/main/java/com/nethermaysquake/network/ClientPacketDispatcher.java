package com.nethermaysquake.network;

import com.nethermaysquake.goop.Goop;
import com.nethermaysquake.goop.network.EntityDamagePayload;
import com.nethermaysquake.goop.network.EntityDeathPayload;
import com.nethermaysquake.goop.network.EntityLandPayload;
import com.nethermaysquake.goop.network.ServerConnectionPayload;
import com.nethermaysquake.net.DesolationConfirmPayload;
import com.nethermaysquake.net.EthanAnimPayload;
import com.nethermaysquake.net.EthanMusicPayload;
import com.offhandparry.net.ArmSelectPayload;
import com.offhandparry.net.KnuckleBlastPayload;
import com.offhandparry.net.ParryHitPayload;
import com.offhandparry.net.WhiplashSpawnPayload;

import dev.ultramovement.net.MaceHitPayload;

/**
 * Routes server-to-client packets to the client code. Kept as one common class so the server never
 * resolves a client-only class while registering the channel.
 */
public final class ClientPacketDispatcher {
	private ClientPacketDispatcher() {
	}

	public static void handle(Object message) {
		if (message instanceof KnuckleBlastPayload) {
			com.offhandparry.client.OffhandParryClient.onKnuckleBlast();
		} else if (message instanceof ParryHitPayload msg) {
			com.offhandparry.client.OffhandParryClient.onParriedHit(msg.deflect(), msg.arm());
		} else if (message instanceof WhiplashSpawnPayload msg) {
			com.offhandparry.client.WhiplashClient.onSpawn(msg);
		} else if (message instanceof ArmSelectPayload msg) {
			com.offhandparry.client.ArmClientState.set(msg.player(), msg.arm());
		} else if (message instanceof DesolationConfirmPayload) {
			com.nethermaysquake.client.DesolationConfirmClient.open();
		} else if (message instanceof EthanAnimPayload msg) {
			com.nethermaysquake.client.EthanAnimClient.play(msg);
		} else if (message instanceof EthanMusicPayload msg) {
			com.nethermaysquake.client.EthanMusicClient.handle(msg);
		} else if (message instanceof MaceHitPayload msg) {
			dev.ultramovement.client.MaceClient.onMaceHit(msg.x(), msg.y(), msg.z());
		} else if (message instanceof ServerConnectionPayload) {
			Goop.CLIENT_ONLY = false;
		} else if (message instanceof EntityDamagePayload msg) {
			com.nethermaysquake.goop.client.GoopClient.onEntityDamage(msg.entityId(),
					msg.damageTypeId(), msg.amount());
		} else if (message instanceof EntityDeathPayload msg) {
			com.nethermaysquake.goop.client.GoopClient.onEntityDeath(msg.entityId(),
					msg.damageTypeId());
		} else if (message instanceof EntityLandPayload msg) {
			com.nethermaysquake.goop.client.GoopClient.onEntityLand(msg.entityId(),
					msg.fallDistance());
		}
	}
}
