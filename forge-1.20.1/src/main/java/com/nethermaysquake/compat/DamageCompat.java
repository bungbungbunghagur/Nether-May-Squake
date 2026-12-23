package com.nethermaysquake.compat;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

/** 1.20.1 has no DamageSources.source helpers; builds the same damage sources directly. */
public final class DamageCompat {
    private DamageCompat() {
    }

    public static DamageSource source(Entity context, ResourceKey<DamageType> key, Entity... entities) {
        Holder<DamageType> holder = context.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key);
        if (entities.length == 0) {
            return new DamageSource(holder);
        }
        if (entities.length == 1) {
            return new DamageSource(holder, entities[0]);
        }
        return new DamageSource(holder, entities[0], entities[1]);
    }
}
