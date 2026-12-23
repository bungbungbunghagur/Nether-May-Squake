package com.nethermaysquake.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 1.20.1 has no vanilla mace. Backport mods such as Vanilla Backport, Tricky Trials Backport
 * and "1.21 update | Tricky Trials" add it under their own namespaces. Any item whose registry
 * path is "mace" counts, so the ULTRAKILL jackhammer works with whichever backport is installed,
 * and the mod still runs normally when none is.
 */
public final class MaceCompat {
	private static Item cachedMace;
	private static boolean lookedUp;

	private MaceCompat() {
	}

	/** True when the stack is a mace from the vanilla game or a 1.20.1 backport mod. */
	public static boolean isMace(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
		return id != null && isMacePath(id.getPath());
	}

	public static boolean isMaceItem(Item item) {
		if (item == null) {
			return false;
		}
		ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
		return id != null && isMacePath(id.getPath());
	}

	private static boolean isMacePath(String path) {
		return "mace".equals(path) || "handheld_mace".equals(path);
	}

	/** The registered mace item, or null when no mace backport is installed. */
	public static Item maceItem() {
		if (!lookedUp) {
			lookedUp = true;
			for (Item item : ForgeRegistries.ITEMS) {
				if (isMaceItem(item)) {
					cachedMace = item;
					break;
				}
			}
		}
		return cachedMace;
	}
}
