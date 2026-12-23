package com.offhandparry.parry;

import com.nethermaysquake.compat.DamageCompat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.nethermaysquake.config.NetherMaySquakeConfig;
import com.offhandparry.compat.StyleMeterCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * Parried falling anvils. A parried anvil bounces up, hits harder with every parry, and bounces
 * off mobs it lands on. The whiplash can pull a marked anvil back to the player for another
 * parry; on the last hit allowed by the config it breaks.
 */
public final class AnvilParry {
    /** Speed a parried anvil is boosted along the player's facing, like TNT. */
    private static final double BOOST_SPEED = 1.9D;
    /** Upward lift added to the boost, like TNT. */
    private static final double BOOST_LIFT = 0.25D;
    /** Upward speed of an anvil that was just parried, in blocks per tick. */
    private static final double PARRIED_BOUNCE = 0.95D;
    /** Upward speed when an anvil bounces off a mob with no owner to aim it. */
    private static final double MOB_BOUNCE = 0.85D;
    /** Fastest a charged anvil throw goes: 20 blocks a second, one block a tick. */
    private static final double MAX_THROW_SPEED = 1.0D;
    /** Slowest a thrown anvil goes, even with no charge. */
    private static final double MIN_THROW_SPEED = 0.35D;
    /** Ticks of holding right click needed to reach full throw speed (1 second). */
    public static final int ANVIL_CHARGE_TICKS = 20;
    /** Ticks before the same mob can be hit by the same anvil again. */
    private static final int CONTACT_COOLDOWN_TICKS = 10;

    private static final Map<Integer, Tracked> TRACKED = new HashMap<>();
    /** Falling anvils that hurt mobs on contact from any side while airborne. */
    private static final Map<Integer, ServerLevel> AIRBORNE = new HashMap<>();
    /** Last tick each anvil-and-mob pair was hit, so one pass cannot hit the same mob twice. */
    private static final Map<Long, Long> CONTACT_HITS = new HashMap<>();

    private AnvilParry() {
    }

    /** True when the entity is a falling anvil block. */
    public static boolean isAnvil(Entity entity) {
        return entity instanceof FallingBlockEntity falling
                && falling.getBlockState().is(BlockTags.ANVIL);
    }

    /** True for a falling anvil that has been parried and is still part of a chain. */
    public static boolean isMarkedAnvil(Entity entity) {
        return entity != null && isAnvil(entity) && TRACKED.containsKey(entity.getId());
    }

    /** Called when the player parries a falling anvil. Bounces it up and advances the chain. */
    public static void parry(ServerPlayer player, FallingBlockEntity anvil, boolean alongAim) {
        if (!(anvil.level() instanceof ServerLevel level) || !isAnvil(anvil)) {
            return;
        }
        Tracked tracked = TRACKED.get(anvil.getId());
        if (tracked == null) {
            tracked = new Tracked(level);
            TRACKED.put(anvil.getId(), tracked);
        }
        tracked.owner = player.getUUID();
        if (tracked.parries < maxParries()) {
            tracked.parries++;
        }

        Vec3 velocity = alongAim ? boostVelocity(player)
                : new Vec3(0.0D, PARRIED_BOUNCE, 0.0D);
        bounce(anvil, velocity);
    }

    /** The same push TNT gets from a punch: along the player's facing with a little lift. */
    private static Vec3 boostVelocity(Player player) {
        Vec3 direction = player.getViewVector(1.0F).normalize();
        return direction.scale(BOOST_SPEED).add(0.0D, BOOST_LIFT, 0.0D);
    }

    /** Remembers a newly spawned falling anvil so it can hurt mobs on contact in the air. */
    public static void onEntityJoin(Entity entity) {
        if (entity.level() instanceof ServerLevel level && isAnvil(entity)) {
            AIRBORNE.put(entity.getId(), level);
        }
    }

    /**
     * Right click with an anvil item in hand was released: throw it in its falling state along
     * the player's aim. Holding the button charges the throw, up to 20 blocks a second.
     */
    public static boolean throwAnvil(ServerPlayer player, int chargeTicks) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }

        InteractionHand hand = null;
        ItemStack stack = player.getMainHandItem();

        if (isAnvilItem(stack)) {
            hand = InteractionHand.MAIN_HAND;
        } else {
            stack = player.getOffhandItem();

            if (isAnvilItem(stack)) {
                hand = InteractionHand.OFF_HAND;
            }
        }

        if (hand == null) {
            return false;
        }

        BlockState state = ((BlockItem) stack.getItem()).getBlock().defaultBlockState();
        Vec3 look = player.getViewVector(1.0F).normalize();
        double charge = Mth.clamp(chargeTicks, 0, ANVIL_CHARGE_TICKS) / (double) ANVIL_CHARGE_TICKS;
        double speed = MIN_THROW_SPEED + (MAX_THROW_SPEED - MIN_THROW_SPEED) * charge;

        // Fall takes a block position and clears it, so pick an empty spot: the player's own head
        // block, or the first free block above it.
        BlockPos placePos = BlockPos.containing(player.getX(), player.getEyeY() + 0.1D, player.getZ());

        for (int i = 0; i < 4 && !level.getBlockState(placePos).getCollisionShape(level, placePos).isEmpty(); i++) {
            placePos = placePos.above();
        }

        if (!level.getBlockState(placePos).getCollisionShape(level, placePos).isEmpty()) {
            return false;
        }

        FallingBlockEntity anvil = FallingBlockEntity.fall(level, placePos, state);
        Vec3 spawn = player.getEyePosition().add(look.scale(0.9D)).add(0.0D, -0.3D, 0.0D);
        anvil.setPos(spawn.x, spawn.y, spawn.z);
        anvil.xo = spawn.x;
        anvil.yo = spawn.y;
        anvil.zo = spawn.z;
        anvil.setDeltaMovement(look.scale(speed));
        anvil.hasImpulse = true;
        anvil.hurtMarked = true;
        anvil.setHurtsEntities(2.0F, 40);

        Tracked tracked = new Tracked(level);
        tracked.owner = player.getUUID();
        TRACKED.put(anvil.getId(), tracked);
        AIRBORNE.put(anvil.getId(), level);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        player.swing(hand, true);
        return true;
    }

    private static boolean isAnvilItem(ItemStack stack) {
        return stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock().defaultBlockState().is(BlockTags.ANVIL);
    }

    /** Scales anvil damage by the number of parries, bounces it off mobs, and breaks it on the last hit. */
    public static void onIncomingDamage(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        Entity direct = event.getSource().getDirectEntity();
        if (!(direct instanceof FallingBlockEntity anvil) || !isAnvil(anvil)) {
            return;
        }
        Tracked tracked = TRACKED.get(anvil.getId());
        if (tracked == null) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (target instanceof Player) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.0F) {
            return;
        }

        // Each parry adds another multiple of the anvil's own fall damage.
        event.setAmount(amount * Math.max(1, tracked.parries));

        long now = anvil.level().getGameTime();
        if (tracked.lastHitTick == now) {
            return;
        }
        tracked.lastHitTick = now;
        tracked.hits++;

        // The airborne pass must not hit this same mob again while the anvil is still leaving it.
        long key = ((long) anvil.getId() << 32) | (target.getId() & 0xFFFFFFFFL);
        CONTACT_HITS.put(key, now);

        // The bonus is for the hit itself, so it plays whether the mob survives or not.
        ServerPlayer owner = ownedPlayer(tracked);
        if (owner != null) {
            StyleMeterCompat.onAnviled(owner);
        }

        if (tracked.hits >= maxParries()) {
            breakAnvil(anvil);
        } else {
            // All horizontal speed is dropped on a mob hit: the anvil only bounces straight up,
            // so it comes back down on the mob for the next hit in the chain.
            bounce(anvil, new Vec3(0.0D, MOB_BOUNCE, 0.0D));
        }
    }

    private static void bounce(FallingBlockEntity anvil, Vec3 velocity) {
        anvil.setOnGround(false);
        anvil.fallDistance = 0.0F;
        anvil.time = 0;
        anvil.setDeltaMovement(velocity);
        anvil.hasImpulse = true;
        anvil.hurtMarked = true;
    }

    private static void breakAnvil(FallingBlockEntity anvil) {
        if (anvil.level() instanceof ServerLevel level) {
            level.playSound(null, anvil.getX(), anvil.getY(), anvil.getZ(),
                    SoundEvents.ANVIL_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CRIT, anvil.getX(), anvil.getY() + 0.5D,
                    anvil.getZ(), 16, 0.35D, 0.35D, 0.35D, 0.08D);
        }
        anvil.discard();
    }

    /** The player who threw or parried this anvil, if they are still online. */
    public static ServerPlayer ownerOf(FallingBlockEntity anvil) {
        Tracked tracked = anvil == null ? null : TRACKED.get(anvil.getId());
        return tracked == null ? null : ownedPlayer(tracked);
    }

    private static ServerPlayer ownedPlayer(Tracked tracked) {
        if (tracked.owner == null || tracked.level.getServer() == null) {
            return null;
        }
        return tracked.level.getServer().getPlayerList().getPlayer(tracked.owner);
    }

    private static int maxParries() {
        return Math.max(1, NetherMaySquakeConfig.maxAnvilParries());
    }

    /** Drops marks for anvils that landed, broke, or were removed, and runs airborne damage. */
    public static void tick() {
        if (!TRACKED.isEmpty()) {
            Iterator<Map.Entry<Integer, Tracked>> iterator = TRACKED.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<Integer, Tracked> entry = iterator.next();
                Tracked tracked = entry.getValue();
                Entity entity = tracked.level.getEntity(entry.getKey());
                if (!(entity instanceof FallingBlockEntity anvil) || anvil.isRemoved() || !isAnvil(anvil)) {
                    iterator.remove();
                }
            }
        }

        tickAirborneAnvils();
    }

    /** Any moving falling anvil hurts mobs it touches in the air, from any side. */
    private static void tickAirborneAnvils() {
        if (AIRBORNE.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<Integer, ServerLevel>> iterator = AIRBORNE.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<Integer, ServerLevel> entry = iterator.next();
            ServerLevel level = entry.getValue();
            Entity entity = level.getEntity(entry.getKey());

            if (!(entity instanceof FallingBlockEntity anvil) || anvil.isRemoved() || !isAnvil(anvil)) {
                iterator.remove();
                long prefix = (long) entry.getKey().intValue() << 32;
                CONTACT_HITS.keySet().removeIf(key -> (key & 0xFFFFFFFF00000000L) == prefix);
                continue;
            }

            hitMobsInAir(anvil, level);
        }
    }

    private static void hitMobsInAir(FallingBlockEntity anvil, ServerLevel level) {
        Vec3 motion = anvil.getDeltaMovement();
        double speed = motion.length();

        if (anvil.onGround() || speed < 0.05D) {
            return;
        }

        // The box is swept along the current motion so a fast anvil cannot skip through a mob,
        // and widened so a hit from the side or from below counts the same as one from above.
        AABB box = anvil.getBoundingBox().expandTowards(motion).inflate(0.35D);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                target -> target.isAlive() && !target.isSpectator() && !(target instanceof Player));

        if (targets.isEmpty()) {
            return;
        }

        long now = level.getGameTime();
        float damage = (float) Mth.clamp(Math.max(speed * 10.0D, anvil.fallDistance * 2.0D), 4.0D, 40.0D);

        for (LivingEntity target : targets) {
            if (anvil.isRemoved()) {
                break;
            }

            long key = ((long) anvil.getId() << 32) | (target.getId() & 0xFFFFFFFFL);
            Long last = CONTACT_HITS.get(key);

            if (last != null && now - last < CONTACT_COOLDOWN_TICKS) {
                continue;
            }

            CONTACT_HITS.put(key, now);
            ServerPlayer owner = ownerOf(anvil);
            DamageSource source = DamageCompat.source(anvil, ModDamage.ANVIL, anvil, owner);
            ModDamage.dealUltraDamage(target, source, damage);
        }
    }

    public static void clear() {
        TRACKED.clear();
        AIRBORNE.clear();
        CONTACT_HITS.clear();
    }

    private static final class Tracked {
        private final ServerLevel level;
        private UUID owner;
        private int parries;
        private int hits;
        private long lastHitTick = -1L;

        private Tracked(ServerLevel level) {
            this.level = level;
        }
    }
}
