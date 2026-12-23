package com.offhandparry.parry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;
import com.offhandparry.compat.HealthBarCompat;
import com.offhandparry.compat.StyleMeterCompat;
import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.config.NetherMaySquakeConfig;
import dev.ultramovement.ModSounds;
import dev.ultramovement.survival.BloodHeal;
import com.offhandparry.net.ArmSelectPayload;
import com.offhandparry.net.KnuckleBlastPayload;
import com.offhandparry.net.ParryHitPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import com.nethermaysquake.network.Network;
import net.minecraftforge.server.ServerLifecycleHooks;

import org.joml.Vector3f;

/**
 * Server-side parry state. A parry is a short active window; if an attack lands on the player
 * during that window it is turned aside. Pressing the key is also a punch: it hits whatever is in
 * front for the arm's damage, shoves primed TNT away and boosts the player's own projectiles. The
 * offhand is thrown out in front of the player for the duration - no item is needed in it. Parried
 * projectiles are sent back at whoever fired them.
 *
 * <p>Each arm keeps its own cooldown, so punching with the other arm is how the delay between
 * presses is cancelled.</p>
 */
public final class ParryManager {
	/** How long a parry stays active after pressing the key (0.7s). */
	public static final int WINDOW_TICKS = 14;
	/** Hit-stop length, in server ticks (0.5s), when parrying in singleplayer. */
	private static final int FREEZE_TICKS = 10;
	/** Damage is ignored for this long after a successful parry, until the hit-stop ends. */
	private static final int PARRY_GUARD_TICKS = FREEZE_TICKS;
	/** Speed range for a reflected projectile, in blocks per tick. */
	private static final double MIN_REFLECT_SPEED = 1.6D;
	private static final double MAX_REFLECT_SPEED = 3.5D;
	/** Health restored by a successful parry, in health points (20 HP = 10 hearts). */
	private static final float PARRY_HEAL = 20.0F;
	/** Damage returned to a belowland mob whose instant-kill hit is parried: 20 hearts. */
	private static final float BELOWLAND_PARRY_DAMAGE = 40.0F;
	/** How far in front of the eyes the punch reaches, in blocks. */
	private static final double PUNCH_REACH = 2.6D;
	/** How close primed TNT must be to be caught by the swing. */
	private static final double SWING_REACH = 4.5D;
	/** Own shots are boosted to at least this speed, so a slow arrow actually speeds up. */
	private static final double MIN_BOOST_SPEED = 4.0D;
	private static final double MAX_BOOST_SPEED = 8.0D;
	private static final double BOOST_MULTIPLIER = 1.8D;
	/** Own shots older than this (5s) are forgotten rather than boosted. */
	private static final int SHOT_MEMORY_TICKS = 100;
	/** Minimum fuse a parried TNT is left with, so it actually flies instead of popping in place. */
	private static final int MIN_PARRY_FUSE = 20;
	/** Radius of the blast a boosted projectile leaves on impact. Blocks are never damaged. */
	private static final float BOOST_EXPLOSION_POWER = 1.4F;
	/** How long a parried TNT / boosted shot is remembered for the damage bonus. */
	private static final int BOOST_MEMORY_TICKS = 400;
	/** The shockwave only goes off if the punch button is still held this long after the punch (0.7s). */
	private static final int KNUCKLE_HOLD_TICKS = 14;
	/** The reload starts 0.5s after the shockwave, matching the client reload clip. */
	private static final int RELOAD_DELAY_TICKS = 10;
	/** How long the reload clip plays, in ticks (0.42s), matching the client animation. */
	private static final int RELOAD_ANIM_TICKS = 9;
	private static final int RELOAD_CUE_DELAY_TICKS = KNUCKLE_HOLD_TICKS + RELOAD_DELAY_TICKS;
	private static final double SHOCKWAVE_RADIUS = 3.0D;
	/** Health points the shockwave takes off (2 hearts). The player it belongs to is never hit. */
	private static final float SHOCKWAVE_DAMAGE = 4.0F;
	/** Only a nudge for heavy enemies; light and medium ones are launched upward. */
	private static final double SHOCKWAVE_KNOCKBACK = 0.25D;
	/** Upward speed the shockwave gives light and medium enemies. */
	private static final double SHOCKWAVE_LAUNCH = 0.6D;
	/** Horizontal speed a ground-based light or medium enemy is sent flying at by a heavy punch. */
	private static final double KNUCKLE_LAUNCH = 1.25D;

	private static final Vector3f PARRY_GOLD = new Vector3f(1.0F, 0.86F, 0.18F);
	private static final DustParticleOptions PARRY_SPARK = new DustParticleOptions(PARRY_GOLD, 1.2F);
	private static final DustParticleOptions SWING_SPARK = new DustParticleOptions(PARRY_GOLD, 0.7F);

	private static final Map<UUID, ParryState> STATES = new HashMap<>();
	/** Per-arm cooldown end, indexed by {@link ArmType#ordinal()}. */
	private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();
	/**
	 * Players whose knuckleblaster button is still down. One press throws one fist, and its cooldown
	 * is only started when the button comes back up.
	 */
	private static final Set<UUID> KNUCKLE_HELD = new HashSet<>();
	/** The arm each player has out, so other clients can paint it. */
	private static final Map<UUID, ArmType> SELECTED = new HashMap<>();
	/** Projectiles that have been parried but are turned around after the current tick. */
	private static final Map<Integer, Deflected> DEFLECTED = new HashMap<>();
	/** The last projectile each player fired, waiting to be boosted by a parry. */
	private static final Map<UUID, LastShot> LAST_SHOT = new HashMap<>();
	/** Primed TNT sent flying by a parry, so its blast can be scaled up. */
	private static final Map<Integer, Long> PARRIED_TNT = new HashMap<>();
	/** Projectiles turned around by a parry, so the multiplier applies to what they land on. */
	private static final Map<Integer, Long> REFLECTED = new HashMap<>();
	/** Projectiles boosted by a parry: they explode on impact and hit 1.5x as hard. */
	private static final Map<Integer, Projectile> BOOSTED_PROJECTILES = new HashMap<>();
	/**
	 * Knuckleblaster blasts still waiting on a held punch button. A list, not one per player: the arm
	 * comes back in 0.6s while the blast lands at 0.7s, so a second press can arrive first and used
	 * to cancel the blast it overlaps.
	 */
	private static final List<PendingBlast> PENDING_BLASTS = new ArrayList<>();
	/** Sounds scheduled for a later tick, such as the reload after a punch. */
	private static final List<Cue> CUES = new ArrayList<>();
	private static long tick;
	/** Guard so a parried attacker's own parry cannot bounce the damage back and forth. */
	private static boolean resolvingMelee;
	/** Server whose world is frozen for the parry hit-stop, if any. */
	private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> ENTITY_TAG_UNDEAD =
			net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
					new net.minecraft.resources.ResourceLocation("minecraft", "undead"));
	private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> ENTITY_TAG_ARTHROPOD =
			net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
					new net.minecraft.resources.ResourceLocation("minecraft", "arthropod"));
	private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> ENTITY_TAG_ZOMBIES =
			net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
					new net.minecraft.resources.ResourceLocation("minecraft", "zombies"));
	private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> ENTITY_TAG_SKELETONS =
			net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
					new net.minecraft.resources.ResourceLocation("minecraft", "skeletons"));
	private static MinecraftServer frozenServer;
	private static int freezeTicks;
	/** Per player, the tick until which all damage is ignored after a parry. */
	private static final Map<UUID, Long> PARRY_GUARD = new HashMap<>();
	/**
	 * Shared punch exhaustion meter: 2 points maximum. A punch needs at least 1 point. The Feedbacker
	 * spends 1 and the Knuckleblaster 1.5, so a heavy punch can push the meter below zero and lock
	 * both arms until it climbs back to 1. It regenerates at 1.25 points a second.
	 */
	private static final Map<UUID, Double> EXHAUSTION = new HashMap<>();
	/** Tick until which the Knuckleblaster's punch animation or shockwave reload keeps it locked. */
	private static final Map<UUID, Long> KNUCKLE_LOCK_UNTIL = new HashMap<>();
	/** A punch stored by swapping arms during its startup frames; the next swap back releases it. */
	private static final Map<UUID, ArmType> STORED_PUNCH = new HashMap<>();
	/** The tick and arm of each player's last punch, for punch storage. */
	private static final Map<UUID, Long> LAST_PUNCH_TICK = new HashMap<>();
	private static final Map<UUID, ArmType> LAST_PUNCH_ARM = new HashMap<>();

	private ParryManager() {
	}

	public static void requestParry(ServerPlayer player, ArmType arm) {
		ParryState state = STATES.computeIfAbsent(player.getUUID(), uuid -> new ParryState());
		long[] cooldowns = COOLDOWNS.computeIfAbsent(player.getUUID(),
				uuid -> new long[ArmType.values().length]);
		dropStaleWindow(state, cooldowns);

		UUID id = player.getUUID();
		boolean stored = STORED_PUNCH.get(id) == arm;

		if (stored) {
			// Punch storage: a punch stored during its startup frames releases instantly, ignoring
			// both the exhaustion meter and any animation lockout.
			STORED_PUNCH.remove(id);
			if (arm.knuckleblaster()) {
				KNUCKLE_HELD.add(id);
			}
		} else {
			// The shared exhaustion meter must be at or above the 1 point threshold to punch at all.
			if (exhaustion(player) < ArmType.EXHAUSTION_THRESHOLD) {
				return;
			}

			if (arm.knuckleblaster()) {
				// The knuckleblaster stays out until its button is let go: holding it is one punch.
				if (!KNUCKLE_HELD.add(id)) {
					return;
				}
				if (tick < KNUCKLE_LOCK_UNTIL.getOrDefault(id, 0L)) {
					KNUCKLE_HELD.remove(id);
					return;
				}
			} else {
				// Reload cancel: a Feedbacker punch skips the Knuckleblaster's reload animation.
				KNUCKLE_LOCK_UNTIL.remove(id);
			}

			double cost = arm.knuckleblaster()
					? ArmType.EXHAUSTION_KNUCKLE_COST : ArmType.EXHAUSTION_FEEDBACKER_COST;
			EXHAUSTION.put(id, Math.max(-0.5D, exhaustion(player) - cost));
		}

		// A punch with either fist cuts a hooked whiplash loose.
		cancelWhiplash(player);

		// The knuckleblaster only parries when the config asks it to. When it does not, its punch
		// leaves whatever window the feedbacker opened alone instead of closing it.
		if (canParryWith(arm)) {
			state.activeUntil = tick + WINDOW_TICKS;
		}

		select(player, arm);

		ServerLevel level = (ServerLevel) player.level();
		Vec3 look = player.getViewVector(1.0F);

		// Throw the offhand out in front of the player; the client plays the punch clip.
		player.swing(InteractionHand.OFF_HAND, true);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK,
				player.getX() + look.x * 0.8, player.getY() + 1.1, player.getZ() + look.z * 0.8,
				1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(SWING_SPARK,
				player.getX() + look.x * 0.6, player.getY() + 1.0, player.getZ() + look.z * 0.6,
				3, 0.1, 0.1, 0.1, 0.0);

		// The same swing is a punch, and can send TNT and your own shots on their way.
		boolean connected = punch(player, look, arm, state);
		// A stored punch that was released for free cannot seed another stored punch.
		if (!stored) {
			LAST_PUNCH_TICK.put(id, tick);
			LAST_PUNCH_ARM.put(id, arm);
		}

		// Ethan Prime's fake TNT serpent: parried it heals and bursts back at him.
		if (!arm.knuckleblaster() && BelowlandCompat.tryParryEthanSerpent(player, look)) {
			connected = true;
		}

		if (arm.knuckleblaster()) {
			// Its own heavy swoosh. The direct punch and the blast both shatter glass in front.
			breakGlassInFront(level, player, look);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					OffhandParry.KNUCKLE_PUNCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
			if (!connected && blockInFront(player, look)) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						OffhandParry.BLOCK_PUNCH_KNUCKLEBLASTER.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
			}
			PENDING_BLASTS.add(new PendingBlast(player, tick + KNUCKLE_HOLD_TICKS));
			CUES.add(new Cue(player, tick + RELOAD_CUE_DELAY_TICKS, OffhandParry.KNUCKLE_RELOAD.get()));
		} else if (!connected) {
			if (blockInFront(player, look)) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						OffhandParry.BLOCK_PUNCH_FEEDBACKER.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
			} else {
				level.playSound(null, player.getX(), player.getY(), player.getZ(),
						OffhandParry.PUNCH_SOUND.get(), SoundSource.PLAYERS, 0.8F,
						0.95F + player.getRandom().nextFloat() * 0.1F);
			}
		}

		// Only the feedbacker turns things onward; the knuckleblaster spends its swing on the blast.
		if (!arm.knuckleblaster()) {
			boostPrimedTnt(level, player, look);
			boostLastShot(level, player, look);
		}
	}

	/**
	 * A deliberate arm swap. Swapping away during the startup frames of a punch stores it, and
	 * swapping back to an arm with a stored punch releases it at once when a mob is in reach.
	 */
	public static void requestSwap(ServerPlayer player, ArmType arm) {
		ArmType current = selected(player);
		if (arm == current) {
			return;
		}
		UUID id = player.getUUID();
		Long lastAt = LAST_PUNCH_TICK.get(id);
		ArmType lastArm = LAST_PUNCH_ARM.get(id);
		if (lastAt != null && lastArm == current && tick - lastAt <= 3
				&& !STORED_PUNCH.containsKey(id)) {
			STORED_PUNCH.put(id, current);
			// Cleared so the same punch cannot be stored twice in a row.
			LAST_PUNCH_TICK.remove(id);
			LAST_PUNCH_ARM.remove(id);
		}
		// Reload cancel: swapping arms skips the Knuckleblaster's reload animation.
		KNUCKLE_LOCK_UNTIL.remove(id);
		if (STORED_PUNCH.get(id) == arm) {
			Vec3 look = player.getViewVector(1.0F).normalize();
			if (findTarget(player, look) != null) {
				requestParry(player, arm);
				return;
			}
		}
		select(player, arm);
	}

	/** Resets the punch meter and pending arm state when a player respawns. */
	public static void resetOnRespawn(ServerPlayer player) {
		UUID id = player.getUUID();
		EXHAUSTION.remove(id);
		KNUCKLE_LOCK_UNTIL.remove(id);
		STORED_PUNCH.remove(id);
		LAST_PUNCH_TICK.remove(id);
		LAST_PUNCH_ARM.remove(id);
		KNUCKLE_HELD.remove(id);
		PENDING_BLASTS.removeIf(blast -> blast.player() == player);
		CUES.removeIf(cue -> cue.player() == player);
		LAST_SHOT.remove(id);
	}

	/** Current punch exhaustion meter, 2 at rest. */
	private static double exhaustion(ServerPlayer player) {
		return EXHAUSTION.computeIfAbsent(player.getUUID(), id -> ArmType.EXHAUSTION_MAX);
	}

	/** Regenerates every player's punch meter at 1.25 points a second, up to 2. */
	private static void regenExhaustion() {
		for (Map.Entry<UUID, Double> entry : EXHAUSTION.entrySet()) {
			double value = entry.getValue() + ArmType.EXHAUSTION_REGEN_PER_TICK;
			entry.setValue(Math.min(ArmType.EXHAUSTION_MAX, value));
		}
	}

	/**
	 * True for a boss (vanilla or modded), a Belowland entity, Ethan, Pheely, or The Broken Script's
	 * Integrity, Circuit and Fractured. These are never killed in one hit by a melee parry.
	 * Detection uses entity types, code structure and the boss bar, never max health or custom names.
	 */
	private static boolean isBossLike(LivingEntity entity) {
		if (HealthBarCompat.hasBossBar(entity)) {
			return true;
		}
		if (BelowlandCompat.isBelowlandEntity(entity) || BelowlandCompat.isPhaseTwoEthan(entity)
				|| com.nethermaysquake.compat.SisyphusPrime.isPheely(entity)) {
			return true;
		}
		ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		if (id != null) {
			String path = id.getPath();
			if ("thebrokenscript".equals(id.getNamespace())
					&& (path.contains("integrity") || path.contains("circuit")
							|| path.contains("fractured"))) {
				return true;
			}
			// A whole word "boss" in the entity ID, such as "boss" or "foo_boss" (not "embossed").
			if (path.equals("boss") || path.startsWith("boss_") || path.endsWith("_boss")
					|| path.contains("_boss_")) {
				return true;
			}
		}
		return false;
	}

	/** Puts a melee attacker down on the spot, bypassing damage reduction such as a mind's armour. */
	private static void killWithParry(ServerPlayer player, LivingEntity attacker) {
		resolvingMelee = true;
		try {
			DamageSource riposte = ModDamage.of(player, ModDamage.RIPOSTE);
			float lethal = Math.max(1000.0F, attacker.getMaxHealth() * 4.0F);
			ModDamage.dealUltraDamage(attacker, riposte, lethal);
			if (attacker.isAlive()) {
				attacker.setHealth(0.0F);
				attacker.die(riposte);
			}
		} finally {
			resolvingMelee = false;
		}
	}

	/**
	 * Mobs that always die to one parry: Belowland's Corrupted Minds except the 50 HP armoured one,
	 * and The Broken Script's Sub Anomaly 1 and every Null type (including the Deceiver).
	 */
	private static boolean isOneHitParryMob(LivingEntity entity) {
		if (BelowlandCompat.isOneHitParryCorruptedMind(entity)) {
			return true;
		}
		ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		if (id != null && "thebrokenscript".equals(id.getNamespace())) {
			String path = id.getPath();
			return "sub_anomaly_1".equals(path) || "deceiver".equals(path)
					|| path.startsWith("null");
		}
		return false;
	}

	/** True for basic melee mobs that a parry should kill outright, modded ones included. */
	private static boolean isBasicMob(LivingEntity entity) {
		if (isBossLike(entity)) {
			return false;
		}
		EntityType<?> type = entity.getType();
		if (type.is(ENTITY_TAG_UNDEAD) || type.is(ENTITY_TAG_ARTHROPOD)
				|| type.is(ENTITY_TAG_ZOMBIES) || type.is(ENTITY_TAG_SKELETONS)) {
			return true;
		}
		ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
		if (id == null) {
			return false;
		}
		String path = id.getPath();
		return path.contains("zombie") || path.contains("spider") || path.contains("skeleton")
				|| path.contains("creeper") || path.contains("husk") || path.contains("drowned")
				|| path.contains("stray") || path.contains("bogged") || path.contains("silverfish")
				|| path.contains("endermite") || path.contains("slime") || path.contains("phantom");
	}

	/** The arm a player has out, and telling everyone who can see them about it. */
	public static void select(ServerPlayer player, ArmType arm) {
		if (SELECTED.put(player.getUUID(), arm) != arm) {
			Network.sendToTracking(player,
					new ArmSelectPayload(player.getUUID(), arm));
		}
	}

	public static ArmType selected(ServerPlayer player) {
		return SELECTED.getOrDefault(player.getUUID(), ArmType.FEEDBACKER);
	}

	/** Sends one player's arm to somebody who just started being able to see them. */
	public static void sendSelection(ServerPlayer viewer, ServerPlayer target) {
		Network.sendToPlayer(viewer, new ArmSelectPayload(target.getUUID(), selected(target)));
	}

	public static boolean isParrying(Player player) {
		ParryState state = STATES.get(player.getUUID());

		if (state == null) {
			return false;
		}

		dropStaleWindow(state, COOLDOWNS.get(player.getUUID()));

		return tick < state.activeUntil;
	}

	/**
	 * A window or cooldown ending further away than it can possibly last was left over from an
	 * earlier session, when the tick counter was at a different point. Closing it keeps a parry from
	 * being open on its own right after joining.
	 */
	private static void dropStaleWindow(ParryState state, long[] cooldowns) {
		if (state.activeUntil - tick > WINDOW_TICKS) {
			state.activeUntil = 0L;
		}

		if (cooldowns == null) {
			return;
		}

		for (int i = 0; i < cooldowns.length; i++) {
			if (cooldowns[i] - tick > ArmType.byOrdinal(i).cooldownTicks()) {
				cooldowns[i] = 0L;
			}
		}
	}

	/** A player joining gets a fresh window: nothing from an earlier session may still be open. */
	public static void forgetPlayer(ServerPlayer player) {
		STATES.remove(player.getUUID());
		COOLDOWNS.remove(player.getUUID());
		SELECTED.remove(player.getUUID());
		PENDING_BLASTS.removeIf(blast -> blast.player() == player);
		CUES.removeIf(cue -> cue.player() == player);
		KNUCKLE_HELD.remove(player.getUUID());
		LAST_SHOT.remove(player.getUUID());
		PARRY_GUARD.remove(player.getUUID());
		EXHAUSTION.remove(player.getUUID());
		KNUCKLE_LOCK_UNTIL.remove(player.getUUID());
		STORED_PUNCH.remove(player.getUUID());
		LAST_PUNCH_TICK.remove(player.getUUID());
		LAST_PUNCH_ARM.remove(player.getUUID());
		WhiplashManager.forgetPlayer(player);
	}

	/**
	 * True when a point is in the horizontal half the player is facing. An attack from behind the
	 * player cannot be parried.
	 */
	public static boolean isInFront(Player player, double x, double z) {
		Vec3 look = player.getViewVector(1.0F);
		double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
		double dx = x - player.getX();
		double dz = z - player.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (lookLength < 1.0E-4D || distance < 1.0E-4D) {
			return true;
		}
		return (look.x * dx + look.z * dz) / (lookLength * distance) >= 0.0D;
	}

	/** True right after a successful parry: no damage applies until the hit-stop is over. */
	public static boolean isParryGuarded(ServerPlayer player) {
		Long until = PARRY_GUARD.get(player.getUUID());

		if (until == null) {
			return false;
		}

		if (tick >= until) {
			PARRY_GUARD.remove(player.getUUID());
			return false;
		}

		return true;
	}

	private static void guardParry(ServerPlayer player) {
		PARRY_GUARD.put(player.getUUID(), tick + PARRY_GUARD_TICKS);
	}

	/** True while a projectile is already parried and waiting to be turned around. */
	public static boolean isDeflected(Projectile projectile) {
		return DEFLECTED.containsKey(projectile.getId());
	}

	/**
	 * Called for a projectile that is about to hit {@code player}. Consumes the parry and
	 * queues the projectile to be sent back if the parry window is open.
	 *
	 * <p>Nothing here may touch the level: this runs from {@code canHitEntity}, which is called
	 * while the level iterates its entity sections, and removing an entity there throws a
	 * {@link java.util.ConcurrentModificationException} for the next arrow passing nearby.</p>
	 *
	 * @return true if the parry caught the projectile
	 */
	public static boolean tryDeflect(ServerPlayer player, Projectile projectile) {
		if (isDeflected(projectile)) {
			return true;
		}

		ParryState state = STATES.get(player.getUUID());

		if (state == null) {
			return false;
		}

		dropStaleWindow(state, COOLDOWNS.get(player.getUUID()));

		if (tick >= state.activeUntil || projectile.isRemoved()) {
			return false;
		}

		// Own shots are boosted on the swing itself, not bounced back at their owner.
		if (projectile.getOwner() == player) {
			return false;
		}

		// A shot arriving from behind the player cannot be parried.
		if (!isInFront(player, projectile.getX(), projectile.getZ())) {
			return false;
		}

		consume(state);
		guardParry(player);
		DEFLECTED.put(projectile.getId(), new Deflected(player, projectile, projectile.getOwner(),
				projectile.getX(), projectile.getY(), projectile.getZ()));
		return true;
	}

	/**
	 * Called for a melee hit from {@code attacker}. Consumes the parry, shoves the attacker
	 * back, returns the full incoming damage to it and lets the caller cancel the damage.
	 *
	 * @param damage the damage the melee hit would have dealt
	 * @return true if the parry caught the attack
	 */
	public static boolean tryDeflectMelee(ServerPlayer player, LivingEntity attacker, float damage) {
		ParryState state = STATES.get(player.getUUID());

		if (resolvingMelee || state == null || tick >= state.activeUntil) {
			return false;
		}

		if (attacker == player || attacker.isRemoved() || !attacker.isAlive()) {
			return false;
		}

		// An attack from behind the player cannot be parried.
		if (!isInFront(player, attacker.getX(), attacker.getZ())) {
			return false;
		}

		// A hit that came through a fence, slab or wall is not something you can parry.
		if (!player.hasLineOfSight(attacker)) {
			return false;
		}

		consume(state);

		Vec3 away = attacker.position().subtract(player.position());

		if (away.lengthSqr() > 1.0E-4) {
			// knockback() subtracts the vector it is given, so hand it the opposite of "away"
			// to actually push the attacker back.
			attacker.knockback(0.55, -away.x, -away.z);
		}

		if (damage > 0.0F && (isBasicMob(attacker) || isOneHitParryMob(attacker))) {
			// A parried zombie, spider and their variants (modded ones included), a non-armoured
			// Corrupted Mind, Sub Anomaly 1 or a Null mob dies in one hit.
			killWithParry(player, attacker);
		} else if (damage > 0.0F) {
			resolvingMelee = true;

			try {
				// Belowland's instant-kill hits return a flat 20 hearts instead of the lethal
				// number, so the parry cannot overflow and kill the mob outright.
				float riposte = BelowlandCompat.isBelowlandEntity(attacker)
						? BELOWLAND_PARRY_DAMAGE
						: (float) (damage * NetherMaySquakeConfig.parryDamageMultiplier());
				ModDamage.dealUltraDamage(attacker, ModDamage.of(player, ModDamage.RIPOSTE), riposte);
			} finally {
				resolvingMelee = false;
			}
		}

		BelowlandCompat.onEthanPrimeParried(attacker);
		BelowlandCompat.onPheelyPrimeParried(attacker);
		parryEffects(player, attacker.getX(), attacker.getEyeY() - 0.2, attacker.getZ(), false);
		return true;
	}

	/**
	 * A parry spent on one of Pheely Prime's charge or cast windows (the glint throw or the
	 * explosion wind-up) heals and flashes like any other parry within reach.
	 */
	public static boolean pheelyParryReward(ServerPlayer player, double x, double y, double z) {
		ParryState state = STATES.get(player.getUUID());
		if (resolvingMelee || state == null || tick >= state.activeUntil) {
			return false;
		}
		if (!isInFront(player, x, z)) {
			return false;
		}
		consume(state);
		parryEffects(player, x, y, z, false);
		return true;
	}

	/**
	 * A mace hit landing on a mob that is flashing the yellow parry warning takes the telegraphed
	 * attack away, like a parry taken with the mace instead of the offhand arm. It gives the
	 * same +PARRY style bonus and heals like any other parry, but the mace's own hit-stop is left
	 * to the landed mace hit.
	 *
	 * @return true if the mob was showing the yellow warning and its attack was cancelled
	 */
	public static boolean tryMaceParry(ServerPlayer player, LivingEntity target) {
		if (player == null || target == null || target == player
				|| !com.nethermaysquake.compat.MaceCompat.isMace(player.getMainHandItem())
				|| !isInFront(player, target.getX(), target.getZ())) {
			return false;
		}

		boolean disarmed = false;

		if (target instanceof Mob mob && ProjectileWindup.disarm(mob)) {
			disarmed = true;
		}

		if (target instanceof Creeper creeper && ExplosionTelegraph.disarm(creeper)) {
			disarmed = true;
		}

		if (!disarmed) {
			return false;
		}

		ServerLevel level = (ServerLevel) player.level();

		if (player.getHealth() < player.getMaxHealth()) {
			player.heal(PARRY_HEAL);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					ModSounds.HP_GET.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
		}

		level.playSound(null, target.getX(), target.getEyeY() - 0.2D, target.getZ(),
				OffhandParry.PARRY_SOUND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
		level.sendParticles(PARRY_SPARK, target.getX(), target.getEyeY() - 0.2D, target.getZ(),
				18, 0.3, 0.3, 0.3, 0.02);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getEyeY() - 0.2D,
				target.getZ(), 10, 0.25, 0.25, 0.25, 0.12);
		level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getEyeY() - 0.2D,
				target.getZ(), 4, 0.15, 0.15, 0.15, 0.04);

		StyleMeterCompat.onParry(player);
		return true;
	}

	/**
	 * Belowland's instant-kill attacks that carry no attacker entity (Bananaman, Enmazed, Stardial)
	 * and the lethal hits of its mobs. A parry cancels the hit and spends the window; a stardial is
	 * flashed as if hit by an eyeflare instead of being hurt.
	 */
	public static boolean tryDeflectBelowland(ServerPlayer player, DamageSource source, float amount) {
		ParryState state = STATES.get(player.getUUID());

		if (resolvingMelee || state == null || tick >= state.activeUntil) {
			return false;
		}

		if (!BelowlandCompat.isParryableAttack(source, player)) {
			return false;
		}

		// A belowland hit that names its source entity cannot be parried from behind.
		Entity origin = source.getDirectEntity() != null ? source.getDirectEntity() : source.getEntity();
		if (origin != null && origin != player && !isInFront(player, origin.getX(), origin.getZ())) {
			return false;
		}

		consume(state);
		BelowlandCompat.grantParryGrace(player);

		if (BelowlandCompat.isStardialType(source)) {
			if (!BelowlandCompat.flashStardials(player)) {
				LivingEntity nearby = BelowlandCompat.nearestBelowlandMob(player, 12.0D);
				if (nearby != null) {
					BelowlandCompat.flashStardialEntity(nearby);
				}
			}
		}

		Entity direct = source.getDirectEntity();
		if (!(direct instanceof LivingEntity)) {
			direct = source.getEntity();
		}
		LivingEntity attacker = direct instanceof LivingEntity living && living != player && living.isAlive()
				? living : null;

		if (attacker == null && !BelowlandCompat.isStardialType(source)
				&& BelowlandCompat.isBelowlandAttack(source)) {
			attacker = BelowlandCompat.nearestBelowlandMob(player, 12.0D);
		}

		if (attacker != null) {
			Vec3 away = attacker.position().subtract(player.position());
			if (away.lengthSqr() > 1.0E-4) {
				attacker.knockback(0.55, -away.x, -away.z);
			}
			if (amount > 0.0F) {
				if (isOneHitParryMob(attacker)) {
					killWithParry(player, attacker);
				} else {
					resolvingMelee = true;
					try {
						ModDamage.dealUltraDamage(attacker, ModDamage.of(player, ModDamage.RIPOSTE), BELOWLAND_PARRY_DAMAGE);
					} finally {
						resolvingMelee = false;
					}
				}
			}
			parryEffects(player, attacker.getX(), attacker.getEyeY() - 0.2, attacker.getZ(), false);
		} else {
			parryEffects(player, player.getX(), player.getEyeY() - 0.2, player.getZ(), true);
		}

		return true;
	}

	/** Rewards a parried Ethan Prime serpent: heals, flashes and spends the window. */
	public static void parrySerpentReward(ServerPlayer player, double x, double y, double z) {
		if (!isInFront(player, x, z)) {
			return;
		}
		ParryState state = STATES.get(player.getUUID());
		if (state != null) {
			consume(state);
		}
		parryEffects(player, x, y, z, true);
	}

	/** A stardial kill was parried: cancel the kill, flash the stardial and spend the parry. */
	public static boolean parryBelowlandStardial(ServerPlayer player, Entity stardial) {
		ParryState state = STATES.get(player.getUUID());

		if (resolvingMelee || state == null || tick >= state.activeUntil) {
			return false;
		}

		if (!isInFront(player, stardial.getX(), stardial.getZ())) {
			return false;
		}

		consume(state);
		BelowlandCompat.grantParryGrace(player);
		BelowlandCompat.flashStardialEntity(stardial);
		parryEffects(player, stardial.getX(), stardial.getEyeY() - 0.2, stardial.getZ(), false);
		return true;
	}

	/** Remaining ticks of a multi-tick belowland instant kill after one of its hits was parried. */
	public static boolean tryBelowlandAfterglow(ServerPlayer player, DamageSource source) {
		return BelowlandCompat.consumeParryGrace(player, source);
	}

	/**
	 * A falling anvil caught by the parry window: the hit is cancelled and the anvil bounces up,
	 * starting or continuing its parried chain.
	 */
	public static boolean tryDeflectAnvil(ServerPlayer player, FallingBlockEntity anvil, float amount) {
		ParryState state = STATES.get(player.getUUID());

		if (resolvingMelee || state == null || tick >= state.activeUntil) {
			return false;
		}

		if (!AnvilParry.isAnvil(anvil) || !isInFront(player, anvil.getX(), anvil.getZ())) {
			return false;
		}

		consume(state);
		AnvilParry.parry(player, anvil, true);
		anvilParryEffects(player, anvil);
		return true;
	}

	/** White flash, sound, heal and style bonus for a parried anvil. */
	static void anvilParryEffects(ServerPlayer player, FallingBlockEntity anvil) {
		parryEffects(player, anvil.getX(), anvil.getY() + anvil.getBbHeight() * 0.5D,
				anvil.getZ(), false);
	}

	/**
	 * A parry window catches a falling anvil that is coming down on the player, even before it lands
	 * and hurts them, and bounces it back up.
	 */
	private static void parryFallingAnvils() {
		if (STATES.isEmpty()) {
			return;
		}

		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();

		if (server == null) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ParryState state = STATES.get(player.getUUID());

			if (state == null || tick >= state.activeUntil) {
				continue;
			}

			AABB area = player.getBoundingBox().inflate(1.0D, 2.0D, 1.0D);
			List<FallingBlockEntity> anvils = player.level().getEntitiesOfClass(FallingBlockEntity.class,
					area, anvil -> AnvilParry.isAnvil(anvil)
							&& isInFront(player, anvil.getX(), anvil.getZ()));

			if (anvils.isEmpty()) {
				continue;
			}

			consume(state);
			FallingBlockEntity anvil = anvils.get(0);
			AnvilParry.parry(player, anvil, true);
			anvilParryEffects(player, anvil);
		}
	}

	/** Freezes the singleplayer world for a mace hit-stop, matching the client freeze frame. */
	public static void freezeForMaceHit(ServerPlayer player) {
		freezeForHitStop(player);
	}

	/**
	 * Called for explosion damage. Only parryable when {@link NetherMaySquakeConfig#parryExplosions()}
	 * is enabled (it is off by default).
	 *
	 * @return true if the parry caught the blast
	 */
	public static boolean tryDeflectExplosion(ServerPlayer player, DamageSource source) {
		if (!NetherMaySquakeConfig.parryExplosions()) {
			return false;
		}

		ParryState state = STATES.get(player.getUUID());

		if (state == null || tick >= state.activeUntil) {
			return false;
		}

		Vec3 at = source == null ? null : source.getSourcePosition();
		if (at != null && !isInFront(player, at.x, at.z)) {
			return false;
		}

		consume(state);
		parryEffects(player, player.getX(), player.getEyeY() - 0.2, player.getZ(), true);
		return true;
	}

	private static void consume(ParryState state) {
		state.activeUntil = 0L;
	}

	/**
	 * The swing's hit: whatever living thing is in front of the player takes the arm's damage. The
	 * knuckleblaster also knocks a raised shield out of the way; its blast is armed separately, on
	 * the held button.
	 *
	 * @return true if the punch connected
	 */
	private static boolean punch(ServerPlayer player, Vec3 look, ArmType arm, ParryState state) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 direction = look.normalize();
		LivingEntity target = findTarget(player, direction);

		if (target == null) {
			return false;
		}

		// A raised shield does not stop the knuckleblaster: it knocks the guard wide open.
		if (arm.knuckleblaster() && target.isBlocking()) {
			if (target instanceof Player victim) {
				victim.disableShield(true);
			} else {
				target.stopUsingItem();
			}
			StyleMeterCompat.onGuardBreak(player);
		}

		boolean connected = ModDamage.dealUltraDamage(target, ModDamage.of(player, ModDamage.PUNCH), arm.punchDamage());

		if (connected) {
			// Blood healing: a fatal Knuckleblaster punch gives 120 HP; any other punch heals by
			// the part it struck (torso 10, limb 20, critical or no weak point 30).
			if (arm.knuckleblaster() && target.isDeadOrDying()) {
				BloodHeal.healTarget(player, target, BloodHeal.FATAL);
			} else {
				BloodHeal.healTarget(player, target, BloodHeal.punchAmount(player, target));
			}
			if (arm.knuckleblaster()) {
				if (!target.onGround()) {
					// Corpse launching: an airborne target is driven down into the ground. The fall
					// distance is enough to kill a basic mob but is capped so bosses survive it.
					target.setDeltaMovement(target.getDeltaMovement().x * 0.2D, -1.6D,
							target.getDeltaMovement().z * 0.2D);
					float fall = Math.min(40.0F, Math.max(12.0F, target.getMaxHealth() * 1.2F));
					target.fallDistance = Math.max(target.fallDistance, fall);
				} else if (target.getBbHeight() <= 2.0F) {
					// Ground-based medium and lighter enemies are sent flying away from the player.
					target.setDeltaMovement(direction.x * KNUCKLE_LAUNCH, 0.35D,
							direction.z * KNUCKLE_LAUNCH);
				} else {
					target.knockback(arm.knockback(), -direction.x, -direction.z);
				}
				target.hasImpulse = true;
				target.hurtMarked = true;
			} else {
				// knockback() subtracts its vector, so negate the aim direction to push the target away.
				target.knockback(arm.knockback(), -direction.x, -direction.z);
			}

			level.playSound(null, target.getX(), target.getEyeY(), target.getZ(),
					(arm.knuckleblaster() ? OffhandParry.KNUCKLE_MOB_HIT : OffhandParry.PUNCH_MOB).get(),
					SoundSource.PLAYERS, 1.0F, 1.0F);
			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getEyeY() - 0.1D,
					target.getZ(), 4, 0.15, 0.15, 0.15, 0.05);
		}

		// The parryable flash means the mob's shot is already in its hand: a punch that lands
		// during the windup takes the attack away before it is ever fired, which is the parry the
		// indicator was asking for - struck early rather than waited out.
		boolean parried = canParryWith(arm) && target instanceof Mob mob
				&& ProjectileWindup.disarm(mob);

		// A plain punch on a tall mob or one with a health bar is +DISRESPECT; disarming a parry
		// is still a parry and does not count.
		if (connected && !parried && !(target instanceof Player)
				&& (target.getBbHeight() > 2.0F || HealthBarCompat.hasHealthBar(target))) {
			StyleMeterCompat.onDisrespect(player);
		}

		if (parried) {
			// Spent: one punch is one parry, whether the hit was turned aside on its way in or
			// taken out of the mob's hands before it left.
			consume(state);
			parryEffects(player, target.getX(), target.getEyeY() - 0.2, target.getZ(), false);
		}

		return connected || parried;
	}

	/** The knuckleblaster only parries when the config says so; the feedbacker always does. */
	private static boolean canParryWith(ArmType arm) {
		return !arm.knuckleblaster() || NetherMaySquakeConfig.knuckleblasterParry();
	}

	/** True for any glass block, including stained glass, panes and modded glass. */
	private static boolean isGlass(BlockState state) {
		if (state.is(BlockTags.IMPERMEABLE)) {
			return true;
		}
		ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return id != null && id.getPath().contains("glass");
	}

	/** Shatters every glass block the Knuckleblaster punch's reach touches. */
	private static void breakGlassInFront(ServerLevel level, ServerPlayer player, Vec3 look) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = look.normalize();
		Set<BlockPos> seen = new HashSet<>();
		for (double d = 0.4D; d <= PUNCH_REACH; d += 0.25D) {
			BlockPos pos = BlockPos.containing(eye.x + dir.x * d, eye.y + dir.y * d, eye.z + dir.z * d);
			if (seen.add(pos) && isGlass(level.getBlockState(pos)) && level.mayInteract(player, pos)) {
				level.destroyBlock(pos, true, player);
			}
		}
	}

	/** Shatters every glass block inside a sphere around the Knuckleblaster shockwave. */
	private static void breakGlassInRadius(ServerLevel level, ServerPlayer player, Vec3 centre,
			double radius) {
		int r = (int) Math.ceil(radius);
		BlockPos c = BlockPos.containing(centre);
		double limit = (radius + 0.5D) * (radius + 0.5D);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (Vec3.atCenterOf(pos).distanceToSqr(centre) > limit) {
				continue;
			}
			if (isGlass(level.getBlockState(pos)) && level.mayInteract(player, pos)) {
				level.destroyBlock(pos, true, player);
			}
		}
	}

	/** True when a punch that caught no mob still struck a block in front of the player. */
	private static boolean blockInFront(ServerPlayer player, Vec3 look) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(look.normalize().scale(PUNCH_REACH));
		BlockHitResult hit = level.clip(new ClipContext(eye, end,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK;
	}

	/** The closest thing in reach that the player can actually see, or null. */
	private static LivingEntity findTarget(ServerPlayer player, Vec3 direction) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		LivingEntity target = null;
		double closest = Double.MAX_VALUE;

		AABB area = player.getBoundingBox().inflate(PUNCH_REACH + 1.0D);

		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
			Vec3 to = candidate.getBoundingBox().getCenter().subtract(eye);
			double distance = to.length();

			if (distance > PUNCH_REACH + candidate.getBbWidth() * 0.5D) {
				continue;
			}

			if (distance > 1.0E-4 && to.normalize().dot(direction) < 0.4D) {
				continue;
			}

			// No punching through fences, slabs, walls or any other block.
			if (!player.hasLineOfSight(candidate)) {
				continue;
			}

			if (distance < closest) {
				closest = distance;
				target = candidate;
			}
		}

		return target;
	}

	/**
	 * The knuckleblaster's blast, 0.7s after the fist: everything around the impact point that is
	 * not the owner takes a little damage and a shove. Nothing breaks, and the player is untouched.
	 */
	private static void detonate(ServerPlayer player) {
		if (player.isRemoved() || !(player.level() instanceof ServerLevel level)) {
			return;
		}

		// The fist is still out where it was thrown, so the blast goes off where the player is
		// looking now rather than where a mob happened to be a second ago.
		Vec3 look = player.getViewVector(1.0F).normalize();
		LivingEntity struck = findTarget(player, look);
		Vec3 centre = struck == null
				? player.getEyePosition().add(look.scale(1.4D))
				: struck.getBoundingBox().getCenter();
		AABB area = new AABB(centre, centre).inflate(SHOCKWAVE_RADIUS + 1.0D);

		// Blood healing from the shockwave: 3 HP for every enemy hit at point-blank range,
		// capped at 15 HP for one shockwave.
		float shockwaveHeal = 0.0F;
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area,
				entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
			Vec3 to = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D).subtract(centre);

			if (to.length() > SHOCKWAVE_RADIUS + entity.getBbWidth() * 0.5D) {
				continue;
			}

			// The shockwave also shatters raised shields, like the direct punch.
			if (entity.isBlocking()) {
				if (entity instanceof Player victim) {
					victim.disableShield(true);
				} else {
					entity.stopUsingItem();
				}
				StyleMeterCompat.onGuardBreak(player);
			}

			boolean hit = ModDamage.dealUltraDamage(entity, ModDamage.of(player, ModDamage.SHOCKWAVE), SHOCKWAVE_DAMAGE);
			if (hit && BloodHeal.inRange(player, entity)) {
				shockwaveHeal += BloodHeal.SHOCKWAVE_PER_HIT;
			}

			Vec3 away = new Vec3(entity.getX() - centre.x, 0.0D, entity.getZ() - centre.z);
			boolean lightOrMedium = entity.getBbHeight() <= 2.0F;

			if (away.lengthSqr() > 1.0E-4) {
				away = away.normalize();
			}

			if (lightOrMedium) {
				// The shockwave launches light and medium enemies straight upward, with a little
				// of the blast's push to the side.
				entity.setDeltaMovement(away.x * SHOCKWAVE_KNOCKBACK, SHOCKWAVE_LAUNCH,
						away.z * SHOCKWAVE_KNOCKBACK);
				entity.hasImpulse = true;
				entity.hurtMarked = true;
				entity.fallDistance = 0.0F;
			} else if (away.lengthSqr() > 1.0E-4) {
				entity.knockback(SHOCKWAVE_KNOCKBACK, -away.x, -away.z);
			}
		}

		BloodHeal.heal(player, Math.min(BloodHeal.SHOCKWAVE_MAX, shockwaveHeal));

		// Both the punch and the blast shatter glass in their reach.
		breakGlassInRadius(level, player, centre, SHOCKWAVE_RADIUS);
		level.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y, centre.z,
				1, 0.0D, 0.0D, 0.0D, 0.0D);
		level.sendParticles(ParticleTypes.CLOUD, centre.x, centre.y, centre.z,
				26, 1.1D, 0.3D, 1.1D, 0.12D);
		level.sendParticles(SWING_SPARK, centre.x, centre.y, centre.z,
				14, 1.0D, 0.25D, 1.0D, 0.05D);
		level.playSound(null, centre.x, centre.y, centre.z, OffhandParry.KNUCKLE_BLAST.get(),
				SoundSource.PLAYERS, 0.8F, 1.0F);

		// The blast also throws anything still in the air back the way it came.
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, area,
				projectile -> !projectile.isRemoved() && projectile.getOwner() != player)) {
			if (projectile.position().distanceTo(centre) > SHOCKWAVE_RADIUS + 1.0D) {
				continue;
			}

			repel(player, projectile);
		}
	}

	/** Sends a projectile flying back at whoever fired it, now owned by the puncher. */
	private static void repel(ServerPlayer player, Projectile projectile) {
		Vec3 direction = null;
		Entity shooter = projectile.getOwner();

		if (shooter != null && !shooter.isRemoved() && shooter.isAlive()) {
			direction = new Vec3(shooter.getX() - projectile.getX(),
					shooter.getEyeY() - 0.2D - projectile.getY(),
					shooter.getZ() - projectile.getZ());
		}

		if (direction == null || direction.lengthSqr() < 1.0E-6D) {
			direction = projectile.getDeltaMovement().scale(-1.0D);
		}

		if (direction.lengthSqr() < 1.0E-6D) {
			return;
		}

		direction = direction.normalize();

		double speed = Math.max(MIN_REFLECT_SPEED,
				Math.min(MAX_REFLECT_SPEED, projectile.getDeltaMovement().length() * 1.6D));

		projectile.setOwner(player);
		projectile.setDeltaMovement(direction.scale(speed));
		projectile.hasImpulse = true;
		projectile.hurtMarked = true;
	}

	/** Plays sounds whose moment has come, at wherever the player is by then. */
	private static void flushCues() {
		if (CUES.isEmpty()) {
			return;
		}

		Iterator<Cue> cues = CUES.iterator();

		while (cues.hasNext()) {
			Cue cue = cues.next();

			if (tick < cue.at()) {
				continue;
			}

			cues.remove();
			ServerPlayer player = cue.player();

			if (player.isRemoved() || !(player.level() instanceof ServerLevel level)) {
				continue;
			}

			level.playSound(null, player.getX(), player.getY(), player.getZ(), cue.sound(),
					SoundSource.PLAYERS, 0.9F, 1.0F);
		}
	}

	/** Blasts whose button has been held long enough go off now. */
	private static void flushBlasts() {
		if (PENDING_BLASTS.isEmpty()) {
			return;
		}

		Iterator<PendingBlast> blasts = PENDING_BLASTS.iterator();

		while (blasts.hasNext()) {
			PendingBlast blast = blasts.next();

			if (tick < blast.at()) {
				continue;
			}

			blasts.remove();

			if (blast.player().isRemoved()) {
				continue;
			}

			Network.sendToPlayer(blast.player(), new KnuckleBlastPayload());
			// The arm is locked only while the reload animation plays. After that the shared
			// exhaustion meter decides when it can punch again.
			KNUCKLE_LOCK_UNTIL.put(blast.player().getUUID(),
					tick + RELOAD_DELAY_TICKS + RELOAD_ANIM_TICKS);
			detonate(blast.player());
		}
	}

	/**
	 * The button came up. The arm's cooldown starts here rather than on the press, so the shockwave
	 * (which lands 0.7s in) always falls inside it. If the blast never went off it is cancelled, and
	 * the reload clank with it.
	 */
	public static void releaseKnuckle(ServerPlayer player) {
		UUID id = player.getUUID();
		KNUCKLE_HELD.remove(id);

		// Only a blast still waiting on the button is called off; one that already went off still
		// has its longer reload running. A tap leaves the arm in its 0.87s punch animation.
		if (PENDING_BLASTS.removeIf(blast -> blast.player() == player)) {
			CUES.removeIf(cue -> cue.player() == player);
			long lock = KNUCKLE_LOCK_UNTIL.getOrDefault(id, 0L);
			KNUCKLE_LOCK_UNTIL.put(id, Math.max(lock, tick + ArmType.KNUCKLE_TAP_LOCK_TICKS));
		}
	}

	/**
	 * The whiplash key: it has its own 0.5s timer, which is short enough that it does not interfere
	 * with either fist, and it does not open or close a parry window.
	 */
	public static void requestWhiplash(ServerPlayer player) {
		long[] cooldowns = COOLDOWNS.computeIfAbsent(player.getUUID(),
				uuid -> new long[ArmType.values().length]);
		long now = tick;

		if (now < cooldowns[ArmType.WHIPLASH.ordinal()]) {
			return;
		}

		player.swing(InteractionHand.OFF_HAND, true);

		// A whiff has to fly its whole reach out and be reeled back in before the arm may throw
		// again, which is well past the cooldown a hit costs.
		int wait = WhiplashManager.fire(player);

		if (wait > 0) {
			cooldowns[ArmType.WHIPLASH.ordinal()] = now + wait;
		}
	}

	/**
	 * The whiplash key again while it is still out: the winch lets go on the spot, the chain goes,
	 * and the arm is ready to throw again immediately.
	 */
	public static void cancelWhiplash(ServerPlayer player) {
		// Only a whiplash that is hooked on something can be cancelled.
		if (!WhiplashManager.cancel(player)) {
			return;
		}

		long[] cooldowns = COOLDOWNS.computeIfAbsent(player.getUUID(),
				uuid -> new long[ArmType.values().length]);
		cooldowns[ArmType.WHIPLASH.ordinal()] = 0L;
	}

	/**
	 * The whiplash is home: the bob has touched the player, so the arm does not sit out the rest of
	 * its cooldown and can be thrown again at once.
	 */
	public static void whiplashHome(ServerPlayer player) {
		long[] cooldowns = COOLDOWNS.get(player.getUUID());

		if (cooldowns != null) {
			cooldowns[ArmType.WHIPLASH.ordinal()] = 0L;
		}
	}

	/**
	 * A lit TNT caught by the swing is knocked away in the direction the player is facing. Its fuse
	 * is stretched to a minimum so it has time to travel.
	 */
	private static void boostPrimedTnt(ServerLevel level, ServerPlayer player, Vec3 look) {
		Vec3 eye = player.getEyePosition();
		Vec3 direction = look.normalize();
		boolean caught = false;

		for (PrimedTnt tnt : level.getEntitiesOfClass(PrimedTnt.class,
				player.getBoundingBox().inflate(SWING_REACH + 1.0D))) {
			// Ethan Prime's serpent TNT is handled as its own parry, not a TNT swat.
			if (BelowlandCompat.isEthanSerpentTnt(tnt)) {
				continue;
			}
			Vec3 to = tnt.getBoundingBox().getCenter().subtract(eye);
			double distance = to.length();

			if (distance > SWING_REACH) {
				continue;
			}

			if (distance > 1.0E-4 && to.normalize().dot(direction) < 0.2D) {
				continue;
			}

			if (tnt.getFuse() < MIN_PARRY_FUSE) {
				tnt.setFuse(MIN_PARRY_FUSE);
			}

			tnt.setDeltaMovement(direction.scale(1.9D).add(0.0D, 0.25D, 0.0D));
			tnt.hasImpulse = true;
			tnt.hurtMarked = true;
			PARRIED_TNT.put(tnt.getId(), tick);
			caught = true;

			level.sendParticles(PARRY_SPARK, tnt.getX(), tnt.getY() + 0.4D, tnt.getZ(),
					12, 0.2, 0.2, 0.2, 0.03);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tnt.getX(), tnt.getY() + 0.4D, tnt.getZ(),
					8, 0.2, 0.2, 0.2, 0.1);
		}

		if (!caught) {
			return;
		}

		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				OffhandParry.PARRY_SOUND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
		hitStop(player, true);
		StyleMeterCompat.onParry(player);
	}

	/** Called from the level spawn hook for every projectile, so a parry knows what to boost. */
	public static void rememberShot(Entity entity) {
		// Only a shot that has this moment left the hand counts: it spawns at the player and has
		// never ticked. An arrow coming back with a loaded chunk, or one left by an earlier session,
		// is not something a parry may pick up.
		if (entity instanceof Projectile projectile && projectile.tickCount == 0
				&& projectile.getOwner() instanceof ServerPlayer player
				&& projectile.distanceToSqr(player) <= 4.0D) {
			LAST_SHOT.put(player.getUUID(), new LastShot(projectile.getId(), tick));
		}
	}

	/**
	 * The player's latest shot is turned onto their aim line and sped up, wherever it is by now -
	 * an arrow already travels 3 blocks a tick, so a reach-based check would miss it every time.
	 */
	private static void boostLastShot(ServerLevel level, ServerPlayer player, Vec3 look) {
		// One boost per shot, so pressing the key again does not stack it.
		LastShot last = LAST_SHOT.remove(player.getUUID());
		Projectile projectile = null;

		if (last != null && tick - last.at() <= SHOT_MEMORY_TICKS) {
			Entity entity = level.getEntity(last.id());

			// The id can point at anything by now, so it also has to still be this player's shot.
			if (entity instanceof Projectile shot && shot.getOwner() == player && isInFlight(shot)) {
				projectile = shot;
			}
		}

		// Only a shot this player actually fired is boosted. Scanning nearby projectiles picked up
		// arrows brought back by a loaded chunk, or one fired long ago and forgotten, and read as a
		// boost with nothing in front of the player.
		if (projectile == null) {
			return;
		}

		OffhandParry.LOGGER.info("Parry boosted {} (id {}) {} blocks away, {} ticks old",
				projectile.getType(), projectile.getId(),
				String.format("%.1f", Math.sqrt(projectile.distanceToSqr(player))),
				projectile.tickCount);

		Vec3 direction = look.normalize();
		double speed = Mth.clamp(projectile.getDeltaMovement().length() * BOOST_MULTIPLIER,
				MIN_BOOST_SPEED, MAX_BOOST_SPEED);

		projectile.setDeltaMovement(direction.scale(speed));
		projectile.hasImpulse = true;
		projectile.hurtMarked = true;
		BOOSTED_PROJECTILES.put(projectile.getId(), projectile);

		level.sendParticles(PARRY_SPARK, projectile.getX(), projectile.getY(), projectile.getZ(),
				10, 0.15, 0.15, 0.15, 0.03);
		level.sendParticles(ParticleTypes.END_ROD, projectile.getX(), projectile.getY(),
				projectile.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				OffhandParry.PARRY_SOUND.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
		hitStop(player, true);
		StyleMeterCompat.onProjectileBoost(player);
	}

	/**
	 * Freezes the whole world for the hit-stop. Only done in singleplayer, where this mod owns the
	 * integrated server; on a real server the client-side freeze still plays the effect.
	 */
	private static void freezeForHitStop(ServerPlayer player) {
		MinecraftServer server = player.getServer();

		if (server == null || frozenServer != null || !server.isSingleplayer()) {
			return;
		}

		
		frozenServer = server;
		freezeTicks = FREEZE_TICKS;
	}

	private static void updateFreeze() {
		if (frozenServer == null || --freezeTicks > 0) {
			return;
		}

		frozenServer = null;
		frozenServer = null;
	}

	public static boolean isHitStopFrozen(ServerLevel level) {
		return frozenServer != null && level != null && level.getServer() == frozenServer;
	}

	private static void flushDeflected() {
		if (DEFLECTED.isEmpty()) {
			return;
		}

		List<Deflected> hits = new ArrayList<>(DEFLECTED.values());
		DEFLECTED.clear();

		for (Deflected hit : hits) {
			if (hit.player.isRemoved() || !(hit.player.level() instanceof ServerLevel)) {
				continue;
			}

			parryEffects(hit.player, hit.x, hit.y, hit.z, true);
			reflect(hit);
		}
	}

	/**
	 * Sends a parried projectile flying where the player is facing (never homing at mobs), owned by
	 * the parrying player, and marks it boosted so it bursts on impact like a boosted shot.
	 */
	private static void reflect(Deflected hit) {
		Projectile projectile = hit.projectile;

		if (projectile.isRemoved()) {
			return;
		}

		ServerPlayer player = hit.player;
		Vec3 muzzle = player.getEyePosition().add(0.0D, -0.15D, 0.0D);
		Vec3 direction = player.getViewVector(1.0F);

		if (direction.lengthSqr() < 1.0E-6D) {
			return;
		}

		direction = direction.normalize();

		double speed = Math.min(MAX_REFLECT_SPEED,
				Math.max(MIN_REFLECT_SPEED, projectile.getDeltaMovement().length() * 1.5D));

		REFLECTED.put(projectile.getId(), tick);
		// Explodes on impact just like a projectile boosted by a parry.
		BOOSTED_PROJECTILES.put(projectile.getId(), projectile);
		projectile.setOwner(player);
		projectile.setPos(muzzle.x + direction.x * 0.7D, muzzle.y + direction.y * 0.7D,
				muzzle.z + direction.z * 0.7D);
		projectile.setDeltaMovement(direction.scale(speed));
		projectile.hasImpulse = true;
		projectile.hurtMarked = true;
	}

	/**
	 * True only for a shot that is still travelling. Arrows that landed stay in the world as
	 * entities, so without this a parry next to a stuck arrow boosted it instead.
	 */
	private static boolean isInFlight(Projectile projectile) {
		if (projectile.isRemoved() || projectile.tickCount > SHOT_MEMORY_TICKS || projectile.onGround()) {
			return false;
		}

		return projectile.getDeltaMovement().lengthSqr() > 0.01D;
	}

	private static void parryEffects(ServerPlayer player, double x, double y, double z, boolean deflect) {
		ServerLevel level = (ServerLevel) player.level();

		player.swing(InteractionHand.OFF_HAND, true);
		if (player.getHealth() < player.getMaxHealth()) {
			player.heal(PARRY_HEAL);
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					ModSounds.HP_GET.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
		}
		// Always at its recorded pitch, so every parry type sounds identical.
		level.playSound(null, x, y, z, OffhandParry.PARRY_SOUND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
		level.sendParticles(PARRY_SPARK, x, y, z, 18, 0.3, 0.3, 0.3, 0.02);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 10, 0.25, 0.25, 0.25, 0.12);
		level.sendParticles(ParticleTypes.END_ROD, x, y, z, 4, 0.15, 0.15, 0.15, 0.04);

		hitStop(player, deflect, selected(player));

		// Show "+ PARRY" in S-Style Meter when that mod is installed.
		StyleMeterCompat.onParry(player);
	}

	/**
	 * White flash + freeze frame on the parrying player's client, plus which animation: melee parries
	 * use the custom clip, deflect parries (projectile, TNT, boosted shot) vanilla's punch.
	 */
	private static void hitStop(ServerPlayer player, boolean deflect) {
		hitStop(player, deflect, selected(player));
	}

	private static void hitStop(ServerPlayer player, boolean deflect, ArmType arm) {
		guardParry(player);
		Network.sendToPlayer(player, new ParryHitPayload(deflect, arm));
		freezeForHitStop(player);
	}

	/** True while the shot is a parry-boosted one that will burst on impact. */
	public static boolean isBoostedProjectile(Projectile projectile) {
		return projectile != null && BOOSTED_PROJECTILES.containsKey(projectile.getId());
	}

	/** True for a primed TNT sent flying by a parry. */
	public static boolean isParriedTnt(Entity entity) {
		return entity != null && PARRIED_TNT.containsKey(entity.getId());
	}

	/** True for a projectile turned around by a parry. */
	public static boolean isReflectedShot(Projectile projectile) {
		return projectile != null && REFLECTED.containsKey(projectile.getId());
	}

	/**
	 * A boosted shot comes down like a small shell: it bursts on whatever it hits, hurting mobs only
	 * (the explosion never breaks blocks). The entry is kept during the blast so its damage is scaled.
	 *
	 * @param removeProjectile false when vanilla still needs the shot to land its own hit
	 */
	public static void impactBoosted(Projectile projectile, boolean removeProjectile) {
		if (!isBoostedProjectile(projectile) || !(projectile.level() instanceof ServerLevel level)) {
			return;
		}

		level.explode(projectile, projectile.getX(), projectile.getY(), projectile.getZ(),
				BOOST_EXPLOSION_POWER, false, Level.ExplosionInteraction.NONE);
		BOOSTED_PROJECTILES.remove(projectile.getId());

		if (removeProjectile) {
			projectile.discard();
		}
	}

	/**
	 * Every parry hits back at the configured multiple: a reflected arrow, the blast of a parried
	 * TNT, a boosted shot. One number in the config covers every parry type, so turning the
	 * multiplier up turns them all up together.
	 */
	public static void scaleParriedDamage(LivingHurtEvent event) {
		if (event.getEntity().level().isClientSide()) {
			return;
		}

		Entity direct = event.getSource().getDirectEntity();

		if (direct == null) {
			direct = event.getSource().getEntity();
		}

		if (direct == null) {
			return;
		}

		int id = direct.getId();
		boolean blast = event.getSource().is(ModDamage.PARRY_BLAST)
				|| (event.getSource().is(DamageTypeTags.IS_EXPLOSION)
						&& (PARRIED_TNT.containsKey(id) || BOOSTED_PROJECTILES.containsKey(id)));

		if (blast || REFLECTED.containsKey(id)) {
			event.setAmount((float) (event.getAmount()
					* NetherMaySquakeConfig.parryDamageMultiplier()));
		}
	}

	public static void tick() {
		tick++;
		regenExhaustion();
		updateFreeze();
		parryFallingAnvils();
		flushDeflected();
		flushBlasts();
		flushCues();
		WhiplashManager.tick();
		AnvilParry.tick();

		if (tick % 40 == 0) {
			PARRIED_TNT.values().removeIf(stamp -> tick - stamp > BOOST_MEMORY_TICKS);
			REFLECTED.values().removeIf(stamp -> tick - stamp > BOOST_MEMORY_TICKS);
		}

		// A boosted shot that lands in a block may never post an impact event; blow it up here.
		Iterator<Map.Entry<Integer, Projectile>> boosted = BOOSTED_PROJECTILES.entrySet().iterator();

		while (boosted.hasNext()) {
			Projectile shot = boosted.next().getValue();

			if (shot.isRemoved() || shot.tickCount > BOOST_MEMORY_TICKS) {
				boosted.remove();
			} else if (shot.onGround()) {
				boosted.remove();
				impactBoosted(shot, true);
			}
		}

		if (STATES.isEmpty() || tick % 40 != 0) {
			return;
		}

		STATES.entrySet().removeIf(entry -> tick > entry.getValue().activeUntil);
	}

	public static void clear() {
		STATES.clear();
		COOLDOWNS.clear();
		SELECTED.clear();
		EXHAUSTION.clear();
		KNUCKLE_LOCK_UNTIL.clear();
		STORED_PUNCH.clear();
		LAST_PUNCH_TICK.clear();
		LAST_PUNCH_ARM.clear();
		DEFLECTED.clear();
		LAST_SHOT.clear();
		PARRY_GUARD.clear();
		PARRIED_TNT.clear();
		REFLECTED.clear();
		BOOSTED_PROJECTILES.clear();
		PENDING_BLASTS.clear();
		CUES.clear();
		KNUCKLE_HELD.clear();
		WhiplashManager.clear();
		AnvilParry.clear();
		BelowlandCompat.clearGrace();
		resolvingMelee = false;

		if (frozenServer != null) {
			frozenServer = null;
			frozenServer = null;
		}

		freezeTicks = 0;
		tick = 0L;
	}

	private static final class ParryState {
		private long activeUntil;
	}

	private record Deflected(ServerPlayer player, Projectile projectile, Entity shooter,
			double x, double y, double z) {
	}

	/** A shot a player fired, and the tick they fired it on, so an old one is never boosted. */
	private record LastShot(int id, long at) {
	}

	/** A knuckleblaster blast waiting for its punch button to be held long enough. */
	private record PendingBlast(ServerPlayer player, long at) {
	}

	/** A sound to play at a later tick, following the player it belongs to. */
	private record Cue(ServerPlayer player, long at, SoundEvent sound) {
	}
}
