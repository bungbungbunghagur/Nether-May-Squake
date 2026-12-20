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

import com.nethermaysquake.net.EthanMusicPayload;
import com.offhandparry.OffhandParry;
import com.offhandparry.parry.ModDamage;
import com.offhandparry.parry.ParryManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import org.joml.Vector3f;

/**
 * Belowland's Pheely, turned into Pheely Prime. His random cave spawns are removed and he can
 * only be summoned through the iron-bar prison: a 3x3 ring of three-high iron bars around a gold
 * block, covered by oak slabs with the middle left open.
 */
public final class SisyphusPrime {
    private static final String PHEELY_ID = "com.lock.belowland.entity.PheelyEntity";
    /** Ticks between the gold block being placed and the spawn (1 second). */
    private static final int SUMMON_DELAY_TICKS = 20;
    private static final float MAX_HEALTH = 2050.0F;
    /** The prison line takes about 4.9 seconds before the cage bursts and the intro starts. */
    private static final int PRISON_LINE_TICKS = 100;
    /** The intro song and spoken track both run 40.52 seconds (811 ticks). */
    private static final int INTRO_TICKS = 811;
    private static final int[] INTRO_LINE_TICKS = {
            29, 64, 162, 236, 348, 432, 472, 520, 657, 727, 777, 787
    };
    private static final String[] INTRO_LINES = {
            "A visitor...",
            "Mmmm... Indeed. I have slept long enough.",
            "The kingdom of Aether has long since forgotten my name,",
            "and I am EAGER to make them remember.",
            "However, the blood of Ethan stains your hands,",
            "and I must admit,",
            "I'm curious about your skills, Weapon.",
            "And so, before I tear down the cities, and crush the armies of Aether...",
            "you, shall do as an appetizer.",
            "Come forth, child of man,",
            "and",
            "DIE"
    };
    /** Outro captions matched to the spoken outro track (18.78 seconds). */
    private static final int[] OUTRO_LINE_TICKS = { 0, 32, 127, 195, 242 };
    private static final String[] OUTRO_LINES = {
            "Ahh...",
            "so concludes the life and times of King Pheely.",
            "A fitting end to an existence defined by futile struggle,",
            "doomed from the very start...",
            "And I don't regret a SECOND of it!"
    };
    private static final int OUTRO_VOCAL_TICKS = 376;
    private static final int OUTRO_LAUGH_TICKS = 205;
    private static final int OUTRO_TOTAL_TICKS = OUTRO_VOCAL_TICKS + OUTRO_LAUGH_TICKS;
    private static final int PHASE_TRANSITION_TICKS = 60;
    private static final long FIGHT_MUSIC_TICKS = 6898L;
    private static final int STAMINA_PHASE_ONE = 8;
    private static final int STAMINA_PHASE_TWO = 14;
    private static final int STAMINA_REGEN_TICKS = 14;

    // ULTRAKILL hits are scaled down like Ethan Prime's, so one combo cannot delete a full player.
    private static final float HIT_30 = 2.8F;
    private static final float HIT_25 = 2.4F;
    private static final float HIT_23 = 2.2F;
    private static final float HIT_50 = 5.5F;
    private static final float HIT_33 = 3.5F;

    private static final String SPAWN_TEAM = "pheelyprime";
    private static final DustParticleOptions PRIME_YELLOW =
            new DustParticleOptions(new Vector3f(1.0F, 0.86F, 0.18F), 1.0F);
    private static final DustParticleOptions PRIME_BLUE =
            new DustParticleOptions(new Vector3f(0.3F, 0.55F, 1.0F), 1.2F);

    private static final int[][] RING = {
            { -1, -1 }, { 0, -1 }, { 1, -1 },
            { -1, 0 }, { 1, 0 },
            { -1, 1 }, { 0, 1 }, { 1, 1 }
    };
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Set<UUID> OUR_SPAWNS = new HashSet<>();
    private static final List<PendingRespawn> PENDING_RESPAWNS = new ArrayList<>();

    private static Field dataModeField;
    private static Field dataPhaseField;
    private static boolean dataFieldsChecked;
    private static Method playActionMethod;
    private static boolean playActionChecked;

    private SisyphusPrime() {
    }

    /** True for Belowland's Pheely entity. */
    public static boolean isPheely(Entity entity) {
        return entity != null && PHEELY_ID.equals(entity.getClass().getName());
    }

    /** True when this Pheely is created by the prison summon. */
    public static boolean isOurSpawn(Entity entity) {
        return entity != null && OUR_SPAWNS.contains(entity.getUUID());
    }

    /** True when this Pheely is the active Pheely Prime boss. */
    public static boolean isBoss(Entity entity) {
        return isPheely(entity) && STATES.containsKey(entity.getUUID());
    }

    /** True when this Pheely carries Pheely Prime's display name (works on the client too). */
    public static boolean isNamedPrime(Entity entity) {
        if (!isPheely(entity)) {
            return false;
        }
        Component name = entity.getCustomName();
        return name != null && "Pheely Prime".equals(name.getString());
    }

    /** True while the current hit is one that cannot be parried (uppercut, overhead chop). */
    public static boolean isMeleeLocked(Entity entity) {
        if (!BelowlandCompat.primeBossesEnabled() || !isPheely(entity)) {
            return false;
        }
        State state = STATES.get(entity.getUUID());
        return state != null && state.parryLocked;
    }

    // ------------------------------------------------------------------
    // Summoning prison
    // ------------------------------------------------------------------

    /** Checks the prison around a gold block at {@code center}. */
    public static boolean isPrison(ServerLevel level, BlockPos center) {
        if (!level.getBlockState(center).is(Blocks.GOLD_BLOCK)) {
            return false;
        }
        // The middle column must be open so Pheely Prime can stand above the gold block.
        if (!level.getBlockState(center.above()).isAir()
                || !level.getBlockState(center.above(2)).isAir()) {
            return false;
        }
        // The roof has a hole in the middle.
        if (!level.getBlockState(center.above(3)).isAir()) {
            return false;
        }
        for (int[] offset : RING) {
            BlockPos column = center.offset(offset[0], 0, offset[1]);
            for (int y = 0; y < 3; y++) {
                if (!level.getBlockState(column.above(y)).is(Blocks.IRON_BARS)) {
                    return false;
                }
            }
            BlockState roof = level.getBlockState(column.above(3));
            if (!roof.is(Blocks.OAK_SLAB)) {
                return false;
            }
        }
        return true;
    }

    /** Called when any block is placed; starts the summon if the gold block completes a prison. */
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!BelowlandCompat.primeBossesEnabled() || event.getLevel().isClientSide()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!event.getPlacedBlock().is(Blocks.GOLD_BLOCK)) {
            return;
        }
        BlockPos center = event.getPos();
        if (!isPrison(level, center)) {
            return;
        }
        ServerPlayer player = event.getEntity() instanceof ServerPlayer sp ? sp : null;
        tryStart(level, center, player);
    }

    private static void tryStart(ServerLevel level, BlockPos center, ServerPlayer player) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        if (!EthanPrime.isFightLocked(level)) {
            if (player != null) {
                player.sendSystemMessage(Component.literal(
                        "Ethan Prime must be defeated before Pheely Prime can be summoned."));
            }
            return;
        }
        if (EthanPrime.isPheelyFightLocked(level)) {
            if (player != null) {
                player.sendSystemMessage(Component.literal(
                        "Pheely Prime has already been defeated. Use /BelowPrimes reset Pheely to fight him again."));
            }
            return;
        }
        for (State state : STATES.values()) {
            if (state.level == level && state.entity != null && state.entity.isAlive()) {
                if (player != null) {
                    player.sendSystemMessage(Component.literal(
                            "Pheely Prime has already been summoned."));
                }
                return;
            }
        }
        for (Pending pending : PENDING) {
            if (pending.level == level && pending.center.equals(center)) {
                return;
            }
        }
        PENDING.add(new Pending(level, center, player != null ? player.getUUID() : null));
    }

    private static void spawn(ServerLevel level, BlockPos center, UUID summoner) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("belowland", "pheely"));
        if (type == null) {
            return;
        }
        Entity created = type.create(level);
        if (!(created instanceof Mob mob)) {
            if (created != null) {
                created.discard();
            }
            return;
        }
        ServerPlayer player = summoner != null
                ? level.getServer().getPlayerList().getPlayer(summoner)
                : null;
        double x = center.getX() + 0.5D;
        double y = center.getY() + 1.0D;
        double z = center.getZ() + 0.5D;
        float yaw = 0.0F;
        if (player != null) {
            yaw = (float) (Math.toDegrees(Math.atan2(player.getZ() - z, player.getX() - x)) - 90.0D);
        }
        mob.moveTo(x, y, z, yaw, 0.0F);
        mob.setCustomName(Component.literal("Pheely Prime"));
        mob.setCustomNameVisible(true);
        mob.setPersistenceRequired();
        // Suppress Belowland's old "Pheely has joined the game" message.
        try {
            java.lang.reflect.Field announced = mob.getClass().getDeclaredField("announced");
            announced.setAccessible(true);
            announced.setBoolean(mob, true);
        } catch (Throwable ignored) {
        }
        OUR_SPAWNS.add(mob.getUUID());
        State state = new State(level, mob, center);
        STATES.put(mob.getUUID(), state);
        if (!level.addFreshEntity(mob)) {
            OUR_SPAWNS.remove(mob.getUUID());
            STATES.remove(mob.getUUID());
            return;
        }
        startPrisonLine(state, player);
    }

    private static void startPrisonLine(State state, ServerPlayer player) {
        Mob mob = state.entity;
        setupBoss(state);
        state.minosPhase = 1;
        state.stage = Stage.PRISON_LINE;
        state.stageTicks = 0;
        state.nextIntroLine = 0;
        state.nextOutroLine = 0;
        mob.setInvulnerable(true);
        mob.setNoGravity(true);
        equipArmor(mob, false);
        mob.setHealth(MAX_HEALTH);
        if (player != null) {
            face(mob, player);
        }
        playVoice(mob, OffhandParry.PHEELY_PRIME_THIS_PRISON.get(), 2.0F);
        announce(mob, "This prison to hold, me?");
    }

    /** Starts the real intro after the prison cage bursts. */
    private static void startIntro(State state) {
        Mob mob = state.entity;
        state.stage = Stage.INTRO;
        state.stageTicks = 0;
        state.nextIntroLine = 0;
        mob.setInvulnerable(true);
        mob.setNoGravity(true);
        zeroMotion(mob);
        broadcastMusic(state.level, true, true);
    }

    private static void explodePrison(State state) {
        ServerLevel level = state.level;
        BlockPos center = state.prisonCenter;
        // Blow the cage apart: the eight bar columns, the slab roof and the gold block.
        for (int[] offset : RING) {
            BlockPos column = center.offset(offset[0], 0, offset[1]);
            for (int y = 0; y <= 3; y++) {
                BlockPos pos = column.above(y);
                BlockState block = level.getBlockState(pos);
                if (block.is(Blocks.IRON_BARS) || block.is(Blocks.OAK_SLAB)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        if (level.getBlockState(center).is(Blocks.GOLD_BLOCK)) {
            level.setBlock(center, Blocks.AIR.defaultBlockState(), 3);
        }
        Vec3 at = Vec3.atCenterOf(center);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1.0D, at.z,
                3, 1.2D, 1.5D, 1.2D, 0.0D);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1.0D, at.z,
                12, 1.4D, 1.4D, 1.4D, 0.0D);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.0D, at.z,
                40, 1.6D, 1.6D, 1.6D, 0.15D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0D, at.z,
                30, 1.5D, 1.5D, 1.5D, 0.08D);
        playAt(level, at.add(0.0D, 1.0D, 0.0D), SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.8F);
        playAt(level, at.add(0.0D, 1.0D, 0.0D), SoundEvents.GLASS_BREAK, 2.0F, 0.7F);
        playAt(level, at.add(0.0D, 1.0D, 0.0D), SoundEvents.IRON_GOLEM_DAMAGE, 2.0F, 0.6F);
    }

    // ------------------------------------------------------------------
    // Events
    // ------------------------------------------------------------------

    public static void onServerTick(ServerTickEvent.Post event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            PENDING.clear();
            return;
        }
        if (!PENDING.isEmpty()) {
            Iterator<Pending> iterator = PENDING.iterator();
            while (iterator.hasNext()) {
                Pending pending = iterator.next();
                if (--pending.ticks > 0) {
                    continue;
                }
                iterator.remove();
                if (isPrison(pending.level, pending.center)) {
                    spawn(pending.level, pending.center, pending.summoner);
                }
            }
        }
    }

    /**
     * Stops natural cave spawns and blocks any other Pheely from existing until Ethan Prime has
     * been defeated. The prison summon is allowed through.
     */
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()
                || !BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        Entity entity = event.getEntity();
        if (!isPheely(entity)) {
            return;
        }
        if (isOurSpawn(entity)) {
            return;
        }
        // Only the prison summon is allowed; natural cave spawns and /summon are blocked.
        event.setCanceled(true);
    }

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
        }
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide || !isPheely(entity)) {
            return;
        }
        State state = STATES.get(entity.getUUID());
        if (state == null) {
            return;
        }
        if (state.stage != Stage.FIGHT || !ModDamage.isArmDamage(event.getSource())) {
            event.setCanceled(true);
        }
    }

    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide || !isPheely(entity)) {
            return;
        }
        if (entity.getHealth() > 0.0F) {
            return;
        }
        State state = STATES.get(entity.getUUID());
        if (state == null || state.stage != Stage.FIGHT
                || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        entity.setHealth(1.0F);
        handleLethal(level, entity, state);
    }

    /** Called from the Pheely mixin's die hook. Stops Belowland's own phase shift. */
    public static boolean onBelowlandDie(LivingEntity entity, DamageSource source) {
        if (!BelowlandCompat.primeBossesEnabled() || entity == null || !isPheely(entity)) {
            return false;
        }
        State state = STATES.get(entity.getUUID());
        if (state == null) {
            return false;
        }
        if (state.stage == Stage.FIGHT && entity.getHealth() <= 0.0F
                && entity.level() instanceof ServerLevel level) {
            entity.setHealth(1.0F);
            handleLethal(level, entity, state);
        }
        return true;
    }

    private static void handleLethal(ServerLevel level, LivingEntity entity, State state) {
        if (state.minosPhase == 1) {
            beginPhaseTransition(state);
        } else {
            beginOutro(state);
        }
    }

    private static void onPlayerDied(ServerPlayer player) {
        for (State state : STATES.values()) {
            Mob mob = state.entity;
            if (mob == null || !mob.isAlive() || mob.level() != player.level()) {
                continue;
            }
            if (state.stage != Stage.FIGHT) {
                continue;
            }
            resetToPhaseOne(state);
            PENDING_RESPAWNS.removeIf(p -> p.player.equals(player.getUUID()));
            PENDING_RESPAWNS.add(new PendingRespawn(state.level, mob.getUUID(), player.getUUID()));
        }
    }

    /** Plays "Keep them coming!" after the player respawns and restarts the fight song. */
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
            Entity found = pending.level.getEntity(pending.boss);
            if (!(found instanceof LivingEntity boss) || !boss.isAlive() || !isPheely(boss)) {
                continue;
            }
            State state = STATES.get(boss.getUUID());
            if (state == null || state.stage != Stage.FIGHT) {
                continue;
            }
            playVoice(boss, OffhandParry.PHEELY_VOICE_KEEP_THEM_COMING.get(), 2.0F);
            announce(boss, "Keep them coming!", player);
            broadcastMusic(state.level, false, false);
            broadcastMusic(state.level, true, false);
            state.fightMusicStart = state.level.getGameTime();
        }
    }

    /** Runs one tick of the Pheely Prime controller. Called from the brain mixin. */
    public static void tick(LivingEntity entity) {
        if (!BelowlandCompat.primeBossesEnabled() || !(entity instanceof Mob mob)
                || !isPheely(mob) || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        State state = STATES.get(mob.getUUID());
        if (state == null) {
            return;
        }
        if (!mob.isAlive()) {
            removeState(state, false);
            return;
        }
        ensureBoss(state);
        switch (state.stage) {
            case PRISON_LINE -> tickPrisonLine(state);
            case INTRO -> tickIntro(state);
            case TRANSITION -> tickTransition(state);
            case OUTRO -> tickOutro(state);
            case FIGHT -> tickFight(state);
        }
        zeroMotion(mob);
    }

    // ------------------------------------------------------------------
    // Stage ticks
    // ------------------------------------------------------------------

    private static void tickPrisonLine(State state) {
        Mob mob = state.entity;
        zeroMotion(mob);
        LivingEntity target = findTarget(state.level, mob);
        if (target != null) {
            face(mob, target);
        }
        state.stageTicks++;
        if (state.stageTicks >= PRISON_LINE_TICKS) {
            explodePrison(state);
            startIntro(state);
        }
    }

    private static void tickIntro(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        zeroMotion(mob);
        LivingEntity target = findTarget(level, mob);
        if (target != null) {
            face(mob, target);
        }
        state.stageTicks++;
        while (state.nextIntroLine < INTRO_LINES.length
                && state.stageTicks >= INTRO_LINE_TICKS[state.nextIntroLine]) {
            announce(mob, INTRO_LINES[state.nextIntroLine]);
            state.nextIntroLine++;
        }
        if (state.stageTicks >= INTRO_TICKS) {
            state.stage = Stage.FIGHT;
            state.stageTicks = 0;
            mob.setInvulnerable(false);
            broadcastMusic(level, false, true);
            broadcastMusic(level, true, false);
            state.fightMusicStart = level.getGameTime();
            state.action = Action.IDLE;
            state.ticks = 0;
            state.timer = 20;
            state.minosPhase = 1;
            state.stamina = maxStamina(state);
            state.regenTicks = STAMINA_REGEN_TICKS;
            state.attackCount = 0;
            state.openTicks = 0;
            state.stunTicks = 0;
            state.recoverTicks = 0;
        }
    }

    private static void beginPhaseTransition(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        state.stage = Stage.TRANSITION;
        state.stageTicks = 0;
        state.action = Action.IDLE;
        state.ticks = 0;
        state.hits = 0;
        state.openTicks = 0;
        state.stunTicks = 0;
        state.recoverTicks = 0;
        state.point = null;
        state.parryLocked = false;
        state.transitionEquipped = false;
        mob.setHealth(1.0F);
        mob.setNoGravity(true);
        mob.setInvulnerable(true);
        zeroMotion(mob);
        playVoice(mob, OffhandParry.PHEELY_VOICE_YES_THAT_SIT.get(), 2.0F);
        announce(mob, "Yes, that's it!");
        playAction(mob, "phase2");
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                30, 0.4D, 0.8D, 0.4D, 0.04D);
        level.sendParticles(PRIME_YELLOW, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                24, 0.4D, 0.8D, 0.4D, 0.04D);
        playAt(level, mob.position().add(0.0D, 1.0D, 0.0D),
                SoundEvents.BLAZE_SHOOT, 1.2F, 0.7F);
    }

    private static void tickTransition(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        zeroMotion(mob);
        state.stageTicks++;
        if (state.stageTicks == 20 && !state.transitionEquipped) {
            state.transitionEquipped = true;
            equipArmor(mob, true);
            level.sendParticles(PRIME_YELLOW, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                    28, 0.5D, 0.9D, 0.5D, 0.06D);
            playAt(level, mob.position().add(0.0D, 1.0D, 0.0D),
                    SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0F, 0.9F);
        }
        level.sendParticles(PRIME_YELLOW, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                2, 0.4D, 0.7D, 0.4D, 0.02D);
        if (state.stageTicks >= PHASE_TRANSITION_TICKS) {
            finishPhaseTransition(state);
        }
    }

    private static void finishPhaseTransition(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        state.minosPhase = 2;
        state.stage = Stage.FIGHT;
        state.stageTicks = 0;
        equipArmor(mob, true);
        setDataPhase(mob, 2);
        forceHealth(mob);
        mob.setHealth(MAX_HEALTH);
        mob.setInvulnerable(false);
        mob.setGlowingTag(true);
        applyBlueTeam(level, mob);
        state.action = Action.IDLE;
        state.ticks = 0;
        state.timer = 18;
        state.stamina = maxStamina(state);
        state.regenTicks = STAMINA_REGEN_TICKS;
        state.attackCount = 0;
        state.openTicks = 0;
        state.stunTicks = 0;
        state.recoverTicks = 0;
        state.point = null;
        playAt(level, mob.position().add(0.0D, 1.0D, 0.0D),
                SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.4F);
        level.sendParticles(ParticleTypes.EXPLOSION, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                3, 0.4D, 0.6D, 0.4D, 0.0D);
    }

    private static void resetToPhaseOne(State state) {
        Mob mob = state.entity;
        state.minosPhase = 1;
        state.stage = Stage.FIGHT;
        state.action = Action.IDLE;
        state.ticks = 0;
        state.hits = 0;
        state.timer = 20;
        state.openTicks = 0;
        state.stunTicks = 0;
        state.recoverTicks = 0;
        state.point = null;
        state.castParried = false;
        state.parryLocked = false;
        state.attackCount = 0;
        state.stamina = maxStamina(state);
        state.regenTicks = STAMINA_REGEN_TICKS;
        equipArmor(mob, false);
        setDataPhase(mob, 0);
        forceHealth(mob);
        mob.setHealth(MAX_HEALTH);
        mob.setGlowingTag(false);
        removeFromBlueTeam(state.level, mob);
        zeroMotion(mob);
    }

    // ------------------------------------------------------------------
    // Fight loop
    // ------------------------------------------------------------------

    private static void tickFight(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        if (state.fightMusicStart >= 0L
                && level.getGameTime() - state.fightMusicStart >= FIGHT_MUSIC_TICKS) {
            broadcastMusic(level, true, false);
            state.fightMusicStart = level.getGameTime();
        }
        LivingEntity target = findTarget(level, mob);
        if (target == null) {
            state.action = Action.IDLE;
            state.ticks = 0;
            state.timer = 5;
            state.openTicks = 0;
            zeroMotion(mob);
            return;
        }
        face(mob, target);
        if (state.stunTicks > 0) {
            state.stunTicks--;
            zeroMotion(mob);
            return;
        }
        if (state.openTicks > 0) {
            state.openTicks--;
            zeroMotion(mob);
            return;
        }
        int difficulty = difficultyLevel(level);
        float pace = difficulty >= 3 ? 0.65F : difficulty == 2 ? 0.82F : 1.0F;
        state.ticks++;
        switch (state.action) {
            case IDLE -> tickIdle(mob, target, state, difficulty, pace);
            case SUMO -> tickSumo(mob, target, state, pace);
            case UPPERCUT -> tickUppercut(mob, target, state, pace);
            case CLAP -> tickClap(mob, target, state, pace);
            case EXPLOSION -> tickExplosion(mob, target, state, pace);
            case ROUNDHOUSE -> tickRoundhouse(mob, target, state, pace);
            case OVERHEAD -> tickOverhead(mob, target, state, pace);
            case SLAM -> tickSlam(mob, target, state, pace);
            case TAUNT -> tickTaunt(mob, target, state, pace);
        }
    }

    private static void tickIdle(Mob mob, LivingEntity target, State state, int difficulty, float pace) {
        if (state.stamina < maxStamina(state) && --state.regenTicks <= 0) {
            state.stamina++;
            state.regenTicks = STAMINA_REGEN_TICKS;
        }
        if (state.recoverTicks > 0) {
            state.recoverTicks--;
            walkToward(mob, target, walkSpeed(state));
            return;
        }
        if (state.timer > 0) {
            state.timer--;
            walkToward(mob, target, walkSpeed(state));
            return;
        }
        int tauntAfter = state.minosPhase >= 2 ? 15 : 10;
        if (state.attackCount > tauntAfter && mob.getHealth() > 20.0F
                && canAfford(state, Action.TAUNT)) {
            startAction(Action.TAUNT, mob, target, state, difficulty, pace);
            return;
        }
        int roll = mob.getRandom().nextInt(100);
        Action next;
        if (roll < 18) {
            next = Action.SUMO;
        } else if (roll < 34) {
            next = Action.UPPERCUT;
        } else if (roll < 49) {
            next = Action.CLAP;
        } else if (roll < 61) {
            next = Action.EXPLOSION;
        } else if (roll < 75) {
            next = Action.ROUNDHOUSE;
        } else if (roll < 88) {
            next = Action.OVERHEAD;
        } else {
            next = Action.SLAM;
        }
        if (next == Action.EXPLOSION && !target.onGround()) {
            next = Action.ROUNDHOUSE;
        }
        if (!canAfford(state, next)) {
            next = fallbackAffordable(state);
        }
        if (next == Action.EXPLOSION && !target.onGround()) {
            next = Action.ROUNDHOUSE;
        }
        if (next == null) {
            state.timer = 6;
            walkToward(mob, target, walkSpeed(state));
            return;
        }
        startAction(next, mob, target, state, difficulty, pace);
    }

    private static void startAction(Action action, Mob mob, LivingEntity target, State state,
            int difficulty, float pace) {
        state.action = action;
        state.ticks = 0;
        state.hits = 0;
        state.point = null;
        state.castParried = false;
        state.slamLanded = false;
        if (action != Action.TAUNT) {
            state.attackCount++;
        }
        state.stamina = Math.max(0, state.stamina - attackCost(action));
        if (state.stamina <= 0) {
            state.recoverTicks = difficulty <= 0 ? 70 : 36;
        }
        switch (action) {
            case SUMO -> {
                playVoice(mob, OffhandParry.PHEELY_VOICE_YOU_CANT_ESCAPE.get(), 1.8F);
                announce(mob, "You can't escape!");
                teleportNear(state, target, 2.2D);
                playAction(mob, "swing1");
                playAt(state.level, mob.position().add(0.0D, 1.0D, 0.0D),
                        SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.9F);
            }
            case UPPERCUT -> {
                playVoice(mob, OffhandParry.PHEELY_VOICE_DESTROY.get(), 1.8F);
                announce(mob, "DESTROY!");
                teleportNear(state, target, 1.8D);
                playAction(mob, "chainuppercut");
                playAt(state.level, mob.position().add(0.0D, 1.0D, 0.0D),
                        SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.8F);
            }
            case CLAP -> {
                playVoice(mob, OffhandParry.PHEELY_VOICE_BE_GONE.get(), 1.8F);
                announce(mob, "BE GONE!");
                teleportInFront(state, target);
                playAction(mob, "swing2");
                playAt(state.level, mob.position().add(0.0D, 1.2D, 0.0D),
                        SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.8F);
            }
            case EXPLOSION -> {
                playVoice(mob, OffhandParry.PHEELY_VOICE_THIS_WILL_HURT.get(), 1.8F);
                announce(mob, "This will hurt.");
                teleportNear(state, target, 2.6D);
                playAt(state.level, mob.position().add(0.0D, 1.0D, 0.0D),
                        SoundEvents.CREEPER_PRIMED, 1.2F, 0.7F);
            }
            case ROUNDHOUSE -> {
                teleportBeside(state, target);
                playAction(mob, "swordkick");
                playAt(state.level, mob.position().add(0.0D, 1.0D, 0.0D),
                        SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.9F);
            }
            case OVERHEAD -> {
                teleportNear(state, target, 1.8D);
                playAction(mob, "swing1");
                playAt(state.level, mob.position().add(0.0D, 1.0D, 0.0D),
                        SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 1.0F);
            }
            case SLAM -> {
                beginSlam(state, target);
                playAction(mob, "swing2");
            }
            case TAUNT -> {
                playVoice(mob, OffhandParry.PHEELY_VOICE_NICE_TRY.get(), 1.8F);
                announce(mob, "Nice try!");
                playAction(mob, "swing1");
                state.attackCount = 0;
                zeroMotion(mob);
            }
            default -> {
            }
        }
    }

    private static void idleFor(State state, int baseTicks, float pace) {
        state.action = Action.IDLE;
        state.ticks = 0;
        float phasePace = state.minosPhase >= 2 ? 0.62F : 1.0F;
        state.timer = Math.max(2, Math.round(baseTicks * 0.9F * pace * phasePace));
    }

    // ------------------------------------------------------------------
    // Sumo Combo: punch, knee, flying kick, final stomp and shockwave
    // ------------------------------------------------------------------

    private static void tickSumo(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        int[] hitTicks = { 6, 12, 18, 26 };
        if (state.hits < 4 && state.ticks >= hitTicks[state.hits]) {
            int hit = state.hits;
            if (mob.distanceTo(target) > 4.0D) {
                teleportNear(state, target, 1.8D);
            }
            if (hit < 3) {
                // The first three strikes cannot be parried.
                strike(state, target, HIT_30, hit == 2 ? 0.6D : 0.22D, 0.0D, false);
                playAction(mob, hit == 0 ? "swing1" : hit == 1 ? "swing2" : "swordkick");
                level.sendParticles(ParticleTypes.CRIT, target.getX(),
                        target.getEyeY() - 0.2D, target.getZ(), 8, 0.25D, 0.25D, 0.25D, 0.08D);
                playAt(level, target.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1.1F, 0.95F);
            } else {
                // Only the final stomp can be parried.
                boolean hurt = false;
                boolean attempted = mob.distanceTo(target) <= 4.3D;
                if (attempted) {
                    hurt = strike(state, target, HIT_30, 0.45D, 0.0D, true);
                }
                boolean parried = attempted && !hurt;
                playAction(mob, "swordkick");
                Vec3 center = mob.position();
                level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.15D, center.z,
                        30, 1.1D, 0.1D, 1.1D, 0.06D);
                playAt(level, center, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.8F, 0.9F);
                // A parry cancels the shockwave in phase 1; phase 2 still spawns it.
                if (!(parried && state.minosPhase < 2)) {
                    shockwave(level, mob, center, 5.0D, HIT_25, Set.of());
                }
                if (parried) {
                    state.openTicks = state.minosPhase < 2 ? 22 : 4;
                }
            }
            state.hits++;
        }
        if (state.ticks >= 40) {
            idleFor(state, 24, pace);
        }
    }

    // ------------------------------------------------------------------
    // Uppercut Combo: unparryable uppercut, glint cast, delayed explosion
    // ------------------------------------------------------------------

    private static void tickUppercut(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        if (state.ticks == 5) {
            if (withinReach(mob, target, 4.6D)) {
                boolean hurt = strike(state, target, HIT_30, 0.1D, 1.25D, false);
                if (hurt) {
                    playAction(mob, "chainuppercut");
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(),
                            target.getY() + 1.0D, target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D,
                            target.getZ(), 10, 0.2D, 0.2D, 0.2D, 0.08D);
                    playAt(level, target.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.8F);
                }
            }
        }
        if (state.ticks == 12) {
            state.point = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                    .add(target.getDeltaMovement().scale(8.0D));
            playAction(mob, "sparkofhope_sweep");
            playAt(level, mob.position().add(0.0D, 1.2D, 0.0D),
                    SoundEvents.WITCH_THROW, 1.4F, 0.8F);
        }
        if (state.ticks >= 12 && state.ticks <= 20 && state.point != null) {
            // Track ahead of the player's movement before the glint detonates.
            Vec3 desired = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                    .add(target.getDeltaMovement().scale(6.0D));
            state.point = state.point.add(desired.subtract(state.point).scale(0.25D));
            level.sendParticles(PRIME_YELLOW, state.point.x, state.point.y, state.point.z,
                    3, 0.12D, 0.12D, 0.12D, 0.01D);
            level.sendParticles(ParticleTypes.END_ROD, state.point.x, state.point.y, state.point.z,
                    1, 0.08D, 0.08D, 0.08D, 0.01D);
            // The glint-casting animation can be parried for health, but the blast still happens.
            if (!state.castParried && tryParryWindow(level, mob, mob.getX(), mob.getEyeY(),
                    mob.getZ(), 12.0D)) {
                state.castParried = true;
            }
        }
        if (state.ticks == 34 && state.point != null) {
            explosionFx(level, state.point, 2.4F);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                    state.point.x, state.point.y, state.point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            playAt(level, state.point, SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 1.0F);
            explosionArea(level, mob, state.point, 3.5D, HIT_23, Set.of());
        }
        if (state.ticks >= 42) {
            idleFor(state, 24, pace);
        }
    }

    // ------------------------------------------------------------------
    // Clap: teleport in front, clap and a tall forward shockwave
    // ------------------------------------------------------------------

    private static void tickClap(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        if (state.ticks == 8) {
            boolean attempted = withinReach(mob, target, 4.2D);
            boolean hurt = false;
            if (attempted) {
                hurt = strike(state, target, HIT_30, 0.3D, 0.0D, true);
            }
            boolean parried = attempted && !hurt;
            Vec3 dir = flatDirection(mob.position(), target.position());
            if (dir.lengthSqr() < 1.0E-4D) {
                dir = mob.getLookAngle();
                dir = new Vec3(dir.x, 0.0D, dir.z);
                if (dir.lengthSqr() < 1.0E-4D) {
                    dir = new Vec3(0.0D, 0.0D, 1.0D);
                }
                dir = dir.normalize();
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, mob.getX() + dir.x * 1.2D,
                    mob.getY() + 1.2D, mob.getZ() + dir.z * 1.2D, 2, 0.0D, 0.0D, 0.0D, 0.0D);
            playAt(level, mob.position().add(0.0D, 1.2D, 0.0D),
                    SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, 0.8F);
            // Phase 1 parry cancels the vertical wave; phase 2 still sends it out.
            if (!(parried && state.minosPhase < 2)) {
                verticalShockwave(level, mob, mob.position().add(0.0D, 0.5D, 0.0D),
                        dir, 14.0D, 2.0D, 8.0D, HIT_25);
                playAt(level, mob.position().add(dir.x * 2.0D, 1.2D, dir.z * 2.0D),
                        SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.4F);
            }
            if (parried) {
                state.openTicks = state.minosPhase < 2 ? 22 : 4;
            }
        }
        if (state.ticks >= 30) {
            idleFor(state, 24, pace);
        }
    }

    // ------------------------------------------------------------------
    // Explosion: curl up, charge, then a big blast and a wider second blast
    // ------------------------------------------------------------------

    private static void tickExplosion(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        if (state.ticks >= 4 && state.ticks <= 44) {
            if (state.ticks % 3 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 0.8D,
                        mob.getZ(), 2, 0.4D, 0.4D, 0.4D, 0.02D);
                level.sendParticles(PRIME_YELLOW, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                        2, 0.35D, 0.45D, 0.35D, 0.02D);
            }
            // Parrying during the charge cancels the blast and stuns him in both phases.
            if (tryParryWindow(level, mob, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 6.0D)) {
                state.action = Action.IDLE;
                state.ticks = 0;
                state.timer = 8;
                state.stunTicks = 36;
                state.openTicks = 0;
                level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                        18, 0.5D, 0.6D, 0.5D, 0.04D);
                playAt(level, mob.position().add(0.0D, 1.0D, 0.0D),
                        SoundEvents.FIRE_EXTINGUISH, 1.4F, 0.8F);
                return;
            }
        }
        if (state.ticks == 44) {
            Vec3 center = mob.position().add(0.0D, 1.0D, 0.0D);
            explosionFx(level, center, 4.0F);
            playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 2.6F, 0.8F);
            Set<UUID> caught = explosionArea(level, mob, center, 4.0D, HIT_50, Set.of());
            Set<UUID> skipWide = new HashSet<>(caught);
            skipWide.add(mob.getUUID());
            explosionArea(level, mob, center, 8.0D, HIT_33, skipWide);
        }
        if (state.ticks >= 64) {
            idleFor(state, 34, pace);
        }
    }

    // ------------------------------------------------------------------
    // Roundhouse Kick: teleport beside the player and spin kick them away
    // ------------------------------------------------------------------

    private static void tickRoundhouse(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        if (state.ticks == 8) {
            if (withinReach(mob, target, 4.6D)) {
                boolean hurt = strike(state, target, HIT_30, 0.95D, 0.15D, true);
                if (hurt) {
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(),
                            target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                            1, 0.0D, 0.0D, 0.0D, 0.0D);
                    level.sendParticles(ParticleTypes.CRIT, target.getX(),
                            target.getY() + 1.0D, target.getZ(), 10, 0.25D, 0.25D, 0.25D, 0.1D);
                    playAt(level, target.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 1.0F);
                } else {
                    state.openTicks = state.minosPhase < 2 ? 20 : 4;
                }
            }
        }
        if (state.ticks >= 22) {
            idleFor(state, 20, pace);
        }
    }

    // ------------------------------------------------------------------
    // Overhead Chop: unparryable downward strike that spikes airborne players
    // ------------------------------------------------------------------

    private static void tickOverhead(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        if (state.ticks >= 2 && state.ticks <= 6 && target.isAlive()) {
            // Tight tracking before the chop.
            walkToward(mob, target, 0.22D);
        }
        if (state.ticks == 7 && target.isAlive()) {
            teleportNear(state, target, 1.6D);
        }
        if (state.ticks == 8) {
            if (withinReach(mob, target, 4.2D)) {
                boolean hurt = strike(state, target, HIT_30, 0.25D, 0.0D, false);
                if (hurt) {
                    playAction(mob, "swing2");
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D,
                            target.getZ(), 10, 0.25D, 0.25D, 0.25D, 0.1D);
                    playAt(level, target.position(), SoundEvents.MACE_SMASH_GROUND, 1.1F, 1.2F);
                    if (!target.onGround()) {
                        Vec3 dm = target.getDeltaMovement();
                        push(target, new Vec3(dm.x * 0.2D, -2.2D, dm.z * 0.2D));
                    }
                }
            }
        }
        if (state.ticks >= 20) {
            idleFor(state, 20, pace);
        }
    }

    // ------------------------------------------------------------------
    // Ground Slam: drop from above and emit a horizontal shockwave
    // ------------------------------------------------------------------

    private static void beginSlam(State state, LivingEntity target) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        double ground = findGroundY(level, target.getX(), target.getY() + 1.5D, target.getZ(), mob);
        state.groundY = Double.isNaN(ground) ? target.getY() : ground;
        double top = state.groundY;
        boolean placed = false;
        for (double height = 10.0D; height >= 7.0D && !placed; height--) {
            placed = teleportTo(state, target.getX(), top + height, target.getZ());
        }
        if (!placed) {
            mob.teleportTo(target.getX(), top + 10.0D, target.getZ());
            mob.setNoGravity(true);
            zeroMotion(mob);
        }
        level.sendParticles(ParticleTypes.CLOUD, target.getX(), top + 0.1D, target.getZ(),
                10, 0.3D, 0.05D, 0.3D, 0.02D);
    }

    private static void tickSlam(Mob mob, LivingEntity target, State state, float pace) {
        ServerLevel level = state.level;
        if (state.ticks <= 6) {
            return;
        }
        if (!state.slamLanded) {
            double nextY = Math.max(state.groundY, mob.getY() - 1.8D);
            mob.setPos(mob.getX(), nextY, mob.getZ());
            zeroMotion(mob);
            level.sendParticles(PRIME_YELLOW, mob.getX(), mob.getY() + 0.4D, mob.getZ(),
                    2, 0.25D, 0.15D, 0.25D, 0.01D);
            if (nextY <= state.groundY + 0.06D || touchesGround(level, mob)) {
                state.slamLanded = true;
                boolean attempted = withinReach(mob, target, 4.4D);
                boolean hurt = false;
                if (attempted) {
                    hurt = strike(state, target, HIT_30, 0.4D, 0.0D, true);
                }
                boolean parried = attempted && !hurt;
                Vec3 center = mob.position();
                explosionFx(level, center.add(0.0D, 0.2D, 0.0D), 2.4F);
                playAt(level, center, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.8F, 1.0F);
                // Parry cancels the shockwave in phase 1; phase 2 still makes you jump it.
                if (!(parried && state.minosPhase < 2)) {
                    shockwave(level, mob, center, 5.5D, HIT_25, Set.of());
                }
                if (parried) {
                    state.openTicks = state.minosPhase < 2 ? 22 : 4;
                }
                idleFor(state, 26, pace);
            }
        }
    }

    // ------------------------------------------------------------------
    // Taunt: a safe opening after enough attacks
    // ------------------------------------------------------------------

    private static void tickTaunt(Mob mob, LivingEntity target, State state, float pace) {
        zeroMotion(mob);
        face(mob, target);
        if (state.ticks == 14 || state.ticks == 28 || state.ticks == 42) {
            playAction(mob, state.ticks == 28 ? "swing2" : "swing1");
            state.level.sendParticles(ParticleTypes.NOTE, mob.getX(), mob.getEyeY() + 0.3D,
                    mob.getZ(), 3, 0.25D, 0.15D, 0.25D, 0.05D);
        }
        if (state.ticks >= 54) {
            idleFor(state, 12, pace);
        }
    }

    // ------------------------------------------------------------------
    // Outro and loot
    // ------------------------------------------------------------------

    private static void beginOutro(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        state.stage = Stage.OUTRO;
        state.stageTicks = 0;
        state.nextOutroLine = 0;
        state.action = Action.IDLE;
        state.ticks = 0;
        state.openTicks = 0;
        state.stunTicks = 0;
        state.recoverTicks = 0;
        state.parryLocked = false;
        state.outroArmor.clear();
        for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
            ItemStack piece = mob.getItemBySlot(slot);
            if (!piece.isEmpty()) {
                state.outroArmor.add(piece.copy());
            }
        }
        mob.setHealth(1.0F);
        mob.setNoGravity(true);
        mob.setInvulnerable(true);
        zeroMotion(mob);
        broadcastMusic(level, false, false);
        level.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(),
                OffhandParry.PHEELY_PRIME_OUTRO_VOCALS.get(), SoundSource.HOSTILE, 2.0F, 1.0F);
    }

    private static void tickOutro(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        state.stageTicks++;
        zeroMotion(mob);
        while (state.nextOutroLine < OUTRO_LINES.length
                && state.stageTicks >= OUTRO_LINE_TICKS[state.nextOutroLine]) {
            announce(mob, OUTRO_LINES[state.nextOutroLine]);
            state.nextOutroLine++;
        }
        if (state.stageTicks == OUTRO_VOCAL_TICKS) {
            level.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(),
                    OffhandParry.PHEELY_PRIME_LAUGH.get(), SoundSource.HOSTILE, 2.2F, 1.0F);
        }
        if (state.stageTicks >= OUTRO_VOCAL_TICKS) {
            // Float up slowly while laughing, breaking apart before the final explosion.
            mob.setPos(mob.getX(), mob.getY() + 0.055D, mob.getZ());
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.0D,
                    mob.getZ(), 3, 0.4D, 0.7D, 0.4D, 0.02D);
            level.sendParticles(PRIME_YELLOW, mob.getX(), mob.getY() + 1.0D, mob.getZ(),
                    3, 0.4D, 0.7D, 0.4D, 0.02D);
            level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY() + 1.2D,
                    mob.getZ(), 1, 0.3D, 0.6D, 0.3D, 0.01D);
            if (state.stageTicks > OUTRO_VOCAL_TICKS + 40) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1.0D,
                        mob.getZ(), 2, 0.45D, 0.7D, 0.45D, 0.02D);
            }
        }
        if (state.stageTicks >= OUTRO_TOTAL_TICKS) {
            finishOutro(state);
        }
    }

    private static void finishOutro(State state) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        Vec3 center = mob.position().add(0.0D, 1.0D, 0.0D);
        explosionFx(level, center, 4.0F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z,
                3, 1.0D, 1.0D, 1.0D, 0.0D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z,
                70, 1.2D, 1.2D, 1.2D, 0.08D);
        level.sendParticles(PRIME_YELLOW, center.x, center.y, center.z,
                70, 1.4D, 1.4D, 1.4D, 0.08D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z,
                36, 1.4D, 1.2D, 1.4D, 0.06D);
        playAt(level, center, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.6F);
        playAt(level, center, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0F, 0.7F);
        dropOutroLoot(level, mob, state);
        EthanPrime.setPheelyFightLocked(level, true);
        removeState(state, true);
    }

    private static void dropOutroLoot(ServerLevel level, Mob mob, State state) {
        // Drop the armour pieces that are still intact, invulnerable so the blast cannot destroy them.
        for (ItemStack stack : state.outroArmor) {
            ItemEntity drop = mob.spawnAtLocation(stack.copy());
            if (drop != null) {
                drop.setInvulnerable(true);
            }
        }
        state.outroArmor.clear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
        try {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath("belowland", "entities/pheely"));
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, mob)
                    .withParameter(LootContextParams.ORIGIN, mob.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                    .create(LootContextParamSets.ENTITY);
            table.getRandomItems(params, stack -> {
                ItemEntity drop = mob.spawnAtLocation(stack);
                if (drop != null) {
                    drop.setInvulnerable(true);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void removeState(State state, boolean discardMob) {
        UUID id = state.entity.getUUID();
        STATES.remove(id);
        PENDING_RESPAWNS.removeIf(p -> p.boss.equals(id));
        if (discardMob && state.entity != null && !state.entity.isRemoved()) {
            state.entity.discard();
        }
        OUR_SPAWNS.remove(id);
    }

    public static void clear() {
        PENDING.clear();
        for (State state : STATES.values()) {
            if (state.entity != null && state.entity.level() instanceof ServerLevel level) {
                broadcastMusic(level, false, true);
                broadcastMusic(level, false, false);
            }
        }
        for (State state : new ArrayList<>(STATES.values())) {
            if (state.entity != null && !state.entity.isRemoved()) {
                state.entity.discard();
            }
        }
        STATES.clear();
        OUR_SPAWNS.clear();
        PENDING_RESPAWNS.clear();
    }

    /** Called when one of Pheely Prime's parryable hits is parried. */
    public static void onParried(LivingEntity attacker) {
        if (!BelowlandCompat.primeBossesEnabled() || attacker == null
                || attacker.level().isClientSide) {
            return;
        }
        State state = STATES.get(attacker.getUUID());
        if (state == null) {
            return;
        }
        // The hit itself already returned false, so the action tick handles the opening.
    }

    // ------------------------------------------------------------------
    // Boss upkeep
    // ------------------------------------------------------------------

    private static void setupBoss(State state) {
        Mob mob = state.entity;
        BelowlandCompat.raiseMaxHealthLimit();
        AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(MAX_HEALTH);
        }
        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(0.0D);
        }
        AttributeInstance toughness = mob.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (toughness != null) {
            toughness.setBaseValue(0.0D);
        }
        AttributeInstance knockback = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.setBaseValue(1.0D);
        }
        setDataMode(mob, 0);
        setDataPhase(mob, 0);
    }

    private static void ensureBoss(State state) {
        Mob mob = state.entity;
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.resetFallDistance();
        Component name = mob.getCustomName();
        if (name == null || !"Pheely Prime".equals(name.getString())) {
            mob.setCustomName(Component.literal("Pheely Prime"));
        }
        if (!mob.isCustomNameVisible()) {
            mob.setCustomNameVisible(true);
        }
        if (!mob.getMainHandItem().isEmpty()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (!mob.getOffhandItem().isEmpty()) {
            mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        if (mob.isUsingItem()) {
            mob.stopUsingItem();
        }
        AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && Math.abs(maxHealth.getBaseValue() - MAX_HEALTH) > 1.0E-3) {
            maxHealth.setBaseValue(MAX_HEALTH);
        }
        if (mob.getHealth() > mob.getMaxHealth()) {
            mob.setHealth(mob.getMaxHealth());
        }
        setDataMode(mob, 0);
        setDataPhase(mob, state.minosPhase >= 2 ? 2 : 0);
    }

    private static void forceHealth(Mob mob) {
        BelowlandCompat.raiseMaxHealthLimit();
        AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(MAX_HEALTH);
        }
        if (mob.getHealth() > mob.getMaxHealth()) {
            mob.setHealth(mob.getMaxHealth());
        }
    }

    private static void equipArmor(Mob mob, boolean netherite) {
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(netherite
                ? Items.NETHERITE_HELMET : Items.DIAMOND_HELMET));
        mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(netherite
                ? Items.NETHERITE_CHESTPLATE : Items.DIAMOND_CHESTPLATE));
        mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(netherite
                ? Items.NETHERITE_LEGGINGS : Items.DIAMOND_LEGGINGS));
        mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(netherite
                ? Items.NETHERITE_BOOTS : Items.DIAMOND_BOOTS));
    }

    private static void setDataMode(Mob mob, int value) {
        cacheDataFields();
        if (dataModeField == null) {
            return;
        }
        try {
            @SuppressWarnings("unchecked")
            EntityDataAccessor<Integer> accessor =
                    (EntityDataAccessor<Integer>) dataModeField.get(null);
            mob.getEntityData().set(accessor, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setDataPhase(Mob mob, int value) {
        cacheDataFields();
        if (dataPhaseField == null) {
            return;
        }
        try {
            @SuppressWarnings("unchecked")
            EntityDataAccessor<Integer> accessor =
                    (EntityDataAccessor<Integer>) dataPhaseField.get(null);
            mob.getEntityData().set(accessor, value);
        } catch (Throwable ignored) {
        }
    }

    private static void cacheDataFields() {
        if (dataFieldsChecked) {
            return;
        }
        dataFieldsChecked = true;
        dataModeField = findField("DATA_MODE");
        dataPhaseField = findField("DATA_PHASE");
    }

    private static Field findField(String name) {
        try {
            Class<?> type = Class.forName(PHEELY_ID);
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void playAction(Mob mob, String action) {
        if (!playActionChecked) {
            playActionChecked = true;
            try {
                playActionMethod = Class.forName(PHEELY_ID).getDeclaredMethod("playAction", String.class);
                playActionMethod.setAccessible(true);
            } catch (Throwable ignored) {
                playActionMethod = null;
            }
        }
        if (playActionMethod != null) {
            try {
                playActionMethod.invoke(mob, action);
            } catch (Throwable ignored) {
            }
        }
    }

    // ------------------------------------------------------------------
    // Movement and attack helpers
    // ------------------------------------------------------------------

    private static void telestep(State state, double x, double y, double z) {
        Mob mob = state.entity;
        ServerLevel level = state.level;
        Vec3 from = mob.position();
        mob.teleportTo(x, y, z);
        mob.setNoGravity(true);
        mob.resetFallDistance();
        zeroMotion(mob);
        level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 0.8D, from.z,
                14, 0.25D, 0.45D, 0.25D, 0.15D);
        level.sendParticles(ParticleTypes.PORTAL, x, y + 0.8D, z,
                14, 0.25D, 0.45D, 0.25D, 0.15D);
        playAt(level, new Vec3(x, y + 0.8D, z), SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.1F);
    }

    private static boolean teleportTo(State state, double x, double y, double z) {
        Mob mob = state.entity;
        AABB box = mob.getBoundingBox();
        Vec3 delta = new Vec3(x - mob.getX(), y - mob.getY(), z - mob.getZ());
        if (!state.level.noCollision(mob, box.move(delta))) {
            return false;
        }
        telestep(state, x, y, z);
        return true;
    }

    private static void teleportNear(State state, LivingEntity target, double distance) {
        Mob mob = state.entity;
        Vec3 away = mob.position().subtract(target.position());
        Vec3 flat = new Vec3(away.x, 0.0D, away.z);
        if (flat.lengthSqr() < 0.01D) {
            Vec3 look = target.getLookAngle();
            flat = new Vec3(-look.x, 0.0D, -look.z);
        }
        if (flat.lengthSqr() < 0.01D) {
            flat = new Vec3(1.0D, 0.0D, 0.0D);
        }
        flat = flat.normalize();
        double baseAngle = Math.atan2(flat.z, flat.x);
        for (int i = 0; i < 8; i++) {
            double angle = baseAngle + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.7D;
            double x = target.getX() + Math.cos(angle) * distance;
            double z = target.getZ() + Math.sin(angle) * distance;
            if (teleportTo(state, x, target.getY(), z)) {
                return;
            }
        }
        mob.teleportTo(target.getX(), target.getY(), target.getZ());
        mob.setNoGravity(true);
        zeroMotion(mob);
    }

    private static void teleportInFront(State state, LivingEntity target) {
        Mob mob = state.entity;
        Vec3 look = target.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        if (flat.lengthSqr() < 0.01D) {
            flat = new Vec3(0.0D, 0.0D, 1.0D);
        }
        flat = flat.normalize();
        double x = target.getX() + flat.x * 2.2D;
        double z = target.getZ() + flat.z * 2.2D;
        if (!teleportTo(state, x, target.getY(), z)) {
            teleportNear(state, target, 2.2D);
        }
    }

    private static void teleportBeside(State state, LivingEntity target) {
        Mob mob = state.entity;
        Vec3 away = mob.position().subtract(target.position());
        Vec3 flat = new Vec3(away.x, 0.0D, away.z);
        if (flat.lengthSqr() < 0.01D) {
            flat = new Vec3(1.0D, 0.0D, 0.0D);
        }
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0.0D, flat.x);
        boolean right = mob.getRandom().nextBoolean();
        double x = target.getX() + side.x * 2.0D * (right ? 1.0D : -1.0D);
        double z = target.getZ() + side.z * 2.0D * (right ? 1.0D : -1.0D);
        if (!teleportTo(state, x, target.getY(), z)) {
            teleportNear(state, target, 2.0D);
        }
    }

    private static boolean strike(State state, LivingEntity target, float damage,
            double knockback, double knockUp, boolean parryable) {
        if (target == null || !target.isAlive() || target.isInvulnerable()) {
            return false;
        }
        Mob mob = state.entity;
        state.parryLocked = !parryable;
        try {
            target.invulnerableTime = 0;
            boolean hurt = target.hurt(mob.damageSources().mobAttack(mob), damage);
            if (hurt) {
                Vec3 away = target.position().subtract(mob.position());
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
        } finally {
            state.parryLocked = false;
        }
    }

    private static boolean tryParryWindow(ServerLevel level, Mob mob, double x, double y,
            double z, double radius) {
        boolean any = false;
        double radiusSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, mob)) {
                continue;
            }
            if (player.distanceToSqr(x, y, z) > radiusSqr) {
                continue;
            }
            if (ParryManager.pheelyParryReward(player, mob.getX(), mob.getEyeY(), mob.getZ())) {
                any = true;
            }
        }
        return any;
    }

    private static void push(LivingEntity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hasImpulse = true;
        target.hurtMarked = true;
        if (target instanceof ServerPlayer player) {
            player.connection.send(new ClientboundSetEntityMotionPacket((Entity) player));
        }
    }

    private static Set<UUID> explosionArea(ServerLevel level, LivingEntity owner, Vec3 center,
            double radius, float damage, Set<UUID> skip) {
        Set<UUID> caught = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, owner) || skip.contains(player.getUUID())) {
                continue;
            }
            Vec3 pc = player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
            if (pc.distanceTo(center) > radius) {
                continue;
            }
            caught.add(player.getUUID());
            player.invulnerableTime = 0;
            boolean hurt = player.hurt(owner.damageSources().explosion(owner, owner), damage);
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

    private static void shockwave(ServerLevel level, LivingEntity owner, Vec3 center,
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
            if (!isValidTarget(player, owner) || skip.contains(player.getUUID())) {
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
            boolean hurt = player.hurt(owner.damageSources().explosion(owner, owner), damage);
            if (hurt) {
                Vec3 away = new Vec3(dx, 0.0D, dz);
                if (away.lengthSqr() > 1.0E-4D) {
                    away = away.normalize();
                    player.knockback(0.4D, -away.x, -away.z);
                }
            }
        }
    }

    private static void verticalShockwave(ServerLevel level, LivingEntity owner, Vec3 start,
            Vec3 dir, double length, double halfWidth, double height, float damage) {
        Vec3 flat = new Vec3(dir.x, 0.0D, dir.z);
        if (flat.lengthSqr() < 1.0E-6D) {
            flat = new Vec3(0.0D, 0.0D, 1.0D);
        }
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0.0D, flat.x);
        // Tall wall of particles travelling forward.
        for (double d = 0.8D; d <= length; d += 0.9D) {
            double cx = start.x + flat.x * d;
            double cz = start.z + flat.z * d;
            for (double h = 0.0D; h <= height; h += 1.0D) {
                level.sendParticles(ParticleTypes.CLOUD, cx, start.y + h, cz,
                        1, 0.12D, 0.12D, 0.12D, 0.01D);
                if (level.random.nextBoolean()) {
                    level.sendParticles(PRIME_YELLOW, cx, start.y + h, cz,
                            1, 0.1D, 0.1D, 0.1D, 0.0D);
                }
            }
        }
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, owner)) {
                continue;
            }
            Vec3 rel = player.position().subtract(start);
            double along = rel.x * flat.x + rel.z * flat.z;
            double lateral = Math.abs(rel.x * side.x + rel.z * side.z);
            if (along < -0.5D || along > length || lateral > halfWidth + player.getBbWidth() * 0.5D) {
                continue;
            }
            if (player.getY() + player.getBbHeight() < start.y
                    || player.getY() > start.y + height) {
                continue;
            }
            player.invulnerableTime = 0;
            boolean hurt = player.hurt(owner.damageSources().explosion(owner, owner), damage);
            if (hurt) {
                Vec3 away = flat.scale(1.0D);
                player.knockback(0.5D, -away.x, -away.z);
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

    private static boolean withinReach(LivingEntity a, LivingEntity b, double reach) {
        if (a == null || b == null) {
            return false;
        }
        return a.getBoundingBox().getCenter().distanceTo(b.getBoundingBox().getCenter()) <= reach;
    }

    private static Vec3 flatDirection(Vec3 from, Vec3 to) {
        Vec3 d = new Vec3(to.x - from.x, 0.0D, to.z - from.z);
        return d.lengthSqr() < 1.0E-4D ? Vec3.ZERO : d.normalize();
    }

    private static void walkToward(Mob mob, LivingEntity target, double speed) {
        double dx = target.getX() - mob.getX();
        double dz = target.getZ() - mob.getZ();
        double gap = Math.sqrt(dx * dx + dz * dz);
        if (gap <= 2.4D || speed <= 0.0D) {
            return;
        }
        double step = Math.min(speed, gap - 2.0D);
        moveDelta(mob, new Vec3(dx / gap * step, 0.0D, dz / gap * step));
    }

    private static double walkSpeed(State state) {
        return state.minosPhase >= 2 ? 0.24D : 0.15D;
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
        if (delta.y >= 0.0D && (Math.abs(delta.x) > 1.0E-5D || Math.abs(delta.z) > 1.0E-5D)) {
            AABB raised = entity.getBoundingBox().move(delta.x, 1.0D, delta.z);
            if (entity.level().noCollision(entity, raised)) {
                entity.setPos(entity.getX() + delta.x, entity.getY() + 1.0D,
                        entity.getZ() + delta.z);
            }
        }
    }

    private static double findGroundY(ServerLevel level, double x, double fromY, double z,
            Entity ignore) {
        BlockHitResult hit = level.clip(new ClipContext(new Vec3(x, fromY, z),
                new Vec3(x, fromY - 64.0D, z), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, ignore));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : Double.NaN;
    }

    private static boolean touchesGround(ServerLevel level, LivingEntity entity) {
        double probe = entity.getY() - 0.06D;
        AABB box = entity.getBoundingBox();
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

    private static void face(LivingEntity mob, LivingEntity target) {
        Vec3 eye = mob.getEyePosition();
        Vec3 aim = target.getEyePosition();
        double dx = aim.x - eye.x;
        double dy = aim.y - eye.y;
        double dz = aim.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horizontal) * (180.0D / Math.PI)));
        pitch = Mth.clamp(pitch, -88.0F, 88.0F);
        yaw = Mth.wrapDegrees(yaw);
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.yHeadRot = yaw;
        mob.yHeadRotO = yaw;
        mob.setXRot(pitch);
    }

    private static LivingEntity findTarget(ServerLevel level, LivingEntity boss) {
        LivingEntity current = boss instanceof Mob mob ? mob.getTarget() : null;
        if (current instanceof ServerPlayer player && isValidTarget(player, boss)
                && player.distanceToSqr(boss) <= 80.0D * 80.0D) {
            return player;
        }
        ServerPlayer best = null;
        double closest = 80.0D * 80.0D;
        for (ServerPlayer player : level.players()) {
            if (!isValidTarget(player, boss)) {
                continue;
            }
            double distance = player.distanceToSqr(boss);
            if (distance < closest) {
                closest = distance;
                best = player;
            }
        }
        if (best != null && boss instanceof Mob mob) {
            mob.setTarget(best);
        }
        return best;
    }

    private static boolean isValidTarget(Player player, LivingEntity boss) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && (boss == null || player.level() == boss.level());
    }

    private static int difficultyLevel(ServerLevel level) {
        if (level.getLevelData().isHardcore()) {
            return 3;
        }
        return switch (level.getDifficulty()) {
            case PEACEFUL, EASY -> 0;
            case NORMAL -> 1;
            case HARD -> 2;
        };
    }

    private static int maxStamina(State state) {
        return state.minosPhase >= 2 ? STAMINA_PHASE_TWO : STAMINA_PHASE_ONE;
    }

    private static int attackCost(Action action) {
        return switch (action) {
            case SUMO, UPPERCUT -> 3;
            case TAUNT -> 2;
            case CLAP, EXPLOSION, ROUNDHOUSE, OVERHEAD, SLAM -> 1;
            default -> 0;
        };
    }

    private static boolean canAfford(State state, Action action) {
        return state.stamina >= attackCost(action);
    }

    private static Action fallbackAffordable(State state) {
        Action[] order = { Action.CLAP, Action.ROUNDHOUSE, Action.OVERHEAD, Action.SLAM,
                Action.EXPLOSION, Action.SUMO, Action.UPPERCUT };
        for (Action option : order) {
            if (canAfford(state, option)) {
                return option;
            }
        }
        return null;
    }

    private static void zeroMotion(LivingEntity mob) {
        mob.setDeltaMovement(Vec3.ZERO);
    }

    private static void playVoice(LivingEntity mob, SoundEvent sound, float volume) {
        if (mob.level() instanceof ServerLevel level) {
            level.playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), sound,
                    SoundSource.HOSTILE, volume, 1.0F);
        }
    }

    private static void playAt(ServerLevel level, Vec3 pos, SoundEvent sound,
            float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    private static void announce(LivingEntity mob, String line) {
        announce(mob, line, null);
    }

    private static void announce(LivingEntity mob, String line, ServerPlayer extra) {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        Component message = Component.literal("<" + mob.getDisplayName().getString() + "> " + line);
        for (ServerPlayer player : level.players()) {
            if (player == extra || player.distanceToSqr(mob) <= 100.0D * 100.0D) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static void broadcastMusic(ServerLevel level, boolean play, boolean intro) {
        EthanMusicPayload payload = new EthanMusicPayload(play, intro, true);
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, payload);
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

    // ------------------------------------------------------------------
    // Data classes
    // ------------------------------------------------------------------

    private enum Stage {
        PRISON_LINE,
        INTRO,
        FIGHT,
        TRANSITION,
        OUTRO
    }

    private enum Action {
        IDLE,
        SUMO,
        UPPERCUT,
        CLAP,
        EXPLOSION,
        ROUNDHOUSE,
        OVERHEAD,
        SLAM,
        TAUNT
    }

    private static final class Pending {
        private final ServerLevel level;
        private final BlockPos center;
        private final UUID summoner;
        private int ticks = SUMMON_DELAY_TICKS;

        private Pending(ServerLevel level, BlockPos center, UUID summoner) {
            this.level = level;
            this.center = center;
            this.summoner = summoner;
        }
    }

    private static final class State {
        private final ServerLevel level;
        private final Mob entity;
        private final BlockPos prisonCenter;
        private Stage stage = Stage.PRISON_LINE;
        private int stageTicks;
        private int nextIntroLine;
        private int nextOutroLine;
        private int minosPhase = 1;
        private Action action = Action.IDLE;
        private int ticks;
        private int timer = 20;
        private int hits;
        private int openTicks;
        private int stunTicks;
        private int recoverTicks;
        private int stamina = STAMINA_PHASE_ONE;
        private int regenTicks = STAMINA_REGEN_TICKS;
        private int attackCount;
        private boolean parryLocked;
        private boolean castParried;
        private boolean transitionEquipped;
        private boolean slamLanded;
        private Vec3 point;
        private double groundY;
        private final List<ItemStack> outroArmor = new ArrayList<>();
        private long fightMusicStart = -1L;

        private State(ServerLevel level, Mob entity, BlockPos prisonCenter) {
            this.level = level;
            this.entity = entity;
            this.prisonCenter = prisonCenter;
        }
    }

    private record PendingRespawn(ServerLevel level, UUID boss, UUID player) {
    }
}
