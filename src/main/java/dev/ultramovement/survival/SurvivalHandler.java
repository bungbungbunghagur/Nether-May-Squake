package dev.ultramovement.survival;

import com.nethermaysquake.NetherMaySquake;
import dev.ultramovement.UltraDamageTypes;
import dev.ultramovement.ModSounds;
import dev.ultramovement.UltraMovement;
import dev.ultramovement.compat.StyleMeterCompat;
import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.movement.PlayerSpeed;
import dev.ultramovement.movement.SlidePose;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side rules: hunger, fall damage, natural regeneration, dash i-frames and blood
 * healing.
 */
@EventBusSubscriber(modid = NetherMaySquake.MOD_ID)
public final class SurvivalHandler {
    private static final Map<UUID, Long> DASH_INVULNERABLE_UNTIL = new ConcurrentHashMap<>();

    private SurvivalHandler() {
    }

    public static void grantDashInvulnerability(ServerPlayer player, int ticks) {
        if (ticks <= 0) {
            DASH_INVULNERABLE_UNTIL.remove(player.getUUID());
            return;
        }
        DASH_INVULNERABLE_UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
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
     * A slam that hit the ground hits everything around it. Damage is flat within the
     * radius and grows with how long the slam was falling, so a slam from high up hits
     * harder than one started just above the floor.
     */
    public static void slamImpact(ServerPlayer player, int chargeTicks) {
        MovementConfig config = MovementConfig.get();
        if (!config.slamEnabled || config.slamDamage <= 0.0) {
            return;
        }
        // A mace hit clears the slam state and is the hit; do not add a slam impact on top.
        if (dev.ultramovement.combat.MaceSpeedDamage.wasMaceHitRecently(player, 3)) {
            return;
        }
        double radius = config.slamImpactRadius;
        float damage = (float) Math.min(config.slamDamageMax,
                config.slamDamage + Math.max(0, chargeTicks) * config.slamDamagePerTick);
        if (damage <= 0.0f) {
            return;
        }
        var hits = player.level().getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(radius, config.slamImpactHeight, radius),
                entity -> entity != player && entity.isAlive() && !(entity instanceof Player));
        // Its own damage type, so a slam kill can be recognised as one by other mods.
        DamageSource slam = player.damageSources().source(UltraDamageTypes.SLAM, player);
        // The same type with nobody behind it. Mobs from other mods often refuse anything that
        // looks like a player attack; this second attempt gives them nothing to recognise.
        DamageSource slamBypass = player.damageSources().source(UltraDamageTypes.SLAM);
        boolean killed = false;
        for (LivingEntity target : hits) {
            // Walls block the shockwave: only hit what the slam can actually reach.
            if (!player.hasLineOfSight(target)) {
                continue;
            }
            boolean landed = target.hurt(slam, damage);
            if (!landed && target.isAlive()) {
                landed = target.hurt(slamBypass, damage);
            }
            if (landed && target.isDeadOrDying()) {
                killed = true;
            }
        }

        // "+ SLAMMED" in S-Style Meter, when that mod is installed.
        if (killed) {
            StyleMeterCompat.onSlammed(player);
        }
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        MovementConfig config = MovementConfig.get();
        if (!config.bloodHealEnabled) {
            return;
        }
        float damage = event.getNewDamage();
        if (damage <= 0.0f) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // The heal starts on the mob and reaches out in a circle of bloodHealRadius blocks around
        // it: it is the mob's body that decides the range, not the player's arm.
        if (gapBetween(mob.getBoundingBox(), player.getBoundingBox()) > config.bloodHealRadius) {
            return;
        }
        // Already at full health: there is nothing to heal, so no heal sound either.
        if (player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        float heal = (float) Math.min(config.bloodHealMax, damage * config.bloodHealMultiplier);
        if (heal > 0.0f) {
            player.heal(heal);
            if (config.soundsEnabled) {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.HP_GET.get(), SoundSource.PLAYERS, 0.8f, 1.0f);
            }
        }
    }

    /** Straight-line gap between two hitboxes, in blocks: zero when they touch or overlap. */
    private static double gapBetween(AABB a, AABB b) {
        double dx = Math.max(0.0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
        double dy = Math.max(0.0, Math.max(a.minY - b.maxY, b.minY - a.maxY));
        double dz = Math.max(0.0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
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
