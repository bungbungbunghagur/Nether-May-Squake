package com.nethermaysquake.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.nethermaysquake.net.EthanAnimPayload;
import com.offhandparry.OffhandParry;
import com.offhandparry.parry.ModDamage;
import com.offhandparry.parry.ParryManager;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.brigadier.arguments.StringArgumentType;

import org.joml.Vector3f;

/**
 * The phase 2 Ethan fight, turned into a Minos Prime fight: the Belowland brain is stopped and
 * this controller moves and attacks instead. Everything here uses only vanilla types, so the
 * class loads fine when Belowland is not installed. The optional Belowland mixins are the only
 * callers.
 *
 * <p>ULTRAKILL uses 100 HP and big flat hits; Minecraft uses 20 HP and has armor. The numbers are
 * scaled at 0.1x: 50 becomes 5 HP (2.5 hearts), 30 becomes 3 HP and 25 becomes 2.5 HP. The
 * combos are also tuned so one full combo cannot delete a full-health player.</p>
 */
public final class EthanPrime {
    private static final float DAMAGE_SCALE = 0.115F;
    private static final DustParticleOptions PRIME_YELLOW =
            new DustParticleOptions(new Vector3f(1.0F, 0.86F, 0.18F), 1.0F);
    private static final DustParticleOptions PRIME_BLUE =
            new DustParticleOptions(new Vector3f(0.3F, 0.55F, 1.0F), 1.2F);
    /** Length of the intro speech track (949 ticks = 47.45s). */
    private static final int INTRO_TICKS = 949;
    /** Caption ticks for each intro line, matched to the spoken intro track. */
    private static final int[] INTRO_LINE_TICKS = { 42, 123, 255, 511, 540, 586, 839 };
    /** Outro speech: the "Agh!" plays at once, then these three lines in chat. */
    private static final String[] OUTRO_LINES = {
            "Forgive me my Friends",
            "For i have failed to save you",
            "From the cold dark lands.."
    };
    /** Caption ticks matched to the three spoken outro lines (4.22s, 7.35s, 13.20s). */
    private static final int[] OUTRO_LINE_TICKS = { 84, 152, 278 };
    private static final int OUTRO_FLOAT_START = 330;
    private static final int OUTRO_BREAK_START = 380;
    private static final int OUTRO_EXPLODE_TICK = 520;
    /** Belowland's enrage transition runs 251 frames at 3 frames per server tick (84 ticks). */
    private static final int PHASE_TRANSITION_TICKS = 84;
    /** Length of the fight track (372.73s), so it loops while the fight goes on. */
    private static final long FIGHT_MUSIC_TICKS = 7455L;
    /** Speed the glowing netherrack falls, in blocks per tick. */
    private static final double SUMMON_FALL_SPEED = 0.09D;
    /** Height above the ground where the summoning netherrack appears. */
    private static final double SUMMON_HEIGHT = 7.0D;
    private static final String SPAWN_TEAM = "ethanprime";
    private static final String[] INTRO_LINES = {
            "Ahh... free at last.",
            "O Notch.. now dawns thy reckoning,",
            "and thy game shall GLISTEN before the temples of the Belowland!",
            "Player of steel",
            "my gratitude upon thee for my freedom.",
            "But thy ignorance of the creatures you're making stronger, is NOT forgotten!",
            "And thy punishment... is DEATH"
    };
    private static final int STAMINA_PHASE_ONE = 6;
    private static final int STAMINA_PHASE_TWO = 12;
    private static final int STAMINA_VIOLENT_ONE = 10;
    private static final int STAMINA_UMD_ONE = 15;
    private static final int STAMINA_REGEN_TICKS = 12;

    private static final Map<UUID, PrimeState> STATES = new HashMap<>();
    private static final List<Serpent> SERPENTS = new ArrayList<>();
    private static final List<Summon> SUMMONS = new ArrayList<>();
    /** Player death lines waiting for that player to respawn. */
    private static final List<PendingRespawn> PENDING_RESPAWNS = new ArrayList<>();
    private static final String LOCK_ID = "nethermaysquake_ethanprime";
    private static final SavedData.Factory<PrimeLockData> LOCK_FACTORY =
            new SavedData.Factory<>(PrimeLockData::new,
                    (tag, registries) -> new PrimeLockData(tag), null);
    private static Field wantYawField;
    private static Field wantPitchField;
    private static boolean fieldsLookedUp;

    private EthanPrime() {
    }

    /** Called from the Belowland Ethan mixin when phase 2 starts. */
    public static void onPhaseTwoStarted(LivingEntity ethan) {
        if (ethan == null || ethan.level().isClientSide
                || !BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        ensurePrime(ethan);
        // Spawned as Ethan Prime (Belowland phase 2 look), but his first Minos phase wears
        // Belowland's phase 1 iron armour.
        equipArmor(ethan, false);
        PrimeState state = new PrimeState();
        state.ethan = ethan;
        STATES.put(ethan.getUUID(), state);
        ethan.setHealth(ethan.getMaxHealth());
        startIntro(ethan, state);
    }

    /**
     * Called from the Desolation mixin: a glowing blue netherrack block appears in the air above
     * the ingot, drifts slowly down, shatters with a glass sound and only then brings Ethan Prime
     * in for his intro.
     */
    public static void beginSummon(ServerLevel level, Vec3 at, ServerPlayer summoner) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        double groundY = findGroundY(level, at.x, at.y + 1.5D, at.z, summoner);
        if (Double.isNaN(groundY)) {
            groundY = at.y;
        }
        Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        try {
            Method setBlockState = Display.BlockDisplay.class.getDeclaredMethod("setBlockState",
                    BlockState.class);
            setBlockState.setAccessible(true);
            setBlockState.invoke(display, Blocks.NETHERRACK.defaultBlockState());
        } catch (Throwable ignored) {
            return;
        }
        display.setNoGravity(true);
        display.setPos(at.x, groundY + SUMMON_HEIGHT, at.z);
        display.setGlowingTag(true);
        applyBlueTeam(level, display);
        level.addFreshEntity(display);
        SUMMONS.add(new Summon(level, display, at.x, groundY, at.z,
                summoner == null ? null : summoner.getUUID()));
    }

    private static void tickSummons() {
        if (SUMMONS.isEmpty()) {
            return;
        }
        Iterator<Summon> iterator = SUMMONS.iterator();
        while (iterator.hasNext()) {
            Summon summon = iterator.next();
            if (summon.display.isRemoved()) {
                iterator.remove();
                continue;
            }
            double nextY = summon.display.getY() - SUMMON_FALL_SPEED;
            if (nextY <= summon.groundY + 0.05D) {
                summon.display.discard();
                iterator.remove();
                finishSummon(summon);
                continue;
            }
            summon.display.setPos(summon.x, nextY, summon.z);
            summon.display.setDeltaMovement(Vec3.ZERO);
            summon.ticks++;
            ServerLevel level = summon.level;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, summon.x,
                    nextY + 0.5D, summon.z, 3, 0.35D, 0.35D, 0.35D, 0.01D);
            level.sendParticles(PRIME_BLUE, summon.x, nextY + 0.5D, summon.z,
                    2, 0.3D, 0.3D, 0.3D, 0.01D);
        }
    }

    private static void finishSummon(Summon summon) {
        ServerLevel level = summon.level;
        level.sendParticles(ParticleTypes.EXPLOSION, summon.x, summon.groundY + 0.5D, summon.z,
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.CRIT, summon.x, summon.groundY + 0.5D, summon.z,
                18, 0.4D, 0.4D, 0.4D, 0.08D);
        level.sendParticles(PRIME_BLUE, summon.x, summon.groundY + 0.5D, summon.z,
                16, 0.4D, 0.4D, 0.4D, 0.04D);
        level.playSound(null, summon.x, summon.groundY + 0.5D, summon.z,
                SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.6F, 1.0F);
        spawnEthanPrime(summon);
    }

    private static void spawnEthanPrime(Summon summon) {
        ServerLevel level = summon.level;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("belowland", "ethan"));
        if (!(type.create(level) instanceof Mob mob)) {
            return;
        }
        float yaw = 0.0F;
        if (summon.summoner != null) {
            Player player = level.getPlayerByUUID(summon.summoner);
            if (player != null) {
                yaw = (float) (Mth.atan2(player.getZ() - summon.z, player.getX() - summon.x)
                        * (180.0D / Math.PI)) - 90.0F;
            }
        }
        mob.moveTo(summon.x, summon.groundY, summon.z, yaw, 0.0F);
        EventHooks.finalizeMobSpawn(mob, level,
                level.getCurrentDifficultyAt(BlockPos.containing(summon.x, summon.groundY, summon.z)),
                MobSpawnType.EVENT, null);
        // Do not print Belowland's old "etHaN has joined the game" line for the Prime summon.
        Field announced = findField(mob.getClass(), "announced");
        if (announced != null) {
            try {
                announced.setBoolean(mob, true);
            } catch (Throwable ignored) {
            }
        }
        level.addFreshEntity(mob);
        try {
            Method enterPhaseTwo = mob.getClass().getDeclaredMethod("enterPhaseTwo");
            enterPhaseTwo.setAccessible(true);
            enterPhaseTwo.invoke(mob);
        } catch (Throwable ignored) {
        }
    }

    private static void startIntro(LivingEntity ethan, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.intro = true;
        state.introTicks = 0;
        state.nextIntroLine = 0;
        state.minosPhase = 1;
        state.action = Action.IDLE;
        state.ticks = 0;
        state.timer = 0;
        state.recoverTicks = 0;
        state.openTicks = 0;
        state.stamina = maxStamina(state, difficultyLevel(level));
        state.regenTicks = STAMINA_REGEN_TICKS;
        zeroMotion(ethan);
        ethan.setNoGravity(true);
        playMusic(level, ethan, OffhandParry.ETHAN_PRIME_INTRO.get());
    }

    private static void tickIntro(LivingEntity ethan, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        zeroMotion(ethan);
        LivingEntity target = findTarget(level, ethan);
        if (target != null) {
            lookAt(ethan, target);
        }
        state.introTicks++;
        while (state.nextIntroLine < INTRO_LINES.length
                && state.introTicks >= INTRO_LINE_TICKS[state.nextIntroLine]) {
            announce(ethan, INTRO_LINES[state.nextIntroLine]);
            state.nextIntroLine++;
        }
        if (state.introTicks >= INTRO_TICKS) {
            state.intro = false;
            stopMusic(level, OffhandParry.ETHAN_PRIME_INTRO.get());
            playMusic(level, ethan, OffhandParry.ETHAN_PRIME_FIGHT.get());
            state.fightMusicStart = level.getGameTime();
            state.action = Action.IDLE;
            state.ticks = 0;
            state.timer = 20;
        }
    }

    private static void enterMinosPhaseTwo(ServerLevel level, LivingEntity ethan, PrimeState state) {
        state.minosPhase = 2;
        state.stamina = maxStamina(state, difficultyLevel(level));
        state.regenTicks = STAMINA_REGEN_TICKS;
        state.timer = Math.min(state.timer, 4);
        ethan.setGlowingTag(true);
        applyBlueTeam(level, ethan);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, ethan.getX(), ethan.getY() + 1.0D,
                ethan.getZ(), 30, 0.4D, 0.8D, 0.4D, 0.04D);
        level.sendParticles(PRIME_BLUE, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                24, 0.4D, 0.8D, 0.4D, 0.04D);
        level.playSound(null, ethan.getX(), ethan.getY(), ethan.getZ(),
                SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2F, 0.7F);
    }

    /**
     * Reaching 0 HP the first time does not kill him: he plays Belowland's own phase 2
     * transition animation, but re-gears with diamond armour and heals back to 1024 HP.
     */
    private static void beginPhaseTwoTransition(ServerLevel level, LivingEntity ethan, PrimeState state) {
        discardSerpentsOf(ethan);
        state.transitioning = true;
        state.transitionTicks = 0;
        state.action = Action.IDLE;
        state.ticks = 0;
        state.hits = 0;
        state.openTicks = 0;
        state.recoverTicks = 0;
        state.point = null;
        zeroMotion(ethan);
        ethan.setNoGravity(true);
        ethan.setHealth(1.0F);
        playVoice(ethan, OffhandParry.ETHAN_VOICE_WEAK.get(), 2.0F);
        announce(ethan, "WEAK");
        playAnim(ethan, EthanAnimPayload.PHASE_TRANSITION, PHASE_TRANSITION_TICKS);
        playOptionalSound(level, ethan, "belowland", "entity.ethan.enrage_cutscene", 2.0F, 1.0F);
        playOptionalSound(level, ethan, "belowland", "entity.ethan.enrage", 2.0F, 1.0F);
    }

    private static void tickPhaseTwoTransition(LivingEntity ethan, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        zeroMotion(ethan);
        state.transitionTicks++;
        int t = state.transitionTicks;
        int frame = t * 3;
        // Belowland's flyback: drift backwards while the enrage pose plays.
        if (t <= 12) {
            double speed = Math.pow(0.8D, 12 - t);
            double rad = ethan.getYRot() * (Math.PI / 180.0D);
            moveDelta(ethan, new Vec3(Math.sin(rad) * speed, 0.0D, -Math.cos(rad) * speed));
        }
        // Armour appears on the same frames as Belowland's transition, but in diamond.
        if (frame >= 92 && frame - 3 < 92) {
            ethan.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        }
        if (frame >= 107 && frame - 3 < 107) {
            ethan.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        }
        if (frame >= 122 && frame - 3 < 122) {
            ethan.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        }
        if (frame >= 137 && frame - 3 < 137) {
            ethan.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        }
        if (frame >= 188 && frame - 3 < 188) {
            stompTransition(level, ethan);
        }
        level.sendParticles(PRIME_BLUE, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                2, 0.4D, 0.7D, 0.4D, 0.02D);
        if (t >= PHASE_TRANSITION_TICKS) {
            finishPhaseTwoTransition(level, ethan, state);
        }
    }

    private static void stompTransition(ServerLevel level, LivingEntity ethan) {
        forcePhaseTwoHealth(ethan);
        ethan.setHealth(ethan.getMaxHealth());
        level.levelEvent(2013, ethan.getOnPos(), 750);
        level.playSound(null, ethan.getX(), ethan.getY(), ethan.getZ(),
                SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 2.0F, 0.8F);
        level.sendParticles(ParticleTypes.CLOUD, ethan.getX(), ethan.getY() + 0.15D, ethan.getZ(),
                36, 1.2D, 0.1D, 1.2D, 0.06D);
        level.sendParticles(PRIME_BLUE, ethan.getX(), ethan.getY() + 0.3D, ethan.getZ(),
                30, 1.0D, 0.15D, 1.0D, 0.04D);
        explosionFx(level, ethan.position().add(0.0D, 0.3D, 0.0D), 2.0F);
    }

    private static void finishPhaseTwoTransition(ServerLevel level, LivingEntity ethan, PrimeState state) {
        state.transitioning = false;
        state.transitionTicks = 0;
        equipArmor(ethan, true);
        forcePhaseTwoHealth(ethan);
        ethan.setHealth(ethan.getMaxHealth());
        playAnim(ethan, 0, 0);
        enterMinosPhaseTwo(level, ethan, state);
    }

    private static void resetToPhaseOne(LivingEntity ethan, PrimeState state) {
        discardSerpentsOf(ethan);
        ServerLevel level = (ServerLevel) ethan.level();
        state.intro = false;
        state.introTicks = 0;
        state.transitioning = false;
        state.transitionTicks = 0;
        state.outro = false;
        state.outroTicks = 0;
        state.minosPhase = 1;
        state.action = Action.IDLE;
        state.ticks = 0;
        state.timer = 20;
        state.hits = 0;
        state.openTicks = 0;
        state.recoverTicks = 0;
        state.point = null;
        state.lastWasSerpent = false;
        state.stamina = maxStamina(state, difficultyLevel(level));
        state.regenTicks = STAMINA_REGEN_TICKS;
        forcePhaseTwoHealth(ethan);
        ethan.setHealth(ethan.getMaxHealth());
        equipArmor(ethan, false);
        ethan.setGlowingTag(false);
        removeFromBlueTeam(level, ethan);
        zeroMotion(ethan);
    }

    private static void equipArmor(LivingEntity ethan, boolean diamond) {
        ethan.setItemSlot(EquipmentSlot.HEAD, new ItemStack(diamond ? Items.DIAMOND_HELMET : Items.IRON_HELMET));
        ethan.setItemSlot(EquipmentSlot.CHEST, new ItemStack(diamond ? Items.DIAMOND_CHESTPLATE : Items.IRON_CHESTPLATE));
        ethan.setItemSlot(EquipmentSlot.LEGS, new ItemStack(diamond ? Items.DIAMOND_LEGGINGS : Items.IRON_LEGGINGS));
        ethan.setItemSlot(EquipmentSlot.FEET, new ItemStack(diamond ? Items.DIAMOND_BOOTS : Items.IRON_BOOTS));
    }

    private static void forcePhaseTwoHealth(LivingEntity ethan) {
        if (ethan.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH) != null) {
            ethan.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                    .setBaseValue(1024.0D);
        }
    }

    /** Called from the death listener. */
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide) {
            return;
        }
        if (entity instanceof ServerPlayer player) {
            onPlayerDied(player);
        } else if (BelowlandCompat.isPhaseTwoEthan(entity)) {
            onBossDied(entity);
        }
    }

    /** Stops all damage during the intro, the phase 2 transition and the outro. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide) {
            return;
        }
        if (!BelowlandCompat.isPhaseTwoEthan(entity)) {
            return;
        }
        PrimeState state = STATES.get(entity.getUUID());
        if (state == null) {
            return;
        }
        if (state.intro || state.transitioning || state.outro
                || !ModDamage.isArmDamage(event.getSource())) {
            event.setCanceled(true);
        }
    }

    /**
     * Turns the first real lethal hit of each boss phase into the phase 2 transition or the
     * Minos Prime outro: health is put back to 1 before the death check runs.
     */
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide) {
            return;
        }
        if (!BelowlandCompat.isPhaseTwoEthan(entity) || entity.getHealth() > 0.0F) {
            return;
        }
        PrimeState state = STATES.get(entity.getUUID());
        if (state == null || state.intro || state.transitioning || state.outro) {
            return;
        }
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        entity.setHealth(1.0F);
        if (state.minosPhase == 1) {
            beginPhaseTwoTransition(level, entity, state);
        } else {
            beginOutro(level, entity, state);
        }
    }

    private static void onPlayerDied(ServerPlayer player) {
        for (PrimeState state : STATES.values()) {
            LivingEntity ethan = state.ethan;
            if (ethan == null || !ethan.isAlive() || ethan.level() != player.level()) {
                continue;
            }
            if (state.intro || state.transitioning || state.outro) {
                continue;
            }
            resetToPhaseOne(ethan, state);
            // The "useless!" line plays once the player is back, not on the death screen.
            if (ethan.level() instanceof ServerLevel level) {
                PENDING_RESPAWNS.removeIf(p -> p.player.equals(player.getUUID()));
                PENDING_RESPAWNS.add(new PendingRespawn(level, ethan.getUUID(), player.getUUID()));
            }
        }
    }

    /** Called when a player respawns: plays Ethan Prime's delayed "useless!" line. */
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!BelowlandCompat.primeBossesEnabled()
                || !(event.getEntity() instanceof ServerPlayer player)
                || player.level().isClientSide) {
            return;
        }
        Iterator<PendingRespawn> iterator = PENDING_RESPAWNS.iterator();
        while (iterator.hasNext()) {
            PendingRespawn pending = iterator.next();
            if (!pending.player.equals(player.getUUID()) || pending.level != player.level()) {
                continue;
            }
            iterator.remove();
            Entity found = pending.level.getEntity(pending.ethan);
            if (!(found instanceof LivingEntity ethan) || !ethan.isAlive()) {
                continue;
            }
            PrimeState state = STATES.get(ethan.getUUID());
            if (state == null || state.outro) {
                continue;
            }
            playVoice(ethan, OffhandParry.ETHAN_VOICE_USELESS.get(), 2.0F);
            announce(ethan, "useless!", player);
            if (ethan.level() instanceof ServerLevel level) {
                stopMusic(level, OffhandParry.ETHAN_PRIME_FIGHT.get());
                playMusic(level, ethan, OffhandParry.ETHAN_PRIME_FIGHT.get());
                state.fightMusicStart = level.getGameTime();
            }
        }
    }

    private static void onBossDied(LivingEntity ethan) {
        discardSerpentsOf(ethan);
        PENDING_RESPAWNS.removeIf(p -> p.ethan.equals(ethan.getUUID()));
        PrimeState state = STATES.remove(ethan.getUUID());
        if (state != null) {
            discardDebris(state);
        }
        if (ethan.level() instanceof ServerLevel level) {
            stopMusic(level, OffhandParry.ETHAN_PRIME_INTRO.get());
            stopMusic(level, OffhandParry.ETHAN_PRIME_FIGHT.get());
        }
    }

    // ------------------------------------------------------------------
    // Minos Prime outro
    // ------------------------------------------------------------------

    private static void beginOutro(ServerLevel level, LivingEntity ethan, PrimeState state) {
        discardSerpentsOf(ethan);
        state.outro = true;
        state.outroTicks = 0;
        state.nextOutroLine = 0;
        state.outroArmor.clear();
        // Record the armour that is still intact at the moment he dies.
        for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
            ItemStack piece = ethan.getItemBySlot(slot);
            if (!piece.isEmpty()) {
                state.outroArmor.add(piece.copy());
            }
        }
        state.action = Action.IDLE;
        state.ticks = 0;
        state.openTicks = 0;
        state.recoverTicks = 0;
        zeroMotion(ethan);
        ethan.setNoGravity(true);
        ethan.setHealth(1.0F);
        stopMusic(level, OffhandParry.ETHAN_PRIME_INTRO.get());
        stopMusic(level, OffhandParry.ETHAN_PRIME_FIGHT.get());
        playAnim(ethan, EthanAnimPayload.OUTRO, OUTRO_EXPLODE_TICK + 20);
        level.playSound(null, ethan.getX(), ethan.getY() + 1.5D, ethan.getZ(),
                OffhandParry.ETHAN_PRIME_OUTRO.get(), SoundSource.HOSTILE, 2.0F, 1.0F);
    }

    private static void tickOutro(LivingEntity ethan, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.outroTicks++;
        int t = state.outroTicks;
        zeroMotion(ethan);
        ethan.setNoGravity(true);
        if (ethan.getHealth() > 1.0F) {
            ethan.setHealth(1.0F);
        }
        while (state.nextOutroLine < OUTRO_LINES.length
                && t >= OUTRO_LINE_TICKS[state.nextOutroLine]) {
            announce(ethan, OUTRO_LINES[state.nextOutroLine]);
            state.nextOutroLine++;
        }
        if (t == OUTRO_FLOAT_START) {
            // The death scream plays while he rises into the air.
            playVoice(ethan, OffhandParry.ETHAN_PRIME_SCREAM.get(), 2.5F);
        }
        if (t >= OUTRO_FLOAT_START) {
            // Rise slowly into the air while the body starts to come apart.
            ethan.setPos(ethan.getX(), ethan.getY() + 0.055D, ethan.getZ());
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, ethan.getX(),
                    ethan.getY() + 1.0D, ethan.getZ(), 3, 0.4D, 0.7D, 0.4D, 0.02D);
            level.sendParticles(PRIME_BLUE, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                    3, 0.4D, 0.7D, 0.4D, 0.02D);
            level.sendParticles(ParticleTypes.END_ROD, ethan.getX(), ethan.getY() + 1.2D,
                    ethan.getZ(), 1, 0.3D, 0.6D, 0.3D, 0.01D);
        }
        if (t == OUTRO_BREAK_START) {
            spawnDebris(level, ethan, state);
        }
        if (t > OUTRO_BREAK_START) {
            tickDebris(level, state);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, ethan.getX(), ethan.getY() + 1.0D,
                    ethan.getZ(), 2, 0.45D, 0.7D, 0.45D, 0.02D);
            level.sendParticles(PRIME_BLUE, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                    4, 0.45D, 0.75D, 0.45D, 0.04D);
        }
        if (t >= OUTRO_EXPLODE_TICK) {
            finishOutro(level, ethan, state);
        }
    }

    private static void spawnDebris(ServerLevel level, LivingEntity ethan, PrimeState state) {
        EquipmentSlot[] armorSlots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET };
        double[] heights = { 1.7D, 1.15D, 0.65D, 0.2D };
        for (int i = 0; i < armorSlots.length; i++) {
            ItemStack piece = ethan.getItemBySlot(armorSlots[i]);
            if (piece.isEmpty()) {
                continue; // This piece broke during the fight.
            }
            // Only the pieces that are still intact are shown breaking off. They drop with the
            // rest of the loot when the outro finishes.
            Display.ItemDisplay display = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
            display.getSlot(0).set(piece.copy());
            display.setNoGravity(true);
            double yaw = i * (Math.PI / 2.0D) + 0.4D;
            display.setPos(ethan.getX() + Math.cos(yaw) * 0.25D,
                    ethan.getY() + heights[i], ethan.getZ() + Math.sin(yaw) * 0.25D);
            level.addFreshEntity(display);
            state.debris.add(new Debris(display, Math.cos(yaw) * 0.045D, 0.035D,
                    Math.sin(yaw) * 0.045D));
        }
        level.sendParticles(ParticleTypes.CRIT, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                30, 0.5D, 0.8D, 0.5D, 0.12D);
        level.sendParticles(ParticleTypes.EXPLOSION, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                3, 0.4D, 0.8D, 0.4D, 0.0D);
    }

    private static void tickDebris(ServerLevel level, PrimeState state) {
        Iterator<Debris> iterator = state.debris.iterator();
        while (iterator.hasNext()) {
            Debris debris = iterator.next();
            if (debris.display.isRemoved()) {
                iterator.remove();
                continue;
            }
            debris.display.setPos(debris.display.getX() + debris.vx,
                    debris.display.getY() + debris.vy,
                    debris.display.getZ() + debris.vz);
            debris.display.setDeltaMovement(Vec3.ZERO);
            debris.display.setYRot(debris.display.getYRot() + 9.0F);
        }
    }

    private static void discardDebris(PrimeState state) {
        for (Debris debris : state.debris) {
            if (debris.display != null && !debris.display.isRemoved()) {
                debris.display.discard();
            }
        }
        state.debris.clear();
    }

    private static void finishOutro(ServerLevel level, LivingEntity ethan, PrimeState state) {
        discardDebris(state);
        Vec3 center = ethan.position().add(0.0D, 1.0D, 0.0D);
        explosionFx(level, center, 4.0F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z,
                3, 1.0D, 1.0D, 1.0D, 0.0D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z,
                80, 1.2D, 1.2D, 1.2D, 0.08D);
        level.sendParticles(PRIME_BLUE, center.x, center.y, center.z,
                80, 1.4D, 1.4D, 1.4D, 0.08D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z,
                36, 1.4D, 1.2D, 1.4D, 0.06D);
        playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.6F);
        playAt(level, center, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0F, 0.7F);
        dropOutroLoot(level, ethan, state);
        setFightLocked(level, true);
        PENDING_RESPAWNS.removeIf(p -> p.ethan.equals(ethan.getUUID()));
        STATES.remove(ethan.getUUID());
        discardSerpentsOf(ethan);
        stopMusic(level, OffhandParry.ETHAN_PRIME_INTRO.get());
        stopMusic(level, OffhandParry.ETHAN_PRIME_FIGHT.get());
        ethan.discard();
    }

    private static void dropOutroLoot(ServerLevel level, LivingEntity ethan, PrimeState state) {
        // Drop the armour that was still intact when he died, together with the other loot.
        // The copies are made invulnerable so the death explosion cannot destroy them.
        for (ItemStack stack : state.outroArmor) {
            net.minecraft.world.entity.item.ItemEntity drop = ethan.spawnAtLocation(stack.copy());
            if (drop != null) {
                drop.setInvulnerable(true);
            }
        }
        state.outroArmor.clear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ethan.setItemSlot(slot, ItemStack.EMPTY);
        }
        // Belowland's own drop routine drops his hotbar gear, shield and arrows.
        try {
            Method dropCustom = ethan.getClass().getDeclaredMethod("dropCustomDeathLoot",
                    ServerLevel.class, DamageSource.class, boolean.class);
            dropCustom.setAccessible(true);
            dropCustom.invoke(ethan, level, level.damageSources().generic(), true);
        } catch (Throwable ignored) {
        }
        // And his default loot table: 4 iron ingots and a diamond.
        try {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath("belowland", "entities/ethan"));
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, ethan)
                    .withParameter(LootContextParams.ORIGIN, ethan.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                    .create(LootContextParamSets.ENTITY);
            table.getRandomItems(params, ethan::spawnAtLocation);
        } catch (Throwable ignored) {
        }
    }

    private static void playOptionalSound(ServerLevel level, LivingEntity ethan,
            String namespace, String path, float volume, float pitch) {
        try {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, path);
            SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
            if (sound != null) {
                level.playSound(null, ethan.getX(), ethan.getEyeY(), ethan.getZ(), sound,
                        SoundSource.HOSTILE, volume, pitch);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void discardSerpentsOf(LivingEntity ethan) {
        for (Serpent serpent : new ArrayList<>(SERPENTS)) {
            if (serpent.owner == ethan) {
                if (serpent.tnt != null && !serpent.tnt.isRemoved()) {
                    serpent.tnt.discard();
                }
                SERPENTS.remove(serpent);
            }
        }
    }

    /** Called when the player parries one of Ethan Prime's melee attacks. */
    public static void onParried(LivingEntity ethan) {
        if (ethan == null || ethan.level().isClientSide) {
            return;
        }
        PrimeState state = STATES.get(ethan.getUUID());
        if (state == null || state.intro || state.transitioning || state.outro
                || state.hurtVoiceCooldown > 0) {
            return;
        }
        state.hurtVoiceCooldown = 30;
        playVoice(ethan, OffhandParry.ETHAN_VOICE_HURT.get(), 1.6F);
    }

    /** True when Ethan Prime's melee cannot be parried (Violent+ phase 2). */
    public static boolean blocksMeleeParry(Entity entity) {
        if (!(entity instanceof LivingEntity) || !(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        PrimeState state = STATES.get(entity.getUUID());
        return state != null && !state.intro && !state.transitioning && !state.outro
                && state.minosPhase >= 2 && difficultyLevel(level) >= 2;
    }

    /** Keeps the phase 2 Ethan renamed, unarmed and floating like Minos Prime. */
    public static void ensurePrime(LivingEntity ethan) {
        if (ethan == null || ethan.level().isClientSide
                || !BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        ethan.setNoGravity(true);
        ethan.resetFallDistance();
        Component name = ethan.getCustomName();
        if (name == null || !"Ethan Prime".equals(name.getString())) {
            ethan.setCustomName(Component.literal("Ethan Prime"));
        }
        if (!ethan.isCustomNameVisible()) {
            ethan.setCustomNameVisible(true);
        }
        if (!ethan.getMainHandItem().isEmpty()) {
            ethan.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (!ethan.getOffhandItem().isEmpty()) {
            ethan.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        if (ethan.isUsingItem()) {
            ethan.stopUsingItem();
        }
        // Belowland's phase 2 resistance is not part of the Minos fight.
        ethan.removeEffect(MobEffects.DAMAGE_RESISTANCE);
    }

    /** Runs one server tick of the Minos controller. Called from the brain mixin. */
    public static void tick(LivingEntity ethan) {
        if (ethan == null || !BelowlandCompat.primeBossesEnabled()
                || !(ethan.level() instanceof ServerLevel level) || !ethan.isAlive()) {
            return;
        }
        ensurePrime(ethan);
        PrimeState state = STATES.computeIfAbsent(ethan.getUUID(), id -> new PrimeState());
        state.ethan = ethan;
        if (state.hurtVoiceCooldown > 0) {
            state.hurtVoiceCooldown--;
        }
        if (state.outro) {
            tickOutro(ethan, state);
            return;
        }
        if (state.intro) {
            tickIntro(ethan, state);
            return;
        }
        if (state.transitioning) {
            tickPhaseTwoTransition(ethan, state);
            return;
        }
        // The fight song loops for as long as the encounter lasts.
        if (state.fightMusicStart >= 0L
                && level.getGameTime() - state.fightMusicStart >= FIGHT_MUSIC_TICKS) {
            playMusic(level, ethan, OffhandParry.ETHAN_PRIME_FIGHT.get());
            state.fightMusicStart = level.getGameTime();
        }
        if (state.minosPhase >= 2) {
            spawnPhaseTwoAura(level, ethan);
        }
        LivingEntity target = findTarget(level, ethan);
        if (target == null) {
            state.action = Action.IDLE;
            state.ticks = 0;
            state.timer = 5;
            state.openTicks = 0;
            zeroMotion(ethan);
            return;
        }
        if (ethan instanceof Mob mob && mob.getTarget() != target) {
            mob.setTarget(target);
        }
        int difficulty = difficultyLevel(level);
        float pace = difficulty >= 3 ? 0.65F : difficulty == 2 ? 0.82F : 1.0F;

        lookAt(ethan, target);

        if (state.openTicks > 0) {
            state.openTicks--;
            zeroMotion(ethan);
            return;
        }

        switch (state.action) {
            case IDLE -> tickIdle(ethan, target, state, difficulty, pace);
            case BOXING -> tickBoxing(ethan, target, state, difficulty, pace);
            case KICK -> tickKick(ethan, target, state, difficulty, pace);
            case DROPKICK -> tickDropkick(ethan, target, state, difficulty, pace);
            case DIVE -> tickDive(ethan, target, state, difficulty, pace);
            case SLAM -> tickSlam(ethan, target, state, difficulty, pace);
            case UPPERCUT -> tickUppercut(ethan, target, state, difficulty, pace);
            case OVERHEAD -> tickOverhead(ethan, target, state, difficulty, pace);
            case SERPENT -> tickSerpentAction(ethan, target, state, difficulty, pace);
        }

        // The entity travels after customServerAiStep, so leave it with no drift of its own.
        zeroMotion(ethan);
    }

    // ------------------------------------------------------------------
    // Idle and action selection
    // ------------------------------------------------------------------

    private static void tickIdle(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        // Stamina slowly comes back between attacks.
        if (state.stamina < maxStamina(state, difficulty) && --state.regenTicks <= 0) {
            state.stamina++;
            state.regenTicks = STAMINA_REGEN_TICKS;
        }
        // Out of stamina: he cannot attack for a moment and stalks toward the player.
        if (state.recoverTicks > 0) {
            state.recoverTicks--;
            walkToward(ethan, target, walkSpeed(state));
            return;
        }
        if (state.timer > 0) {
            state.timer--;
            // On attack cooldown he walks around to close the gap instead of standing still.
            walkToward(ethan, target, walkSpeed(state));
            return;
        }
        double distance = ethan.distanceTo(target);
        // A serpent often follows other moves, far more often in the second phase.
        // Only one serpent may be in flight at a time.
        float followupChance = state.minosPhase >= 2 ? 0.4F : 0.12F;
        if (!state.lastWasSerpent && !hasActiveSerpent(ethan)
                && ethan.getRandom().nextFloat() < followupChance) {
            startAction(Action.SERPENT, ethan, target, state, difficulty);
            return;
        }
        int roll = ethan.getRandom().nextInt(100);
        Action next;
        if (distance > 14.0D) {
            next = roll < 38 ? Action.DROPKICK
                    : roll < 58 ? Action.SLAM
                    : roll < 82 ? Action.DIVE
                    : Action.SERPENT;
        } else if (distance > 6.0D) {
            next = roll < 28 ? Action.DROPKICK
                    : roll < 48 ? Action.KICK
                    : roll < 66 ? Action.SERPENT
                    : roll < 82 ? Action.DIVE
                    : Action.SLAM;
        } else if (!target.onGround()) {
            next = roll < 50 ? Action.UPPERCUT
                    : roll < 78 ? Action.OVERHEAD
                    : Action.KICK;
        } else {
            next = roll < 30 ? Action.BOXING
                    : roll < 56 ? Action.KICK
                    : roll < 72 ? Action.OVERHEAD
                    : roll < 84 ? Action.SLAM
                    : roll < 94 ? Action.DROPKICK
                    : Action.SERPENT;
        }
        if (next == Action.SERPENT && hasActiveSerpent(ethan)) {
            next = distance > 6.0D ? Action.DIVE : Action.KICK;
        }
        if (!canAfford(state, next, difficulty)) {
            next = fallbackAffordable(state, distance, difficulty);
            if (next == Action.SERPENT && hasActiveSerpent(ethan)) {
                next = distance > 6.0D ? Action.DIVE : Action.KICK;
            }
        }
        if (next == null) {
            state.timer = 6;
            walkToward(ethan, target, walkSpeed(state));
            return;
        }
        startAction(next, ethan, target, state, difficulty);
    }

    private static void startAction(Action action, LivingEntity ethan, LivingEntity target,
            PrimeState state, int difficulty) {
        state.action = action;
        state.ticks = 0;
        state.hits = 0;
        state.point = null;
        state.groundY = target.getY();
        state.lastWasSerpent = action == Action.SERPENT;
        if (maxStamina(state, difficulty) != Integer.MAX_VALUE) {
            state.stamina = Math.max(0, state.stamina - attackCost(action));
            if (state.stamina <= 0) {
                state.recoverTicks = difficulty <= 0 ? 80 : 40;
            }
        }

        switch (action) {
            case BOXING -> {
                playVoice(ethan, OffhandParry.ETHAN_VOICE_THY_END.get(), 1.6F);
                announce(ethan, "Thy end is now!");
                play(ethan, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.1F);
                playAnim(ethan, EthanAnimPayload.PUNCH_RIGHT, 9);
            }
            case KICK -> {
                playVoice(ethan, OffhandParry.ETHAN_VOICE_PREPARE.get(), 1.6F);
                announce(ethan, "Prepare thyself!");
            }
            case DROPKICK -> {
                playVoice(ethan, OffhandParry.ETHAN_VOICE_JUDGEMENT.get(), 1.6F);
                announce(ethan, "Judgement!");
                beginDropkick(ethan, target, state);
            }
            case DIVE -> {
                playVoice(ethan, OffhandParry.ETHAN_VOICE_DIE.get(), 1.6F);
                announce(ethan, "Die!");
                beginDive(ethan, target, state);
            }
            case SLAM -> {
                playVoice(ethan, OffhandParry.ETHAN_VOICE_CRUSH.get(), 1.6F);
                announce(ethan, "Crush!");
                beginSlam(ethan, target, state);
            }
            case OVERHEAD -> {
                state.point = target.position();
                playAnim(ethan, EthanAnimPayload.OVERHEAD, 16);
            }
            case UPPERCUT, SERPENT -> {
                // No voice line; these are follow-ups or a quiet throw.
            }
            default -> {
            }
        }
    }

    private static void idleFor(PrimeState state, int baseTicks, float pace) {
        state.action = Action.IDLE;
        state.ticks = 0;
        // Phase 2 attacks come much faster: the recovery between them is cut in half.
        float phasePace = state.minosPhase >= 2 ? 0.5F : 1.0F;
        state.timer = Math.max(2, Math.round(baseTicks * 0.9F * pace * phasePace));
    }

    // ------------------------------------------------------------------
    // "Thy end is now!" - four-hit boxing combo
    // ------------------------------------------------------------------

    private static void tickBoxing(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;

        // An airborne player turns the combo into an uppercut.
        if (state.hits < 4 && state.ticks >= 2 && !target.onGround()) {
            state.action = Action.UPPERCUT;
            state.ticks = 0;
            state.hits = 0;
            return;
        }

        int[] hitTicks = {5, 11, 17, 24};
        if (state.hits < 4 && state.ticks == hitTicks[state.hits] - 3) {
            playAnim(ethan, state.hits % 2 == 0 ? EthanAnimPayload.PUNCH_RIGHT
                    : EthanAnimPayload.PUNCH_LEFT, 7);
        }
        if (state.hits < 4 && state.ticks >= hitTicks[state.hits]) {
            double gap = ethan.distanceTo(target);
            if (gap > 2.0D) {
                moveToward(ethan, target.position(), Math.min(0.45D, gap - 1.6D));
            }
            boolean finalHit = state.hits == 3;
            boolean connected = false;
            if (ethan.distanceTo(target) <= 4.3D) {
                float damage = finalHit ? 2.8F : 1.7F;
                connected = strike(ethan, target, damage, finalHit ? 0.45D : 0.18D, 0.0D);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getEyeY() - 0.2D,
                        target.getZ(), finalHit ? 12 : 6, 0.2D, 0.2D, 0.2D, 0.08D);
                level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        finalHit ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG,
                        SoundSource.HOSTILE, 1.0F, 0.95F);
                ethan.swing(InteractionHand.MAIN_HAND, true);
            }
            state.hits++;

            if (finalHit) {
                if (!connected) {
                    if (ethan.distanceTo(target) <= 4.3D) {
                        // The final punch was parried (or dodged through): briefly open.
                        restoreParryStamina(state, difficulty);
                        state.openTicks = 36;
                        idleFor(state, 16, pace);
                    } else {
                        // A whiff only leaves a short gap.
                        state.openTicks = 4;
                        idleFor(state, 24, pace);
                    }
                    return;
                }
                // Parryable on Easy / Normal and leaves him open longer there.
                state.openTicks = difficulty <= 1 ? 24 : 5;
                idleFor(state, 28, pace);
            }
        }
    }

    // ------------------------------------------------------------------
    // "Prepare thyself!" - two-kick combo ending in a homing serpent
    // ------------------------------------------------------------------

    private static void tickKick(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;
        int[] kickTicks = {5, 12};
        if (state.hits < 2 && state.ticks == kickTicks[state.hits] - 3) {
            playAnim(ethan, state.hits == 0 ? EthanAnimPayload.KICK_RIGHT
                    : EthanAnimPayload.KICK_LEFT, 8);
        }
        if (state.hits < 2 && state.ticks >= kickTicks[state.hits]) {
            double gap = ethan.distanceTo(target);
            if (gap > 2.0D) {
                moveToward(ethan, target.position(), Math.min(0.5D, gap - 1.6D));
            }
            if (ethan.distanceTo(target) <= 4.2D) {
                float damage = 1.7F;
                strike(ethan, target, damage, 0.25D, 0.0D);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(),
                        target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
                level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0F, 1.0F);
                ethan.swing(InteractionHand.MAIN_HAND, true);
            }
            state.hits++;
        }
        if (state.hits >= 2 && state.ticks == 19 && spawnSerpent(ethan, target)) {
            playAnim(ethan, EthanAnimPayload.SERPENT_THROW, 10);
        }
        if (state.ticks >= 27) {
            idleFor(state, 28, pace);
        }
    }

    // ------------------------------------------------------------------
    // "Judgement!" - high-range teleport dropkick with a 50-damage explosion
    // ------------------------------------------------------------------

    private static void beginDropkick(LivingEntity ethan, LivingEntity target, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        Vec3 away = ethan.position().subtract(target.position());
        Vec3 flat = new Vec3(away.x, 0.0D, away.z);
        if (flat.lengthSqr() < 0.01D) {
            flat = target.getLookAngle().scale(-1.0D);
        }
        flat = new Vec3(flat.x, 0.0D, flat.z).normalize();
        Vec3 start = target.position().add(flat.scale(7.0D)).add(0.0D, 0.8D, 0.0D);
        if (safeTeleport(ethan, start.x, start.y, start.z)) {
            level.sendParticles(ParticleTypes.PORTAL, ethan.getX(), ethan.getY() + 0.8D,
                    ethan.getZ(), 20, 0.3D, 0.5D, 0.3D, 0.2D);
            playAt(level, ethan.position(), SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.1F);
        }
        state.groundY = target.getY();
        playAnim(ethan, EthanAnimPayload.DROPKICK, 24);
    }

    private static void tickDropkick(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;
        Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 from = ethan.position().add(0.0D, ethan.getBbHeight() * 0.5D, 0.0D);
        Vec3 to = aim.subtract(from);
        double gap = to.length();
        if (gap > 2.6D && state.ticks < 22) {
            Vec3 step = to.normalize().scale(Math.min(0.95D, gap));
            moveDelta(ethan, new Vec3(step.x, step.y * 0.35D, step.z));
            return;
        }

        Vec3 center = target.position().add(0.0D, 0.5D, 0.0D);
        boolean targetInRange = ethan.distanceTo(target) <= 4.2D;
        boolean primaryHit = false;
        boolean parried = false;
        if (targetInRange) {
            float damage = 50.0F * DAMAGE_SCALE;
            primaryHit = strike(ethan, target, damage, 0.55D, 0.25D);
            parried = !primaryHit;
        }

        // On Easy / Normal a parry cancels Judgement outright. On Hard it still goes off.
        if (parried && difficulty <= 1) {
            restoreParryStamina(state, difficulty);
            state.openTicks = 30;
            idleFor(state, 26, pace);
            return;
        }

        explosionFx(level, center, 2.2F);
        explosionArea(level, ethan, center, 3.2D, 50.0F * DAMAGE_SCALE, primaryHit ? target : null);
        playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 1.0F);
        idleFor(state, 34, pace);
    }

    // ------------------------------------------------------------------
    // "Die!" - aerial dive, 30 direct + 25 shockwave
    // ------------------------------------------------------------------

    private static void beginDive(LivingEntity ethan, LivingEntity target, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        double x = target.getX();
        double z = target.getZ();
        double ground = findGroundY(level, x, target.getY() + 1.5D, z, ethan);
        state.groundY = Double.isNaN(ground) ? target.getY() - 64.0D : ground;
        double top = Double.isNaN(ground) ? target.getY() : ground;
        double y = top + 9.0D;
        safeTeleport(ethan, x, y, z);
        level.sendParticles(ParticleTypes.CLOUD, x, top + 0.1D, z, 10, 0.3D, 0.05D, 0.3D, 0.02D);
        playAnim(ethan, EthanAnimPayload.DIVE, 26);
    }

    private static void tickDive(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;
        if (state.ticks <= 8) {
            // Hover for the announcement before dropping.
            return;
        }
        if (!touchesGround(level, ethan)) {
            if (state.ticks >= 80) {
                // No floor to hit: never freeze in the air, just move on.
                idleFor(state, 20, pace);
                return;
            }
            double step = 1.35D;
            if (ethan.getY() > state.groundY + 0.05D) {
                step = Math.min(step, ethan.getY() - state.groundY);
            }
            moveDelta(ethan, new Vec3(0.0D, -step, 0.0D));
            if (!touchesGround(level, ethan) && ethan.getY() <= state.groundY + 0.05D) {
                // The recorded floor was air; keep dropping until a real block is touched.
                state.groundY = ethan.getY() - 64.0D;
            }
            if (!touchesGround(level, ethan)) {
                return;
            }
        }
        Vec3 center = new Vec3(ethan.getX(), ethan.getY(), ethan.getZ());
        Set<UUID> directHit = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, ethan)) {
                continue;
            }
            Vec3 pc = player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
            if (pc.distanceTo(center) <= 2.6D) {
                directHit.add(player.getUUID());
                float damage = 30.0F * DAMAGE_SCALE;
                strike(ethan, player, damage, 0.35D, 0.15D);
            }
        }
        explosionFx(level, center.add(0.0D, 0.2D, 0.0D), 1.8F);
        playAt(level, center, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5F, 1.0F);
        if (difficulty >= 1) {
            // Only players outside the direct hit take the shockwave; no double hit.
            float shockDamage = 25.0F * DAMAGE_SCALE;
            shockwave(level, ethan, center, 5.5D, shockDamage, directHit);
        }
        idleFor(state, 34, pace);
    }

    // ------------------------------------------------------------------
    // "Crush!" - ground slam, 50 explosion + 25 shockwave on Standard+
    // ------------------------------------------------------------------

    private static void beginSlam(LivingEntity ethan, LivingEntity target, PrimeState state) {
        ServerLevel level = (ServerLevel) ethan.level();
        double x = target.getX();
        double z = target.getZ();
        double ground = findGroundY(level, x, target.getY() + 1.5D, z, ethan);
        state.groundY = Double.isNaN(ground) ? target.getY() - 64.0D : ground;
        double top = Double.isNaN(ground) ? target.getY() : ground;
        safeTeleport(ethan, x, top + 12.0D, z);
        playAnim(ethan, EthanAnimPayload.SLAM, 24);
    }

    private static void tickSlam(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;
        if (state.ticks <= 6) {
            return;
        }
        if (!touchesGround(level, ethan)) {
            if (state.ticks >= 80) {
                idleFor(state, 20, pace);
                return;
            }
            double step = 1.65D;
            if (ethan.getY() > state.groundY + 0.05D) {
                step = Math.min(step, ethan.getY() - state.groundY);
            }
            moveDelta(ethan, new Vec3(0.0D, -step, 0.0D));
            if (!touchesGround(level, ethan) && ethan.getY() <= state.groundY + 0.05D) {
                state.groundY = ethan.getY() - 64.0D;
            }
            if (!touchesGround(level, ethan)) {
                return;
            }
        }
        Vec3 center = new Vec3(ethan.getX(), ethan.getY(), ethan.getZ());
        explosionFx(level, center.add(0.0D, 0.3D, 0.0D), 2.8F);
        playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 2.2F, 0.85F);
        float blast = 50.0F * DAMAGE_SCALE;
        Set<UUID> caughtByBlast = explosionArea(level, ethan,
                center.add(0.0D, 0.5D, 0.0D), 3.5D, blast, null);
        // No shockwave on Harmless / Easy. Players hit by the blast do not take it twice.
        if (difficulty >= 1) {
            float shock = 25.0F * DAMAGE_SCALE;
            shockwave(level, ethan, center, 6.0D, shock, caughtByBlast);
        }
        idleFor(state, 40, pace);
    }

    // ------------------------------------------------------------------
    // Uppercut follow-up
    // ------------------------------------------------------------------

    private static void tickUppercut(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;
        if (state.ticks == 1) {
            level.playSound(null, ethan.getX(), ethan.getY() + 1.0D, ethan.getZ(),
                    SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.0F, 0.8F);
            playAnim(ethan, EthanAnimPayload.UPPERCUT, 9);
        }
        if (state.ticks == 3 && ethan.distanceTo(target) <= 4.6D) {
            float damage = 2.3F;
            boolean hurt = strike(ethan, target, damage, 0.05D, 0.0D);
            if (hurt) {
                Vec3 dm = target.getDeltaMovement();
                push(target, new Vec3(dm.x * 0.25D, 1.25D, dm.z * 0.25D));
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(),
                    target.getY() + 1.0D, target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D,
                    target.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.08D);
            ethan.swing(InteractionHand.MAIN_HAND, true);
        }
        // Phase 2: he may throw a serpent at the peak before following up.
        if (state.minosPhase >= 2 && state.ticks == 10 && state.hits == 0 && target.isAlive()) {
            state.hits = 1;
            if (ethan.getRandom().nextFloat() < 0.5F && spawnSerpent(ethan, target)) {
                playAnim(ethan, EthanAnimPayload.SERPENT_THROW, 10);
            }
        }
        if (state.ticks >= 13) {
            if (target.isAlive()) {
                // Phase 2: after the uppercut he can come down with Die! or Crush!.
                if (state.minosPhase >= 2 && ethan.distanceTo(target) <= 14.0D
                        && ethan.getRandom().nextFloat() < 0.45F) {
                    double flat = Math.hypot(target.getX() - ethan.getX(),
                            target.getZ() - ethan.getZ());
                    startAction(flat < 2.5D ? Action.SLAM : Action.DIVE, ethan, target, state,
                            difficulty);
                    return;
                }
                if (!target.onGround() && ethan.distanceTo(target) <= 12.0D
                        && ethan.getRandom().nextFloat() < 0.65F) {
                    state.action = Action.OVERHEAD;
                    state.ticks = 0;
                    state.point = target.position();
                    return;
                }
            }
            idleFor(state, 20, pace);
        }
    }

    // ------------------------------------------------------------------
    // Overhead follow-up: short blink, then a fast downward strike
    // ------------------------------------------------------------------

    private static void tickOverhead(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        ServerLevel level = (ServerLevel) ethan.level();
        state.ticks++;
        if (state.ticks == 1) {
            level.sendParticles(PRIME_YELLOW, ethan.getX(), ethan.getY() + 1.2D, ethan.getZ(),
                    10, 0.25D, 0.3D, 0.25D, 0.02D);
        }
        if (state.ticks == 6) {
            state.groundY = target.getY();
            safeTeleport(ethan, target.getX(), state.groundY + 2.4D, target.getZ());
            level.sendParticles(ParticleTypes.PORTAL, ethan.getX(), ethan.getY() + 0.8D,
                    ethan.getZ(), 16, 0.25D, 0.4D, 0.25D, 0.15D);
            playAt(level, ethan.position(), SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.4F);
        }
        if (state.ticks >= 8 && state.ticks <= 12) {
            if (ethan.getY() > state.groundY + 0.05D) {
                moveDelta(ethan, new Vec3(0.0D, -Math.min(0.95D, ethan.getY() - state.groundY), 0.0D));
            }
        }
        if (state.ticks >= 13) {
            boolean landed = false;
            if (ethan.distanceTo(target) <= 4.2D) {
                float damage = 2.8F;
                landed = strike(ethan, target, damage, 0.25D, 0.0D);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D,
                        target.getZ(), 10, 0.25D, 0.25D, 0.25D, 0.1D);
                playAt(level, target.position(), SoundEvents.MACE_SMASH_GROUND, 1.0F, 1.2F);
                ethan.swing(InteractionHand.MAIN_HAND, true);
            }
            // Phase 2: a missed overhead is followed by a serpent.
            if (!landed && state.minosPhase >= 2 && target.isAlive()
                    && ethan.getRandom().nextFloat() < 0.5F && spawnSerpent(ethan, target)) {
                playAnim(ethan, EthanAnimPayload.SERPENT_THROW, 10);
            }
            idleFor(state, 22, pace);
        }
    }

    // ------------------------------------------------------------------
    // Serpent throw and its fake TNT projectile
    // ------------------------------------------------------------------

    private static void tickSerpentAction(LivingEntity ethan, LivingEntity target, PrimeState state,
            int difficulty, float pace) {
        state.ticks++;
        if (state.ticks == 1 && spawnSerpent(ethan, target)) {
            playAnim(ethan, EthanAnimPayload.SERPENT_THROW, 10);
        }
        if (state.ticks >= 12) {
            idleFor(state, 26, pace);
        }
    }

    private static boolean spawnSerpent(LivingEntity ethan, LivingEntity target) {
        if (!(ethan.level() instanceof ServerLevel level)) {
            return false;
        }
        // Only one serpent can be active at a time; wait for the current one to explode or vanish.
        if (hasActiveSerpent(ethan)) {
            return false;
        }
        Vec3 eye = ethan.getEyePosition();
        Vec3 dir = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                .subtract(eye).normalize();
        PrimedTnt tnt = new PrimedTnt(level, eye.x + dir.x * 0.8D, eye.y - 0.2D,
                eye.z + dir.z * 0.8D, ethan);
        tnt.setNoGravity(true);
        tnt.setFuse(80);
        tnt.setDeltaMovement(dir.scale(0.5D));
        tnt.hurtMarked = true;
        level.addFreshEntity(tnt);
        SERPENTS.add(new Serpent(tnt, ethan));
        playAt(level, tnt.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F, 1.6F);
        return true;
    }

    private static boolean hasActiveSerpent(LivingEntity owner) {
        for (Serpent serpent : SERPENTS) {
            if (serpent.owner == owner && serpent.tnt != null && !serpent.tnt.isRemoved()) {
                return true;
            }
        }
        return false;
    }

    private static void tickSerpents() {
        if (SERPENTS.isEmpty()) {
            return;
        }
        // Snapshot the list: a serpent explosion can hurt the player and trigger a reset
        // that removes serpents from SERPENTS during this loop.
        for (Serpent serpent : new ArrayList<>(SERPENTS)) {
            PrimedTnt tnt = serpent.tnt;
            if (tnt.isRemoved() || !(tnt.level() instanceof ServerLevel level)) {
                SERPENTS.remove(serpent);
                continue;
            }
            serpent.age++;
            if (serpent.age > serpent.maxAge) {
                if (serpent.reflected) {
                    tnt.discard();
                } else {
                    explodeSerpent(serpent, level);
                }
                SERPENTS.remove(serpent);
                continue;
            }
            // Never let the TNT fuse run out and break blocks on its own.
            tnt.setFuse(80);
            if (serpent.reflected) {
                LivingEntity creator = serpent.owner;
                if (creator == null || !creator.isAlive() || creator.isRemoved()) {
                    tnt.discard();
                    SERPENTS.remove(serpent);
                    continue;
                }
                Vec3 from = tnt.position().add(0.0D, 0.25D, 0.0D);
                Vec3 to = creator.position().add(0.0D, creator.getBbHeight() * 0.5D, 0.0D);
                Vec3 dir = to.subtract(from);
                double gap = dir.length();
                if (gap < 1.7D) {
                    explodeReflectedSerpent(serpent, level);
                    SERPENTS.remove(serpent);
                    continue;
                }
                dir = dir.normalize();
                Vec3 side = new Vec3(-dir.z, 0.0D, dir.x).normalize()
                        .scale(Math.sin(serpent.age * 0.4D) * 0.12D);
                tnt.setDeltaMovement(dir.scale(0.85D).add(side));
                tnt.hasImpulse = true;
                tnt.hurtMarked = true;
                level.sendParticles(PRIME_YELLOW, tnt.getX(), tnt.getY() + 0.4D, tnt.getZ(),
                        3, 0.08D, 0.08D, 0.08D, 0.01D);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tnt.getX(), tnt.getY() + 0.4D,
                        tnt.getZ(), 2, 0.06D, 0.06D, 0.06D, 0.02D);
                continue;
            }
            ServerPlayer target = nearestPlayer(level, tnt.position(), 80.0D);
            if (target == null) {
                if (serpent.age > 120) {
                    tnt.discard();
                    SERPENTS.remove(serpent);
                }
                continue;
            }
            Vec3 from = tnt.position().add(0.0D, 0.25D, 0.0D);
            Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            Vec3 dir = to.subtract(from);
            double gap = dir.length();
            if (gap < 1.35D) {
                explodeSerpent(serpent, level);
                SERPENTS.remove(serpent);
                continue;
            }
            dir = dir.normalize();
            Vec3 side = new Vec3(-dir.z, 0.0D, dir.x).normalize()
                    .scale(Math.sin(serpent.age * 0.35D) * 0.14D);
            tnt.setDeltaMovement(dir.scale(0.58D).add(side));
            tnt.hasImpulse = true;
            tnt.hurtMarked = true;
            level.sendParticles(PRIME_YELLOW, tnt.getX(), tnt.getY() + 0.4D, tnt.getZ(),
                    3, 0.08D, 0.08D, 0.08D, 0.01D);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tnt.getX(), tnt.getY() + 0.4D,
                    tnt.getZ(), 2, 0.06D, 0.06D, 0.06D, 0.02D);
        }
    }

    private static void explodeSerpent(Serpent serpent, ServerLevel level) {
        PrimedTnt tnt = serpent.tnt;
        if (tnt.isRemoved()) {
            return;
        }
        Vec3 center = tnt.position().add(0.0D, 0.3D, 0.0D);
        tnt.discard();
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z,
                2, 0.15D, 0.15D, 0.15D, 0.0D);
        level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z,
                18, 0.5D, 0.5D, 0.5D, 0.08D);
        playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 1.1F, 1.4F);
        LivingEntity owner = serpent.owner;
        DamageSource source = owner != null && owner.isAlive()
                ? level.damageSources().explosion(owner, tnt)
                : level.damageSources().explosion(tnt, tnt);
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, owner)) {
                continue;
            }
            if (player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D)
                    .distanceTo(center) > 2.6D) {
                continue;
            }
            player.invulnerableTime = 0;
            boolean hurt = player.hurt(source, 4.6F);
            if (hurt) {
                Vec3 away = player.position().subtract(center);
                Vec3 flat = new Vec3(away.x, 0.0D, away.z);
                if (flat.lengthSqr() > 1.0E-4D) {
                    flat = flat.normalize();
                    player.knockback(0.35D, -flat.x, -flat.z);
                }
            }
        }
    }

    /**
     * Called from ParryManager when the player swings at a serpent. The serpent is turned around
     * and flies back to Ethan instead of vanishing; it explodes on him for the burst damage.
     */
    public static boolean tryParrySerpent(ServerPlayer player, Vec3 look) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 direction = look.normalize();
        for (Serpent serpent : SERPENTS) {
            PrimedTnt tnt = serpent.tnt;
            if (serpent.reflected || tnt.isRemoved() || tnt.level() != level) {
                continue;
            }
            Vec3 to = tnt.getBoundingBox().getCenter().subtract(eye);
            double gap = to.length();
            if (gap > 5.5D) {
                continue;
            }
            if (gap > 1.0E-4D && to.normalize().dot(direction) < 0.05D) {
                continue;
            }
            LivingEntity owner = serpent.owner;
            if (owner == null || !owner.isAlive() || owner.isRemoved()) {
                continue;
            }
            Vec3 at = tnt.position();
            serpent.reflected = true;
            serpent.parrier = player;
            Vec3 start = eye.add(direction.scale(0.9D)).add(0.0D, -0.25D, 0.0D);
            Vec3 back = owner.position().add(0.0D, owner.getBbHeight() * 0.5D, 0.0D)
                    .subtract(start);
            if (back.lengthSqr() < 1.0E-4D) {
                back = direction;
            }
            tnt.setPos(start.x, start.y, start.z);
            tnt.setDeltaMovement(back.normalize().scale(0.85D));
            tnt.hasImpulse = true;
            tnt.hurtMarked = true;
            tnt.setFuse(80);
            ParryManager.parrySerpentReward(player, at.x, at.y + 0.3D, at.z);
            return true;
        }
        return false;
    }

    private static void explodeReflectedSerpent(Serpent serpent, ServerLevel level) {
        PrimedTnt tnt = serpent.tnt;
        if (tnt.isRemoved()) {
            return;
        }
        Vec3 center = tnt.position().add(0.0D, 0.3D, 0.0D);
        tnt.discard();
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z,
                2, 0.15D, 0.15D, 0.15D, 0.0D);
        level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z,
                18, 0.5D, 0.5D, 0.5D, 0.08D);
        level.sendParticles(PRIME_YELLOW, center.x, center.y, center.z,
                12, 0.35D, 0.35D, 0.35D, 0.04D);
        playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F);
        LivingEntity creator = serpent.owner;
        if (creator != null && creator.isAlive() && !creator.isRemoved()) {
            creator.invulnerableTime = 0;
            ServerPlayer parrier = serpent.parrier;
            DamageSource source = parrier != null && !parrier.isRemoved()
                    ? ModDamage.of(parrier, ModDamage.RIPOSTE)
                    : creator.damageSources().generic();
            creator.hurt(source, 40.0F);
        }
    }

    public static boolean isSerpent(Entity entity) {
        if (!(entity instanceof PrimedTnt)) {
            return false;
        }
        for (Serpent serpent : SERPENTS) {
            if (serpent.tnt == entity) {
                return true;
            }
        }
        return false;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        tickSummons();
        tickSerpents();
    }

    /** Explosives close enough to touch a serpent clear it without hurting anything through it. */
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!BelowlandCompat.primeBossesEnabled() || event.getLevel().isClientSide()
                || SERPENTS.isEmpty()) {
            return;
        }
        Iterator<Entity> affected = event.getAffectedEntities().iterator();
        while (affected.hasNext()) {
            Entity entity = affected.next();
            if (!(entity instanceof PrimedTnt tnt) || !isSerpent(tnt)) {
                continue;
            }
            for (Serpent serpent : new ArrayList<>(SERPENTS)) {
                if (serpent.tnt == tnt) {
                    tnt.discard();
                    SERPENTS.remove(serpent);
                    affected.remove();
                    break;
                }
            }
        }
    }

    public static void clear() {
        for (Summon summon : SUMMONS) {
            if (summon.display != null && !summon.display.isRemoved()) {
                summon.display.discard();
            }
        }
        SUMMONS.clear();
        for (Serpent serpent : SERPENTS) {
            if (serpent.tnt != null && !serpent.tnt.isRemoved()) {
                serpent.tnt.discard();
            }
        }
        SERPENTS.clear();
        for (PrimeState state : STATES.values()) {
            discardDebris(state);
            if (state.ethan != null && state.ethan.level() instanceof ServerLevel level) {
                stopMusic(level, OffhandParry.ETHAN_PRIME_INTRO.get());
                stopMusic(level, OffhandParry.ETHAN_PRIME_FIGHT.get());
            }
        }
        STATES.clear();
        PENDING_RESPAWNS.clear();
    }

    // ------------------------------------------------------------------
    // Fight lock and reset command
    // ------------------------------------------------------------------

    /** True after Ethan Prime has been defeated, until /BelowPrimes reset Ethan is run. */
    public static boolean isFightLocked(ServerLevel level) {
        if (level == null || level.getServer() == null) {
            return false;
        }
        return lockData(level).defeated;
    }

    private static void setFightLocked(ServerLevel level, boolean locked) {
        if (level == null || level.getServer() == null) {
            return;
        }
        PrimeLockData data = lockData(level);
        data.defeated = locked;
        data.setDirty();
    }

    /** True after Pheely Prime has been defeated, until /BelowPrimes reset Pheely is run. */
    public static boolean isPheelyFightLocked(ServerLevel level) {
        if (level == null || level.getServer() == null) {
            return false;
        }
        return lockData(level).pheelyDefeated;
    }

    /** Locks or unlocks Pheely Prime's defeat state. */
    public static void setPheelyFightLocked(ServerLevel level, boolean locked) {
        if (level == null || level.getServer() == null) {
            return;
        }
        PrimeLockData data = lockData(level);
        data.pheelyDefeated = locked;
        data.setDirty();
    }

    private static PrimeLockData lockData(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(LOCK_FACTORY, LOCK_ID);
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        for (String root : new String[] { "belowprimes", "BelowPrimes" }) {
            event.getDispatcher().register(Commands.literal(root)
                    .then(Commands.literal("reset")
                            .then(Commands.argument("target", StringArgumentType.word())
                                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                            new String[] { "Ethan", "Pheely" }, builder))
                                    .executes(context -> resetFight(context.getSource(),
                                            StringArgumentType.getString(context, "target"))))
                            .executes(context -> resetFight(context.getSource(), "Ethan"))));
        }
    }

    private static int resetFight(CommandSourceStack source, String target) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            source.sendFailure(Component.literal(
                    "Belowland Prime bosses are disabled. Turn them on in the Belowland config category first."));
            return 0;
        }
        ServerLevel overworld = source.getServer().overworld();
        PrimeLockData data = lockData(overworld);
        if ("ethan".equalsIgnoreCase(target)) {
            data.defeated = false;
            data.setDirty();
            source.sendSuccess(() -> Component.literal("Ethan Prime can be fought again."), true);
            return 1;
        }
        if ("pheely".equalsIgnoreCase(target)) {
            data.pheelyDefeated = false;
            data.setDirty();
            SisyphusPrime.clear();
            source.sendSuccess(() -> Component.literal("Pheely Prime can be fought again."), true);
            return 1;
        }
        source.sendFailure(Component.literal(
                "Unknown target. Use: /BelowPrimes reset Ethan or /BelowPrimes reset Pheely"));
        return 0;
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    private static LivingEntity findTarget(ServerLevel level, LivingEntity ethan) {
        LivingEntity current = ethan instanceof Mob mob ? mob.getTarget() : null;
        if (current instanceof ServerPlayer player && isValidTarget(player, ethan)
                && player.distanceToSqr(ethan) <= 80.0D * 80.0D) {
            return player;
        }
        ServerPlayer best = null;
        double closest = 80.0D * 80.0D;
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, ethan)) {
                continue;
            }
            double distance = player.distanceToSqr(ethan);
            if (distance < closest) {
                closest = distance;
                best = player;
            }
        }
        if (best != null && ethan instanceof Mob mob) {
            mob.setTarget(best);
        }
        return best;
    }

    private static ServerPlayer nearestPlayer(ServerLevel level, Vec3 from, double range) {
        ServerPlayer best = null;
        double closest = range * range;
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, null)) {
                continue;
            }
            double distance = player.position().distanceToSqr(from);
            if (distance < closest) {
                closest = distance;
                best = player;
            }
        }
        return best;
    }

    private static boolean isValidTarget(Player player, LivingEntity ethan) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && (ethan == null || player.level() == ethan.level());
    }

    private static int difficultyLevel(ServerLevel level) {
        if (level.getLevelData().isHardcore()) {
            return 3; // Ultrakill Must Die
        }
        return switch (level.getDifficulty()) {
            case PEACEFUL, EASY -> 0; // Harmless
            case NORMAL -> 1;         // Standard
            case HARD -> 2;           // Violent
        };
    }

    private static void announce(LivingEntity ethan, String line) {
        announce(ethan, line, null);
    }

    private static void announce(LivingEntity ethan, String line, ServerPlayer extra) {
        if (!(ethan.level() instanceof ServerLevel level)) {
            return;
        }
        Component message = Component.literal("<" + ethan.getDisplayName().getString() + "> " + line);
        for (ServerPlayer player : level.players()) {
            if (player == extra || player.distanceToSqr(ethan) <= 100.0D * 100.0D) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static void lookAt(LivingEntity ethan, LivingEntity target) {
        cacheFields(ethan);
        Vec3 eye = ethan.getEyePosition();
        Vec3 aim = target.getEyePosition();
        double dx = aim.x - eye.x;
        double dy = aim.y - eye.y;
        double dz = aim.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horizontal) * (180.0D / Math.PI)));
        pitch = Mth.clamp(pitch, -88.0F, 88.0F);
        yaw = Mth.wrapDegrees(yaw);
        if (wantYawField != null) {
            try {
                wantYawField.setFloat(ethan, yaw);
            } catch (Throwable ignored) {
            }
        }
        if (wantPitchField != null) {
            try {
                wantPitchField.setFloat(ethan, pitch);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void cacheFields(LivingEntity ethan) {
        if (fieldsLookedUp) {
            return;
        }
        fieldsLookedUp = true;
        wantYawField = findField(ethan.getClass(), "wantYaw");
        wantPitchField = findField(ethan.getClass(), "wantPitch");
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

    private static boolean strike(LivingEntity ethan, LivingEntity target, float damage,
            double knockback, double knockUp) {
        if (target == null || !target.isAlive() || target.isInvulnerable()) {
            return false;
        }
        target.invulnerableTime = 0;
        boolean hurt = target.hurt(ethan.damageSources().mobAttack(ethan), damage);
        if (hurt) {
            Vec3 away = target.position().subtract(ethan.position());
            if (away.lengthSqr() > 1.0E-4D) {
                away = new Vec3(away.x, 0.0D, away.z).normalize();
                target.knockback(knockback, -away.x, -away.z);
            }
            if (knockUp > 0.0D) {
                Vec3 dm = target.getDeltaMovement();
                push(target, new Vec3(dm.x * 0.25D, knockUp, dm.z * 0.25D));
            }
        }
        return hurt;
    }

    private static void push(LivingEntity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hasImpulse = true;
        target.hurtMarked = true;
        if (target instanceof ServerPlayer player) {
            player.connection.send(new ClientboundSetEntityMotionPacket((Entity) player));
        }
    }

    private static Set<UUID> explosionArea(ServerLevel level, LivingEntity ethan, Vec3 center,
            double radius, float damage, LivingEntity skip) {
        Set<UUID> caught = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, ethan) || player == skip) {
                continue;
            }
            Vec3 pc = player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
            if (pc.distanceTo(center) > radius) {
                continue;
            }
            caught.add(player.getUUID());
            player.invulnerableTime = 0;
            boolean hurt = player.hurt(ethan.damageSources().explosion(ethan, ethan), damage);
            if (hurt) {
                Vec3 away = new Vec3(player.getX() - center.x, 0.0D, player.getZ() - center.z);
                if (away.lengthSqr() > 1.0E-4D) {
                    away = away.normalize();
                    player.knockback(0.55D, -away.x, -away.z);
                }
            }
        }
        return caught;
    }

    private static void shockwave(ServerLevel level, LivingEntity ethan, Vec3 center,
            double radius, float damage, Set<UUID> skip) {
        for (int i = 0; i < 36; i++) {
            double angle = i / 36.0D * Math.PI * 2.0D;
            double r = radius * 0.55D;
            level.sendParticles(ParticleTypes.CLOUD,
                    center.x + Math.cos(angle) * r, center.y + 0.15D,
                    center.z + Math.sin(angle) * r, 2, 0.12D, 0.04D, 0.12D, 0.02D);
            level.sendParticles(PRIME_YELLOW,
                    center.x + Math.cos(angle) * r, center.y + 0.2D,
                    center.z + Math.sin(angle) * r, 1, 0.05D, 0.02D, 0.05D, 0.0D);
        }
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, ethan) || skip.contains(player.getUUID())) {
                continue;
            }
            double dx = player.getX() - center.x;
            double dz = player.getZ() - center.z;
            if (dx * dx + dz * dz > radius * radius) {
                continue;
            }
            // Jumping over the wave avoids it.
            if (player.getY() > center.y + 1.0D || player.getY() < center.y - 2.5D) {
                continue;
            }
            player.invulnerableTime = 0;
            boolean hurt = player.hurt(ethan.damageSources().explosion(ethan, ethan), damage);
            if (hurt) {
                Vec3 away = new Vec3(dx, 0.0D, dz);
                if (away.lengthSqr() > 1.0E-4D) {
                    away = away.normalize();
                    player.knockback(0.4D, -away.x, -away.z);
                }
            }
        }
    }

    private static void explosionFx(ServerLevel level, Vec3 center, float power) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z,
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z,
                Math.max(2, (int) (power * 2.0F)), power * 0.35D, 0.15D, power * 0.35D, 0.0D);
        level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z,
                24, power * 0.35D, 0.2D, power * 0.35D, 0.08D);
        level.sendParticles(PRIME_YELLOW, center.x, center.y, center.z,
                14, power * 0.3D, 0.25D, power * 0.3D, 0.04D);
    }

    private static void playAnim(LivingEntity ethan, int anim, int durationTicks) {
        if (ethan.level().isClientSide) {
            return;
        }
        PacketDistributor.sendToPlayersTrackingEntity(ethan,
                new EthanAnimPayload(ethan.getId(), anim, durationTicks));
    }

    private static void play(LivingEntity ethan, net.minecraft.sounds.SoundEvent sound,
            float volume, float pitch) {
        if (ethan.level() instanceof ServerLevel level) {
            playAt(level, ethan.position(), sound, volume, pitch);
        }
    }

    /** Plays one of Ethan Prime's voice lines from his head. */
    private static void playVoice(LivingEntity ethan, SoundEvent sound, float volume) {
        if (ethan.level() instanceof ServerLevel level) {
            level.playSound(null, ethan.getX(), ethan.getEyeY(), ethan.getZ(), sound,
                    SoundSource.HOSTILE, volume, 1.0F);
        }
    }

    private static void playAt(ServerLevel level, Vec3 pos,
            net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    private static void faceTarget(LivingEntity ethan, LivingEntity target) {
        lookAt(ethan, target);
    }

    private static void restoreParryStamina(PrimeState state, int difficulty) {
        int max = maxStamina(state, difficulty);
        if (max != Integer.MAX_VALUE) {
            state.stamina = Math.min(max, state.stamina + 5);
        }
    }

    private static int maxStamina(PrimeState state, int difficulty) {
        if (state.minosPhase >= 2) {
            if (difficulty >= 2) {
                return Integer.MAX_VALUE; // Violent and Ultrakill Must Die: infinite stamina
            }
            if (difficulty == 0) {
                return STAMINA_PHASE_ONE; // Harmless does not gain extra stamina
            }
            return STAMINA_PHASE_TWO;
        }
        if (difficulty >= 3) {
            return STAMINA_UMD_ONE;
        }
        if (difficulty == 2) {
            return STAMINA_VIOLENT_ONE;
        }
        return STAMINA_PHASE_ONE;
    }

    private static int attackCost(Action action) {
        return switch (action) {
            case BOXING, DROPKICK -> 2;
            case KICK -> 3;
            case DIVE, SLAM, UPPERCUT, OVERHEAD -> 1;
            default -> 0;
        };
    }

    private static boolean canAfford(PrimeState state, Action action, int difficulty) {
        if (maxStamina(state, difficulty) == Integer.MAX_VALUE) {
            return true;
        }
        return state.stamina >= attackCost(action);
    }

    private static Action fallbackAffordable(PrimeState state, double distance, int difficulty) {
        Action[] order = distance > 14.0D
                ? new Action[] { Action.SERPENT, Action.DIVE, Action.SLAM }
                : distance > 6.0D
                        ? new Action[] { Action.SERPENT, Action.DIVE, Action.SLAM, Action.KICK }
                        : new Action[] { Action.SERPENT, Action.SLAM, Action.OVERHEAD,
                                Action.DIVE, Action.BOXING, Action.KICK };
        for (Action option : order) {
            if (canAfford(state, option, difficulty)) {
                return option;
            }
        }
        return null;
    }

    private static double walkSpeed(PrimeState state) {
        return state.minosPhase >= 2 ? 0.23D : 0.14D;
    }

    /** Walks at the player on the ground while waiting for the next attack to be ready. */
    private static void walkToward(LivingEntity ethan, LivingEntity target, double speed) {
        double dx = target.getX() - ethan.getX();
        double dz = target.getZ() - ethan.getZ();
        double gap = Math.sqrt(dx * dx + dz * dz);
        if (gap <= 2.6D || speed <= 0.0D) {
            return;
        }
        double step = Math.min(speed, gap - 2.2D);
        moveDelta(ethan, new Vec3(dx / gap * step, 0.0D, dz / gap * step));
    }

    /** Top of the first solid block below a point, or NaN when there is none within 64 blocks. */
    private static double findGroundY(ServerLevel level, double x, double fromY, double z,
            Entity ignore) {
        BlockHitResult hit = level.clip(new ClipContext(new Vec3(x, fromY, z),
                new Vec3(x, fromY - 64.0D, z), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, ignore));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : Double.NaN;
    }

    /** True only when the entity's feet are actually resting on a solid ground block. */
    private static boolean touchesGround(ServerLevel level, LivingEntity ethan) {
        double probe = ethan.getY() - 0.06D;
        AABB box = ethan.getBoundingBox();
        double midX = (box.minX + box.maxX) * 0.5D;
        double midZ = (box.minZ + box.maxZ) * 0.5D;
        double[] xs = { midX, box.minX + 0.05D, box.maxX - 0.05D };
        double[] zs = { midZ, box.minZ + 0.05D, box.maxZ - 0.05D };
        for (double px : xs) {
            for (double pz : zs) {
                BlockPos pos = BlockPos.containing(px, probe, pz);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void spawnPhaseTwoAura(ServerLevel level, LivingEntity ethan) {
        double x = ethan.getX() + (level.random.nextDouble() - 0.5D) * 0.9D;
        double y = ethan.getY() + level.random.nextDouble() * 2.0D;
        double z = ethan.getZ() + (level.random.nextDouble() - 0.5D) * 0.9D;
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 1, 0.0D, 0.02D, 0.0D, 0.005D);
        if (level.random.nextBoolean()) {
            level.sendParticles(PRIME_BLUE, x, y, z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
    }

    private static void applyBlueTeam(ServerLevel level, Entity entity) {
        Scoreboard scoreboard = level.getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(SPAWN_TEAM);
        if (team == null) {
            team = scoreboard.addPlayerTeam(SPAWN_TEAM);
        }
        team.setColor(ChatFormatting.BLUE);
        scoreboard.addPlayerToTeam(entity.getStringUUID(), team);
    }

    private static void removeFromBlueTeam(ServerLevel level, Entity entity) {
        Scoreboard scoreboard = level.getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(SPAWN_TEAM);
        String name = entity.getStringUUID();
        if (team != null && scoreboard.getPlayersTeam(name) == team) {
            scoreboard.removePlayerFromTeam(name, team);
        }
    }

    private static void playMusic(ServerLevel level, LivingEntity ethan, SoundEvent sound) {
        broadcastMusic(level, true, sound);
    }

    private static void stopMusic(ServerLevel level, SoundEvent sound) {
        broadcastMusic(level, false, sound);
    }

    private static void broadcastMusic(ServerLevel level, boolean play, SoundEvent sound) {
        com.nethermaysquake.net.EthanMusicPayload payload =
                new com.nethermaysquake.net.EthanMusicPayload(play, isIntroSound(sound), false);
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private static boolean isIntroSound(SoundEvent sound) {
        return sound == OffhandParry.ETHAN_PRIME_INTRO.get();
    }

    private static void moveToward(LivingEntity ethan, Vec3 target, double speed) {
        Vec3 delta = target.subtract(ethan.position());
        double length = delta.length();
        if (length < 1.0E-4D || speed <= 0.0D) {
            return;
        }
        if (length <= speed) {
            moveDelta(ethan, delta);
        } else {
            moveDelta(ethan, delta.scale(speed / length));
        }
    }

    private static void moveDelta(LivingEntity entity, Vec3 delta) {
        if (delta.lengthSqr() < 1.0E-8D) {
            return;
        }
        AABB box = entity.getBoundingBox();
        if (entity.level().noCollision(entity, box.move(delta))) {
            entity.setPos(entity.getX() + delta.x, entity.getY() + delta.y, entity.getZ() + delta.z);
            return;
        }
        // Slide along the axes that are clear.
        if (Math.abs(delta.x) > 1.0E-5D
                && entity.level().noCollision(entity, box.move(delta.x, 0.0D, 0.0D))) {
            entity.setPos(entity.getX() + delta.x, entity.getY(), entity.getZ());
            box = entity.getBoundingBox();
        }
        if (Math.abs(delta.z) > 1.0E-5D
                && entity.level().noCollision(entity, box.move(0.0D, 0.0D, delta.z))) {
            entity.setPos(entity.getX(), entity.getY(), entity.getZ() + delta.z);
            box = entity.getBoundingBox();
        }
        if (Math.abs(delta.y) > 1.0E-5D
                && entity.level().noCollision(entity, box.move(0.0D, delta.y, 0.0D))) {
            entity.setPos(entity.getX(), entity.getY() + delta.y, entity.getZ());
            return;
        }
        // Walking into a one-block step: hop up onto it instead of grinding to a halt.
        if (delta.y >= 0.0D && (Math.abs(delta.x) > 1.0E-5D || Math.abs(delta.z) > 1.0E-5D)) {
            AABB raised = entity.getBoundingBox().move(delta.x, 1.0D, delta.z);
            if (entity.level().noCollision(entity, raised)) {
                entity.setPos(entity.getX() + delta.x, entity.getY() + 1.0D,
                        entity.getZ() + delta.z);
            }
        }
    }

    private static boolean safeTeleport(LivingEntity ethan, double x, double y, double z) {
        AABB box = ethan.getBoundingBox();
        Vec3 delta = new Vec3(x - ethan.getX(), y - ethan.getY(), z - ethan.getZ());
        if (!ethan.level().noCollision(ethan, box.move(delta))) {
            return false;
        }
        ethan.teleportTo(x, y, z);
        ethan.setNoGravity(true);
        ethan.resetFallDistance();
        zeroMotion(ethan);
        return true;
    }

    private static void zeroMotion(LivingEntity ethan) {
        ethan.setDeltaMovement(Vec3.ZERO);
    }

    private enum Action {
        IDLE,
        BOXING,
        KICK,
        DROPKICK,
        DIVE,
        SLAM,
        UPPERCUT,
        OVERHEAD,
        SERPENT
    }

    private static final class PrimeState {
        private LivingEntity ethan;
        private Action action = Action.IDLE;
        private int ticks;
        private int timer = 10;
        private int hits;
        private int openTicks;
        private Vec3 point;
        private double groundY;
        private boolean intro;
        private int introTicks;
        private int nextIntroLine;
        private boolean transitioning;
        private int transitionTicks;
        private boolean outro;
        private int outroTicks;
        private int nextOutroLine;
        private final List<ItemStack> outroArmor = new ArrayList<>();
        private final List<Debris> debris = new ArrayList<>();
        private int minosPhase = 1;
        private int stamina = STAMINA_PHASE_ONE;
        private int regenTicks = STAMINA_REGEN_TICKS;
        private int recoverTicks;
        private int hurtVoiceCooldown;
        private boolean lastWasSerpent;
        private long fightMusicStart = -1L;
    }

    private static final class Summon {
        private final ServerLevel level;
        private final Display.BlockDisplay display;
        private final double x;
        private final double groundY;
        private final double z;
        private final UUID summoner;
        private int ticks;

        private Summon(ServerLevel level, Display.BlockDisplay display, double x, double groundY,
                double z, UUID summoner) {
            this.level = level;
            this.display = display;
            this.x = x;
            this.groundY = groundY;
            this.z = z;
            this.summoner = summoner;
        }
    }

    private static final class Debris {
        private final Display.ItemDisplay display;
        private final double vx;
        private final double vy;
        private final double vz;

        private Debris(Display.ItemDisplay display, double vx, double vy, double vz) {
            this.display = display;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
        }
    }

    private static final class PrimeLockData extends SavedData {
        private boolean defeated;
        private boolean pheelyDefeated;

        private PrimeLockData() {
        }

        private PrimeLockData(CompoundTag tag) {
            this.defeated = tag.getBoolean("Defeated");
            this.pheelyDefeated = tag.getBoolean("PheelyDefeated");
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("Defeated", defeated);
            tag.putBoolean("PheelyDefeated", pheelyDefeated);
            return tag;
        }
    }

    private record PendingRespawn(ServerLevel level, UUID ethan, UUID player) {
    }

    private static final class Serpent {
        private final PrimedTnt tnt;
        private final LivingEntity owner;
        private final int maxAge = 200;
        private int age;
        private boolean reflected;
        private ServerPlayer parrier;

        private Serpent(PrimedTnt tnt, LivingEntity owner) {
            this.tnt = tnt;
            this.owner = owner;
        }
    }
}
