package com.nethermaysquake.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.registries.ForgeRegistries;

/** 1.21 sounds that do not exist in 1.20.1, with the closest vanilla fallback. */
public final class SoundCompat {
    public static final SoundEvent MACE_SMASH_GROUND =
            sound("minecraft:item.mace.smash_ground", SoundEvents.ANVIL_LAND);
    public static final SoundEvent MACE_SMASH_GROUND_HEAVY =
            sound("minecraft:item.mace.smash_ground_heavy", SoundEvents.GENERIC_EXPLODE);
    public static final SoundEvent WIND_CHARGE_BURST =
            sound("minecraft:entity.breeze.wind_burst", SoundEvents.FIREWORK_ROCKET_BLAST);

    private SoundCompat() {
    }

    private static SoundEvent sound(String id, SoundEvent fallback) {
        SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
        return sound != null ? sound : fallback;
    }
}
