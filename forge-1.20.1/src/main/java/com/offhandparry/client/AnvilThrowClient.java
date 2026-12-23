package com.offhandparry.client;

import com.offhandparry.net.ThrowAnvilPayload;
import com.offhandparry.parry.AnvilParry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import com.nethermaysquake.network.Network;

/**
 * Hold right click with an anvil in either hand to charge a throw; let go to throw it in its
 * falling state. The client counts the charge and the server makes the anvil.
 */
public final class AnvilThrowClient {
	/** Ticks the right click has been held, or -1 when not charging. */
	private static int chargeTicks = -1;

	private AnvilThrowClient() {
	}

	public static void onClientTick(ClientTickEvent event) {
		if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null || client.screen != null || client.getConnection() == null
				|| player.isSpectator() || player.isDeadOrDying() || !holdingAnvil(player)) {
			chargeTicks = -1;
			return;
		}

		boolean down = client.options.keyUse.isDown();

		if (down) {
			if (chargeTicks < 0) {
				chargeTicks = 0;
			}
			if (chargeTicks < AnvilParry.ANVIL_CHARGE_TICKS) {
				chargeTicks++;
			}
		} else if (chargeTicks >= 0) {
			int charge = chargeTicks;
			chargeTicks = -1;

			if (client.getConnection() != null && Network.isRemotePresent(client.getConnection().getConnection())) {
				Network.sendToServer(new ThrowAnvilPayload(charge));
			}
		}
	}

	private static boolean holdingAnvil(LocalPlayer player) {
		return isAnvil(player.getMainHandItem()) || isAnvil(player.getOffhandItem());
	}

	private static boolean isAnvil(ItemStack stack) {
		return stack.getItem() instanceof BlockItem blockItem
				&& blockItem.getBlock().defaultBlockState().is(BlockTags.ANVIL);
	}
}
