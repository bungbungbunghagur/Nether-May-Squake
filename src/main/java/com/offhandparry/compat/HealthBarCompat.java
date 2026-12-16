package com.offhandparry.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;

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
        if (entity instanceof WitherBoss || entity instanceof EnderDragon) {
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
        return CACHE.computeIfAbsent(entity.getClass(), HealthBarCompat::detectBossBar);
    }

    private static boolean detectBossBar(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class;
                current = current.getSuperclass()) {
            try {
                for (Field field : current.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers())) {
                        continue;
                    }
                    if (BossEvent.class.isAssignableFrom(field.getType())) {
                        return true;
                    }
                    String name = field.getName().toLowerCase(Locale.ROOT);
                    if (name.contains("healthbar") || name.contains("health_bar")
                            || name.contains("bossbar") || name.contains("boss_bar")) {
                        return true;
                    }
                }
                for (Method method : current.getDeclaredMethods()) {
                    if (method.getParameterCount() != 0) {
                        continue;
                    }
                    if (BossEvent.class.isAssignableFrom(method.getReturnType())) {
                        return true;
                    }
                    String name = method.getName().toLowerCase(Locale.ROOT);
                    if (name.equals("hashealthbar") || name.equals("hasbossbar")
                            || name.equals("showhealthbar") || name.equals("getbossbar")) {
                        return true;
                    }
                }
            } catch (Throwable ignored) {
                // Reflective checks are best-effort only.
            }
        }
        return false;
    }
}
