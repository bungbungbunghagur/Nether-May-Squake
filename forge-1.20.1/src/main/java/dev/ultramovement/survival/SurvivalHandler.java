package dev.ultramovement.survival;

import com.nethermaysquake.compat.DamageCompat;

import com.nethermaysquake.NetherMaySquake;
import com.offhandparry.parry.ModDamage;
import dev.ultramovement.UltraDamageTypes;
import dev.ultramovement.UltraMovement;
import dev.ultramovement.compat.StyleMeterCompat;
import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.movement.PlayerSpeed;
import dev.ultramovement.movement.SlidePose;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side rules: hunger, fall damage, natural regeneration, dash i-frames and blood
 * healing.
 */
@Mod.EventBusSubscriber(modid = NetherMaySquake.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SurvivalHandler {
    private static final Map<UUID, Long> DASH_INVULNERABLE_UNTIL = new ConcurrentHashMap<>();
    /** Upward velocity at the start of a Power Slam shockwave; it grows with the fall time. */
    private static final double SHOCKWAVE_BASE_LAUNCH = 0.35D;
    /** Extra upward launch speed for every tick spent falling in the slam state. */
    private static final double SHOCKWAVE_LAUNCH_PER_TICK = 0.015D;
    /** Extra reach beyond the slam damage box that gets the launch shockwave. */
    private static final double SHOCKWAVE_EXTRA_RADIUS = 4.0D;
    /** Base direct hit damage from landing on top of an enemy during a slam (2 HP). */
    private static final float DIRECT_HIT_DAMAGE = 2.0F;
    /** Damage multiplier added for every tick spent in the slam state (5% per tick). */
    private static final float SLAM_DAMAGE_PER_TICK = 0.05F;
    /** Upper bound on a client-reported slam damage multiplier. */
    private static final float MAX_SLAM_DAMAGE_MULTIPLIER = 64.0F;

    private SurvivalHandler() {
    }

    public static void grantDashInvulnerability(ServerPlayer player, int ticks) {
        if (ticks <= 0) {
            DASH_INVULNERABLE_UNTIL.remove(player.getUUID());
            return;
        }
        DASH_INVULNERABLE_UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
    }

    /** Stops the landing sound, particles and hurt event too, not only the health loss. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer && MovementConfig.get().disableFallDamage) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        if (config.disableFallDamage && event.getSource().is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
            return;
        }
        Long until = DASH_INVULNERABLE_UNTIL.get(player.getUUID());
        if (until != null) {
            if (player.level().getGameTime() < until) {
                event.setCanceled(true);
            } else {
                DASH_INVULNERABLE_UNTIL.remove(player.getUUID());
            }
        }
    }

    /**
     * Resolves a slam landing. Landing directly on top of an enemy deals base damage scaled by the
     * slam's damage multiplier (5% per tick in the slam state, with the same cap, wall-jump storage
     * and chain carry as the slam jump height). A fatal slam hit heals 120 HP, a non-fatal hit 10 HP.
     * A Power Slam (power true), charged by holding the key through the 0.1s touch-down window, adds
     * a harmless shockwave: all light and medium enemies in the radius are launched straight upward,
     * with the height scaling by how long the slam fell.
     */
    public static void slamImpact(ServerPlayer player, int chargeTicks, boolean power, float damageMultiplier) {
        MovementConfig config = MovementConfig.get();
        if (!config.slamEnabled) {
            return;
        }
        // A mace hit clears the slam state and is the hit; do not add a slam impact on top.
        if (dev.ultramovement.combat.MaceSpeedDamage.wasMaceHitRecently(player, 3)) {
            return;
        }
        int charge = Math.max(0, chargeTicks);
        if (damageMultiplier <= 0.0F) {
            // Fallback for a client that did not send the multiplier: same time scaling, no carry.
            damageMultiplier = (float) Math.min(config.slamJumpMaxMultiplier,
                    config.slamJumpBaseMultiplier * (1.0D + charge * SLAM_DAMAGE_PER_TICK));
        }
        float multiplier = Math.max(1.0F, Math.min(MAX_SLAM_DAMAGE_MULTIPLIER, damageMultiplier));
        float damage = DIRECT_HIT_DAMAGE * multiplier;
        // Its own damage type, so a slam kill can be recognised as one by other mods, and horror
        // mobs that resist vanilla player damage cannot shrug it off.
        DamageSource slam = DamageCompat.source(player, UltraDamageTypes.SLAM, player);
        boolean killed = false;

        // Direct hit: anything directly under the player's feet takes the slam's scaled damage.
        AABB feetBox = player.getBoundingBox().inflate(0.35D, 0.5D, 0.35D);
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, feetBox,
                entity -> entity != player && entity.isAlive() && !(entity instanceof Player))) {
            if (target.getBoundingBox().maxY > player.getY() + 0.75D) {
                continue;
            }
            boolean landed = ModDamage.dealUltraDamage(target, slam, damage);
            if (landed) {
                if (target.isDeadOrDying()) {
                    killed = true;
                    BloodHeal.healTarget(player, target, BloodHeal.FATAL);
                } else {
                    BloodHeal.healTarget(player, target, BloodHeal.SLAM_HIT);
                }
                target.setDeltaMovement(target.getDeltaMovement().x, -0.1D,
                        target.getDeltaMovement().z);
                target.hasImpulse = true;
                target.hurtMarked = true;
            }
        }

        if (power) {
            double radius = config.slamImpactRadius;
            double shockRadius = radius + SHOCKWAVE_EXTRA_RADIUS;
            AABB shockBox = player.getBoundingBox().inflate(shockRadius,
                    config.slamImpactHeight + 2.5D, shockRadius);
            // Launch speed scales with the time spent falling in the slam state.
            double launch = SHOCKWAVE_BASE_LAUNCH + charge * SHOCKWAVE_LAUNCH_PER_TICK;

            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, shockBox,
                    entity -> entity != player && entity.isAlive() && !(entity instanceof Player))) {
                // Walls block the shockwave: only hit what the slam can actually reach.
                if (!player.hasLineOfSight(target)) {
                    continue;
                }
                boolean lightOrMedium = target.getBbHeight() <= 2.0F;
                if (lightOrMedium) {
                    Vec3 away = new Vec3(target.getX() - player.getX(), 0.0D,
                            target.getZ() - player.getZ());
                    double sidePush = 0.0D;
                    if (away.lengthSqr() > 1.0E-4D) {
                        away = away.normalize();
                        sidePush = 0.12D;
                    }
                    target.setDeltaMovement(away.x * sidePush, launch, away.z * sidePush);
                    target.hasImpulse = true;
                    target.hurtMarked = true;
                    target.fallDistance = 0.0F;
                    if (player.level() instanceof ServerLevel level) {
                        level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.1D,
                                target.getZ(), 5, 0.2D, 0.05D, 0.2D, 0.02D);
                    }
                }
            }
        }

        // "+ SLAMMED" in S-Style Meter, when that mod is installed.
        if (killed) {
            StyleMeterCompat.onSlammed(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent event) {
		if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
			return;
		}
        MinecraftServer server = event.getServer();
        MovementConfig config = MovementConfig.get();

        keepNaturalRegenDisabled(server, config.disableNaturalRegen);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerSpeed.apply(player);
            if (config.removeHunger) {
                keepFoodFull(player.getFoodData());
            }
            if (config.removeDrowning) {
                keepBreathing(player);
            }
        }
    }

    /**
     * Natural regeneration is gated by {@code RULE_NATURAL_REGENERATION} in two places:
     * the food tick and the peaceful difficulty heal in {@code Player#tick}. Turning the
     * rule off is the only way to cover both, so the food mixin is only a safety net.
     */
    private static void keepNaturalRegenDisabled(MinecraftServer server, boolean disabled) {
        boolean wanted = !disabled;
        for (ServerLevel level : server.getAllLevels()) {
            GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION);
            if (rule.get() != wanted) {
                rule.set(wanted, server);
            }
        }
    }

    /**
     * Water no longer drowns. Air supply is the only thing that decides drowning, so keeping it full
     * is enough on its own: the underwater HUD, the bubbles and the bubble columns stay as they are.
     */
    public static void keepBreathing(ServerPlayer player) {
        if (player.getAirSupply() < player.getMaxAirSupply()) {
            player.setAirSupply(player.getMaxAirSupply());
        }
    }

    private static void keepFoodFull(FoodData food) {
        if (food.getFoodLevel() != 20) {
            food.setFoodLevel(20);
        }
        if (food.getSaturationLevel() < 5.0f) {
            food.setSaturation(5.0f);
        }
        if (food.getExhaustionLevel() > 0.0f) {
            food.setExhaustion(0.0f);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DASH_INVULNERABLE_UNTIL.remove(player.getUUID());
            SlidePose.setSliding(player, false);
        }
    }
}
