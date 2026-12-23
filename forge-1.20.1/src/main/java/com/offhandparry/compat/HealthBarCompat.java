package com.offhandparry.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.warden.Warden;

/**
 * Finds mobs that show a health bar so the style meter can award +DISRESPECT for punching them.
 * Besides tall mobs, this recognises boss bars (a BossEvent field or getter), mobs with more than
 * the vanilla health pool, and the custom mobs from Belowland and The Broken Script.
 */
public final class HealthBarCompat {
    private static final Map<Class<?>, Boolean> CACHE = new ConcurrentHashMap<>();

    private HealthBarCompat() {
    }

    public static boolean hasHealthBar(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (hasBossBar(entity)) {
            return true;
        }
        if (entity.getMaxHealth() > 20.0F) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id != null && ("belowland".equals(id.getNamespace())
                || "thebrokenscript".equals(id.getNamespace()))) {
            return true;
        }
        return false;
    }

    /**
     * True for a vanilla or modded boss. Vanilla bosses are listed by class. A modded entity
     * counts only when it is a boss in code: a class or interface in its hierarchy is named as a
     * boss type, or it stores, returns or accepts a BossEvent (the vanilla boss-bar class).
     * Max health, custom names and guessed field or method names are not used.
     */
    public static boolean hasBossBar(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (entity instanceof WitherBoss || entity instanceof EnderDragon
                || entity instanceof Warden || entity instanceof ElderGuardian) {
            return true;
        }
        return CACHE.computeIfAbsent(entity.getClass(), HealthBarCompat::detectBossBar);
    }

    private static boolean detectBossBar(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class;
                current = current.getSuperclass()) {
            if (isBossTypeName(current.getSimpleName())) {
                return true;
            }
            for (Class<?> iface : current.getInterfaces()) {
                if (isBossTypeName(iface.getSimpleName())) {
                    return true;
                }
            }
            try {
                for (Field field : current.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                            && BossEvent.class.isAssignableFrom(field.getType())) {
                        return true;
                    }
                }
                for (Method method : current.getDeclaredMethods()) {
                    if (BossEvent.class.isAssignableFrom(method.getReturnType())) {
                        return true;
                    }
                    for (Class<?> parameter : method.getParameterTypes()) {
                        if (BossEvent.class.isAssignableFrom(parameter)) {
                            return true;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Reflective checks are best-effort only.
            }
        }
        return false;
    }

    /** Boss class names in code: Boss, WitherBoss, FooBossEntity, FooBossMob and the like. */
    private static boolean isBossTypeName(String name) {
        return name.equals("Boss") || name.endsWith("Boss")
                || name.endsWith("BossEntity") || name.endsWith("BossMob")
                || name.endsWith("BossMonster") || name.endsWith("BossEnemy");
    }
}
