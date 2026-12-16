package com.nethermaysquake.compat;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.offhandparry.parry.ParryManager;
import com.nethermaysquake.compat.mixin.RangedAttributeAccessor;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;

/**
 * Optional compatibility with the belowland mod. Nothing here is linked against belowland at compile
 * time: damage types are recognised by namespace and the stardial calls go through reflection, so
 * the mod behaves exactly the same when belowland is not installed.
 */
public final class BelowlandCompat {
    private static final String BELOWLAND_PACKAGE = "com.lock.belowland.";
    /** Ticks after a belowland parry in which that player's belowland hits are still turned aside. */
    private static final int PARRY_GRACE_TICKS = 15;
    /** Forced maximum health for Belowland's Ethan during phase 2. */
    private static final float ETHAN_PHASE_TWO_HEALTH = 1024.0F;
    /** Belowland's multiplier for extra players, which must not push phase 2 past 1024 HP. */
    private static final ResourceLocation ETHAN_CROWD_HEALTH_ID =
            ResourceLocation.fromNamespaceAndPath("belowland", "ethan_crowd_health");
    /** Player UUID -> game time at which the post-parry grace ends. */
    private static final Map<UUID, Long> PARRY_GRACE = new HashMap<>();
    /** True once the vanilla maximum-health cap has been checked for Ethan's 1024 HP. */
    private static boolean maxHealthLimitRaised;

    private BelowlandCompat() {
    }

    public static boolean isBelowlandLoaded() {
        try {
            ClassLoader loader = BelowlandCompat.class.getClassLoader();
            return loader != null
                    && loader.getResource("com/lock/belowland/Belowland.class") != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isBelowlandEntity(Entity entity) {
        return entity != null && entity.getClass().getName().startsWith(BELOWLAND_PACKAGE);
    }

    /** True for belowland's own damage types and for attacks made by belowland entities. */
    public static boolean isBelowlandAttack(DamageSource source) {
        if (source == null) {
            return false;
        }
        ResourceLocation id = typeId(source);
        if (id != null && "belowland".equals(id.getNamespace())) {
            return true;
        }
        return isBelowlandEntity(source.getDirectEntity()) || isBelowlandEntity(source.getEntity());
    }

    /**
     * A belowland hit the player should be able to parry: any belowland damage type (its instant
     * kills and death-cutscene types, including the ones with no attacker entity), or any hit from
     * a belowland mob.
     */
    public static boolean isParryableAttack(DamageSource source, Player player) {
        if (!isBelowlandAttack(source)) {
            return false;
        }
        ResourceLocation id = typeId(source);
        if (id != null && "belowland".equals(id.getNamespace())) {
            return true;
        }
        Entity direct = source.getDirectEntity();
        Entity causing = source.getEntity();
        return isBelowlandEntity(direct) || isBelowlandEntity(causing);
    }

    public static boolean isStardialType(DamageSource source) {
        ResourceLocation id = typeId(source);
        return id != null && "belowland".equals(id.getNamespace()) && "stardial".equals(id.getPath());
    }

    private static ResourceLocation typeId(DamageSource source) {
        try {
            return source.typeHolder().unwrapKey().map(ResourceKey::location).orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Called from the stardial mixin before its instant-kill hurt runs. */
    public static boolean tryParryStardialKill(Entity stardial, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || stardial == null) {
            return false;
        }
        return ParryManager.parryBelowlandStardial(serverPlayer, stardial);
    }

    /** Makes nearby stardials act as if hit with an eyeflare: attack consumed, stunned, then next attack. */
    public static boolean flashStardials(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        try {
            Class<?> type = Class.forName("com.lock.belowland.entity.stardial.StardialEntity");
            Method flashNear = type.getMethod("flashNear", ServerLevel.class, Player.class);
            Object result = flashNear.invoke(null, level, player);
            return result instanceof Boolean b && b;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Flashes one stardial entity directly, using belowland's own eyeflare state change. */
    public static boolean flashStardialEntity(Entity stardial) {
        if (stardial == null) {
            return false;
        }
        try {
            Method flash = stardial.getClass().getDeclaredMethod("flash");
            flash.setAccessible(true);
            flash.invoke(stardial);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Stops the rest of a multi-tick belowland instant kill (Eyeless across 5 ticks, Enmazed, ...)
     * from landing on the very next tick after the one that was parried.
     */
    public static void grantParryGrace(Player player) {
        if (player == null) {
            return;
        }
        PARRY_GRACE.put(player.getUUID(), player.level().getGameTime() + PARRY_GRACE_TICKS);
    }

    /** True while a belowland attack should still be turned aside by a just-spent belowland parry. */
    public static boolean consumeParryGrace(Player player, DamageSource source) {
        if (player == null || source == null) {
            return false;
        }
        Long until = PARRY_GRACE.get(player.getUUID());
        if (until == null) {
            return false;
        }
        if (player.level().getGameTime() > until) {
            PARRY_GRACE.remove(player.getUUID());
            return false;
        }
        return isParryableAttack(source, player);
    }

    public static void clearGrace() {
        PARRY_GRACE.clear();
    }

    /**
     * The vanilla maximum-health attribute clamps every value to 1024, which is Ethan's phase 2
     * health. Make sure the cap is at least 1024 before its phase 2 health is set.
     */
    public static synchronized void raiseMaxHealthLimit() {
        if (maxHealthLimitRaised) {
            return;
        }
        if (Attributes.MAX_HEALTH.value() instanceof RangedAttribute ranged) {
            RangedAttributeAccessor accessor = (RangedAttributeAccessor) ranged;
            if (accessor.nethermaysquake$getMaxValue() < ETHAN_PHASE_TWO_HEALTH) {
                accessor.nethermaysquake$setMaxValue(ETHAN_PHASE_TWO_HEALTH);
                com.nethermaysquake.NetherMaySquake.LOGGER.info(
                        "Raised the vanilla max health limit to {} for Belowland's Ethan",
                        ETHAN_PHASE_TWO_HEALTH);
            }
        }
        maxHealthLimitRaised = true;
    }

    /**
     * Forces Belowland's Ethan to have 1024 maximum health in phase 2, removing its crowd-size
     * bonus modifier and filling the new pool when the value changes. Called from the optional
     * belowland Ethan mixin at the phase 2 transition and on its server tick.
     */
    public static void forceEthanPhaseTwoHealth(LivingEntity ethan) {
        if (ethan == null || ethan.level().isClientSide) {
            return;
        }
        raiseMaxHealthLimit();
        AttributeInstance maxHealth = ethan.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        boolean changed = maxHealth.removeModifier(ETHAN_CROWD_HEALTH_ID);
        if (Math.abs(maxHealth.getBaseValue() - ETHAN_PHASE_TWO_HEALTH) > 1.0E-3) {
            maxHealth.setBaseValue(ETHAN_PHASE_TWO_HEALTH);
            changed = true;
        }
        if (changed) {
            ethan.setHealth(ETHAN_PHASE_TWO_HEALTH);
        }
    }

    /** Finds a nearby belowland living entity, used as the attacker for a source with no entity. */
    public static LivingEntity nearestBelowlandMob(ServerPlayer player, double range) {
        LivingEntity best = null;
        double closest = range * range;
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(range),
                e -> e != player && e.isAlive() && isBelowlandEntity(e))) {
            double distance = candidate.distanceToSqr(player);
            if (distance < closest) {
                closest = distance;
                best = candidate;
            }
        }
        return best;
    }
}
