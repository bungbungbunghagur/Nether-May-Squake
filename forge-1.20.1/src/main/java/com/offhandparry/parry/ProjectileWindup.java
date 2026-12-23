package com.offhandparry.parry;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.offhandparry.OffhandParry;
import com.offhandparry.particle.ParriableParticleOptions;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Every projectile a mob is about to fire is held back for a few ticks. While it is held the
 * parryable icon hangs in front of the shooter's face (one particle, bound to the mob, so it
 * follows it) and the indicator sound plays; once the windup ends the projectile is spawned with
 * the velocity the mob gave it.
 */
public final class ProjectileWindup {
	/** Ticks the shot is held back for (0.4s) - the reaction window. */
	public static final int WINDUP_TICKS = 8;
	/** Mobs further than this from any player are not telegraphed. */
	private static final double MAX_TELEGRAPH_DISTANCE = 48.0;

	private static final List<Held> HELD = new ArrayList<>();
	private static int releaseDepth;

	private ProjectileWindup() {
	}

	/**
	 * Called from the level spawn hook. Returns true when the projectile was taken over and
	 * must not be spawned yet.
	 */
	public static boolean tryHold(ServerLevel level, Entity entity) {
		if (releaseDepth > 0) {
			return false;
		}

		if (!(entity instanceof Projectile projectile)) {
			return false;
		}

		Entity owner = projectile.getOwner();

		if (!(owner instanceof Mob shooter) || shooter.isRemoved() || !shooter.isAlive()) {
			return false;
		}

		if (!hasPlayerNearby(level, shooter)) {
			return false;
		}

		        Held held = new Held(level, projectile, WINDUP_TICKS);
        held.pinToShooter();
        HELD.add(held);

		// The attack is now parryable: cue the player once, at the shooter.
		level.playSound(null, shooter.getX(), shooter.getEyeY(), shooter.getZ(),
				OffhandParry.INDICATOR_SOUND.get(), SoundSource.HOSTILE, 0.9F,
				0.97F + shooter.getRandom().nextFloat() * 0.06F);
		cue(level, shooter);
		return true;
	}

	/** True while this mob is holding a yellow-flashed shot back. */
	public static boolean isWindingUp(Entity shooter) {
		if (shooter == null) {
			return false;
		}

		for (Held entry : HELD) {
			if (entry.projectile.getOwner() == shooter && !entry.projectile.isRemoved()) {
				return true;
			}
		}

		return false;
	}

	/**
	 * A punch or mace hit landing on a shooter while its shot is still held back parries the attack
	 * before it is ever fired: the held projectile is dropped and the mob gets nothing away. This
	 * is the parry the indicator has been asking for, taken while the icon is still hanging there.
	 *
	 * @return true if the mob was mid-windup and its shot was taken off it
	 */
	public static boolean disarm(Mob shooter) {
		boolean caught = false;
		Iterator<Held> held = HELD.iterator();

		while (held.hasNext()) {
			Held entry = held.next();

			if (entry.projectile.getOwner() != shooter) {
				continue;
			}

			held.remove();
			// It was never added to the level, so it simply never happens.
			entry.projectile.discard();
			caught = true;
		}

		return caught;
	}

	public static void tick(ServerLevel level) {
		if (HELD.isEmpty()) {
			return;
		}

		Iterator<Held> iterator = HELD.iterator();

		while (iterator.hasNext()) {
			Held held = iterator.next();

			if (held.level != level) {
				continue;
			}

			if (held.projectile.isRemoved()) {
				iterator.remove();
				continue;
			}

			Entity owner = held.projectile.getOwner();

			if (!(owner instanceof Mob shooter) || shooter.isRemoved()) {
				release(held);
				iterator.remove();
				continue;
			}

			held.remaining--;

			if (held.remaining <= 0) {
				release(held);
				iterator.remove();
				continue;
			}

			// Keep the held shot at the shooter's eye so it launches from where the icon is.
			held.pinToShooter();
		}
	}

	public static void clear() {
		HELD.clear();
		releaseDepth = 0;
	}

	private static void release(Held held) {
		releaseDepth++;

		try {
			held.level.addFreshEntity(held.projectile);
		} finally {
			releaseDepth--;
		}
	}

	private static boolean hasPlayerNearby(ServerLevel level, Mob mob) {
		double limit = MAX_TELEGRAPH_DISTANCE * MAX_TELEGRAPH_DISTANCE;

		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(mob) <= limit) {
				return true;
			}
		}

		return false;
	}

	/** One entity-bound icon in front of the shooter's face, plus a small spark at the same spot. */
	private static void cue(ServerLevel level, Mob mob) {
		Vec3 spot = ParriableParticleOptions.frontOf(mob);

		level.sendParticles(new ParriableParticleOptions(mob.getId()),
				spot.x, spot.y, spot.z, 1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spot.x, spot.y, spot.z,
				3, 0.10, 0.10, 0.10, 0.01);
	}

	private static final class Held {
		private final ServerLevel level;
		private final Projectile projectile;
		private int remaining;

		private Held(ServerLevel level, Projectile projectile, int remaining) {
			this.level = level;
			this.projectile = projectile;
			this.remaining = remaining;
		}

		private void pinToShooter() {
			Entity owner = projectile.getOwner();

			if (owner != null) {
				projectile.setPos(owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
			}
		}
	}
}
