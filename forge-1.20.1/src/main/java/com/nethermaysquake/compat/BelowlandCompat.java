package com.nethermaysquake.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.offhandparry.parry.ParryManager;
import com.nethermaysquake.compat.mixin.RangedAttributeAccessor;
import com.nethermaysquake.config.NetherMaySquakeConfig;
import com.nethermaysquake.net.DesolationConfirmPayload;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import com.nethermaysquake.network.Network;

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
    /** Health of Pheely Prime in both phases; the vanilla cap must be raised above it. */
    private static final float PHEELY_PRIME_HEALTH = 2050.0F;
    /** Health of Belowland's Ethan and Pheely when the Prime boss toggle is off. */
    private static final float VANILLA_BOSS_HEALTH = 550.0F;
    /** Outgoing damage multiplier for Belowland's Ethan and Pheely when the toggle is off. */
    private static final double VANILLA_BOSS_DAMAGE_MULTIPLIER = 1.5D;
    /** Belowland's multiplier for extra players, which must not push phase 2 past 1024 HP. */
    private static final ResourceLocation ETHAN_CROWD_HEALTH_ID =
            new ResourceLocation("belowland", "ethan_crowd_health");
    /** Belowland's health bonus from grit, removed so base Ethan stays at exactly 550 HP. */
    private static final ResourceLocation ETHAN_GRIT_HEALTH_ID =
            new ResourceLocation("belowland", "ethan_grit_health");
    /** Player UUID -> game time at which the post-parry grace ends. */
    private static final Map<UUID, Long> PARRY_GRACE = new HashMap<>();
    /** True once the vanilla maximum-health cap has been checked for Ethan's 1024 HP. */
    private static boolean maxHealthLimitRaised;
    /** Set while the confirmed Desolation release is sent back into Belowland's own handler. */
    private static final ThreadLocal<Boolean> DESOLATION_BYPASS = ThreadLocal.withInitial(() -> false);
    /** Cached reflective client tick of Belowland's parry effect, used during our hit-stop. */
    private static Method belowlandParryClientTick;
    private static boolean belowlandParryClientTickChecked;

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

    /** True only when Belowland is installed and the Prime boss toggle is on. */
    public static boolean primeBossesEnabled() {
        return isBelowlandLoaded() && NetherMaySquakeConfig.primeBosses();
    }

    public static boolean isBelowlandEntity(Entity entity) {
        return entity != null && entity.getClass().getName().startsWith(BELOWLAND_PACKAGE);
    }

    /**
     * Belowland's Corrupted Minds that die to one parry: the ground, winger and pouncer kinds.
     * The armoured kind has 50 HP and is left out.
     */
    public static boolean isOneHitParryCorruptedMind(Entity entity) {
        if (!isBelowlandEntity(entity)) {
            return false;
        }
        String name = entity.getClass().getName();
        return name.startsWith("com.lock.belowland.entity.CorruptedMind")
                && !"com.lock.belowland.entity.CorruptedMindArmouredEntity".equals(name);
    }

    /** True for Belowland's Ethan in any phase. */
    public static boolean isBelowlandEthan(Entity entity) {
        return entity != null && "com.lock.belowland.entity.EthanEntity".equals(entity.getClass().getName());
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
        if (Attributes.MAX_HEALTH instanceof RangedAttribute ranged) {
            RangedAttributeAccessor accessor = (RangedAttributeAccessor) ranged;
            if (accessor.nethermaysquake$getMaxValue() < PHEELY_PRIME_HEALTH) {
                accessor.nethermaysquake$setMaxValue(PHEELY_PRIME_HEALTH);
                com.nethermaysquake.NetherMaySquake.LOGGER.info(
                        "Raised the vanilla max health limit to {} for the Prime bosses",
                        PHEELY_PRIME_HEALTH);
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
        if (!primeBossesEnabled()) {
            applyVanillaBossStats(ethan);
            return;
        }
        raiseMaxHealthLimit();
        AttributeInstance maxHealth = ethan.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        boolean changed = maxHealth.getModifier(AttrCompat.uuid(ETHAN_CROWD_HEALTH_ID)) != null;
        AttrCompat.removeModifier(maxHealth, ETHAN_CROWD_HEALTH_ID);
        if (Math.abs(maxHealth.getBaseValue() - ETHAN_PHASE_TWO_HEALTH) > 1.0E-3) {
            maxHealth.setBaseValue(ETHAN_PHASE_TWO_HEALTH);
            changed = true;
        }
        if (changed) {
            ethan.setHealth(ETHAN_PHASE_TWO_HEALTH);
        }
    }

    // ------------------------------------------------------------------
    // Phase 2 Ethan -> Ethan Prime / Minos Prime
    // ------------------------------------------------------------------

    /** Called from the Belowland Ethan mixin after phase 2 has been set. */
    public static void onEthanPhaseTwoEntered(LivingEntity ethan) {
        if (ethan == null || ethan.level().isClientSide) {
            return;
        }
        if (!primeBossesEnabled()) {
            applyVanillaBossStats(ethan);
            return;
        }
        if (isPhaseTwoEthan(ethan)) {
            EthanPrime.onPhaseTwoStarted(ethan);
        }
    }

    /** Called from the Belowland Ethan mixin on every tick. */
    public static void onEthanTick(LivingEntity ethan) {
        if (ethan == null || ethan.level().isClientSide) {
            return;
        }
        if (!primeBossesEnabled()) {
            applyVanillaBossStats(ethan);
            return;
        }
        if (isPhaseTwoEthan(ethan)) {
            forceEthanPhaseTwoHealth(ethan);
            EthanPrime.ensurePrime(ethan);
        }
    }

    /** Called from the Belowland Pheely mixin on every tick. */
    public static void onPheelyTick(LivingEntity pheely) {
        applyVanillaBossStats(pheely);
    }

    /**
     * With the Prime toggle off, Belowland's own Ethan and Pheely stay at 550 maximum health:
     * base health is pinned and Belowland's extra health modifiers are removed. A leftover Prime
     * name and no-gravity flag from a mid-fight toggle are cleared too.
     */
    private static void applyVanillaBossStats(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide || primeBossesEnabled()) {
            return;
        }
        boolean ethan = isBelowlandEthan(entity);
        boolean pheely = SisyphusPrime.isPheely(entity);
        if (!ethan && !pheely) {
            return;
        }
        Component name = entity.getCustomName();
        if (name != null && ("Ethan Prime".equals(name.getString())
                || "Pheely Prime".equals(name.getString()))) {
            entity.setCustomName(null);
            entity.setCustomNameVisible(false);
            entity.setNoGravity(false);
        }
        AttributeInstance maxHealth = entity.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        if (ethan) {
            AttrCompat.removeModifier(maxHealth, ETHAN_GRIT_HEALTH_ID);
            AttrCompat.removeModifier(maxHealth, ETHAN_CROWD_HEALTH_ID);
        }
        if (Math.abs(maxHealth.getBaseValue() - VANILLA_BOSS_HEALTH) > 1.0E-3) {
            maxHealth.setBaseValue(VANILLA_BOSS_HEALTH);
            entity.setHealth(VANILLA_BOSS_HEALTH);
        } else if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    /**
     * With the Prime toggle off, Belowland's own Ethan and Pheely hit 1.5x as hard. Every hit
     * they deal is scaled, so weapon hits, mace slams, chains, kicks and thrown pearls all grow
     * together. Prime fights keep their own tuned damage.
     */
    public static void scaleVanillaBossDamage(LivingHurtEvent event) {
        if (event == null || primeBossesEnabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim == null || victim.level().isClientSide) {
            return;
        }
        LivingEntity attacker = null;
        Entity source = event.getSource().getEntity();
        Entity direct = event.getSource().getDirectEntity();
        if (source instanceof LivingEntity living && living != victim) {
            attacker = living;
        } else if (direct instanceof LivingEntity living && living != victim) {
            attacker = living;
        }
        if (attacker == null || (!isBelowlandEthan(attacker)
                && !SisyphusPrime.isPheely(attacker))) {
            return;
        }
        float amount = event.getAmount();
        // Instant-kill hits are already lethal, and scaling them could overflow.
        if (amount <= 0.0F || !Float.isFinite(amount) || amount >= 100000.0F) {
            return;
        }
        event.setAmount((float) (amount * VANILLA_BOSS_DAMAGE_MULTIPLIER));
    }

    /** True only for Belowland's Ethan while its phase data says phase 2. */
    public static boolean isPhaseTwoEthan(Object entity) {
        if (!(entity instanceof LivingEntity ethan)) {
            return false;
        }
        if (!"com.lock.belowland.entity.EthanEntity".equals(ethan.getClass().getName())) {
            return false;
        }
        try {
            Method getPhase = ethan.getClass().getMethod("getPhase");
            Object phase = getPhase.invoke(ethan);
            return phase instanceof Integer value && value == 2;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Called from the brain mixin at the head of {@code PlayerLikeBrain.tick()}. When the brain
     * belongs to a phase 2 Ethan, this runs the Minos controller and tells the mixin to cancel
     * Belowland's own AI for this tick.
     */
    public static boolean tickEthanPrimeBrain(Object brain) {
        if (!primeBossesEnabled()) {
            return false;
        }
        if (tickPheelyPrimeBrain(brain)) {
            return true;
        }
        if (brain == null) {
            return false;
        }
        try {
            Field ownerField = findField(brain.getClass(), "e");
            if (ownerField == null) {
                return false;
            }
            Object owner = ownerField.get(brain);
            if (!(owner instanceof LivingEntity ethan) || !isPhaseTwoEthan(ethan)) {
                return false;
            }
            EthanPrime.tick(ethan);
            return true;
        } catch (Throwable ignored) {
            // Keep Belowland's brain switched off even if the controller hit a problem.
            return true;
        }
    }

    /** Called from the Desolation mixin: True when this release summoned Ethan Prime. */
    public static boolean trySummonEthanPrime(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)
                || !primeBossesEnabled()) {
            return false;
        }
        AABB area = player.getBoundingBox().inflate(5.0D);
        ItemEntity ingot = null;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area,
                e -> e.isAlive() && !e.getItem().isEmpty() && e.distanceToSqr(player) <= 25.0D)) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item.getItem().getItem());
            if ("belowland".equals(key.getNamespace()) && "ethans_ingot".equals(key.getPath())) {
                ingot = item;
                break;
            }
        }
        if (ingot == null) {
            return false;
        }
        if (EthanPrime.isFightLocked(level)) {
            player.sendSystemMessage(Component.literal(
                    "Ethan Prime has already been defeated. Use /BelowPrimes reset Ethan to fight him again."));
            return true;
        }
        Vec3 at = ingot.position();
        ingot.getItem().shrink(1);
        if (ingot.getItem().isEmpty()) {
            ingot.discard();
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS,
                1.5F, 0.6F);
        Item desolation = BuiltInRegistries.ITEM.get(
                new ResourceLocation("belowland", "desolation"));
        if (desolation != null && desolation != net.minecraft.world.item.Items.AIR) {
            player.getCooldowns().addCooldown(desolation, 1200);
        }
        EthanPrime.beginSummon(level, at, player);
        return true;
    }

    public static void onEthanPrimeParried(LivingEntity attacker) {
        if (primeBossesEnabled() && isPhaseTwoEthan(attacker)) {
            EthanPrime.onParried(attacker);
        }
    }

    /** True when an attack from this entity is Ethan Prime's unparryable Violent phase 2 melee. */
    public static boolean isEthanPrimeMeleeLocked(Entity entity) {
        return primeBossesEnabled() && isPhaseTwoEthan(entity) && EthanPrime.blocksMeleeParry(entity);
    }

    /** True when this Pheely Prime hit is one that cannot be parried (uppercut, chop). */
    public static boolean isPheelyPrimeMeleeLocked(Entity entity) {
        return primeBossesEnabled() && SisyphusPrime.isMeleeLocked(entity);
    }

    /** Called when a Pheely Prime attack is parried. */
    public static void onPheelyPrimeParried(LivingEntity attacker) {
        if (primeBossesEnabled()) {
            SisyphusPrime.onParried(attacker);
        }
    }

    /** Runs Pheely Prime's controller instead of Belowland's brain for a summoned Pheely. */
    public static boolean tickPheelyPrimeBrain(Object brain) {
        if (brain == null || !primeBossesEnabled()) {
            return false;
        }
        try {
            Field ownerField = findField(brain.getClass(), "e");
            if (ownerField == null) {
                return false;
            }
            Object owner = ownerField.get(brain);
            if (!(owner instanceof LivingEntity pheely) || !SisyphusPrime.isBoss(pheely)) {
                return false;
            }
            SisyphusPrime.tick(pheely);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean tryParryEthanSerpent(ServerPlayer player, Vec3 look) {
        return primeBossesEnabled() && EthanPrime.tryParrySerpent(player, look);
    }

    public static boolean isEthanSerpentTnt(Entity entity) {
        return primeBossesEnabled() && EthanPrime.isSerpent(entity);
    }



    private static Field findField(Class<?> type, String name) {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Desolation confirmation near Ethan's Ingot
    // ------------------------------------------------------------------

    public static boolean shouldConfirmDesolation(ServerPlayer player, int chargeTicks) {
        if (player == null || chargeTicks < 47 || !primeBossesEnabled() || isDesolationBypassed()) {
            return false;
        }
        // Belowland's own liminal dimensions skip angering Ethan anyway.
        if ("belowland".equals(player.level().dimension().location().getNamespace())) {
            return false;
        }
        return hasEthanIngotNear(player, 5.0D);
    }

    public static boolean hasEthanIngotNear(ServerPlayer player, double range) {
        AABB box = player.getBoundingBox().inflate(range);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, box,
                e -> e.isAlive() && !e.getItem().isEmpty())) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item.getItem().getItem());
            if ("belowland".equals(key.getNamespace()) && "ethans_ingot".equals(key.getPath())
                    && item.distanceToSqr(player) <= range * range) {
                return true;
            }
        }
        return false;
    }

    public static void sendDesolationConfirm(ServerPlayer player) {
        Network.sendToPlayer(player, new DesolationConfirmPayload());
    }

    public static boolean isDesolationBypassed() {
        return Boolean.TRUE.equals(DESOLATION_BYPASS.get());
    }

    /** Client said Yes: run Belowland's original release handler with the popup bypassed. */
    public static void runDesolationConfirmed(ServerPlayer player) {
        if (player == null || !isBelowlandLoaded()) {
            return;
        }
        // The ingot may have been picked up while the popup was open; do not fall through to
        // opening a Desolation portal instead.
        if (!hasEthanIngotNear(player, 5.0D)) {
            return;
        }
        boolean previous = Boolean.TRUE.equals(DESOLATION_BYPASS.get());
        DESOLATION_BYPASS.set(true);
        try {
            Class<?> type = Class.forName("com.lock.belowland.item.DesolationHandler");
            Method onReleased = type.getMethod("onReleased", ServerPlayer.class, int.class);
            onReleased.invoke(null, player, 47);
        } catch (Throwable ignored) {
        } finally {
            DESOLATION_BYPASS.set(previous);
        }
    }

    // ------------------------------------------------------------------
    // Client audio during our freeze frame
    // ------------------------------------------------------------------

    /**
     * Our hit-stop cancels {@code Minecraft.tick()} for 0.5s, which also stops
     * {@code ClientTickEvent.Post}. Belowland pauses all sound through its parry effect on that
     * event and only resumes it when the post event runs again. Calling its tick during the
     * freeze lets the pause finish normally so fight music comes back.
     */
    public static void tickClientAudioTick() {
        if (!isBelowlandLoaded()) {
            return;
        }
        try {
            if (!belowlandParryClientTickChecked) {
                belowlandParryClientTickChecked = true;
                Class<?> effect = Class.forName("com.lock.belowland.client.effect.ParryEffectClient");
                Class<?> event = Class.forName("net.minecraftforge.event.TickEvent$ClientTickEvent");
                belowlandParryClientTick = effect.getDeclaredMethod("onClientTick", event);
                belowlandParryClientTick.setAccessible(true);
            }
            if (belowlandParryClientTick != null) {
                belowlandParryClientTick.invoke(null, new Object[] { null });
            }
        } catch (Throwable ignored) {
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
