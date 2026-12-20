package com.nethermaysquake.client;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Client-side hooks for Ethan Prime's fight music handling. */
public final class EthanPrimeClient {
    private EthanPrimeClient() {
    }

    /**
     * True while an Ethan Prime is alive nearby: Belowland's own boss theme is hidden for him so
     * our intro and fight songs replace it instead of playing over the top of it.
     */
    public static boolean suppressBelowlandTheme() {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return false;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.isAlive()
                    && BelowlandCompat.isPhaseTwoEthan(living)) {
                return true;
            }
        }
        return false;
    }
}
