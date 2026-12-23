package com.offhandparry.parry;

import com.nethermaysquake.config.NetherMaySquakeConfig;
import com.offhandparry.OffhandParry;
import com.offhandparry.particle.ParriableParticleOptions;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/**
 * The warning a creeper gives off the moment it starts to swell.
 *
 * <p>With explosion parrying on it is the same flash a mob about to shoot gets: the parryable
 * icon in front of its face and the indicator sound, because the blast really can be parried.
 * With it off the blast cannot be caught, so the same flash is drawn blue and carries its own
 * sound instead of asking for a parry that would do nothing.</p>
 */
public final class ExplosionTelegraph {
	/** Sparks thrown around the blue flash, so it reads as a burst and not just a swapped icon. */
	private static final int BLUE_SPARKS = 10;

	private ExplosionTelegraph() {
	}

	/** Stops a creeper that is flashing the yellow warning from finishing its swell. */
	public static boolean disarm(Creeper creeper) {
		if (creeper == null || !NetherMaySquakeConfig.parryExplosions() || creeper.getSwellDir() <= 0) {
			return false;
		}

		creeper.setSwellDir(-1);
		return true;
	}

	public static void cue(Creeper creeper) {
		if (!(creeper.level() instanceof ServerLevel level)) {
			return;
		}

		boolean parryable = NetherMaySquakeConfig.parryExplosions();
		Vec3 spot = ParriableParticleOptions.frontOf(creeper);

		level.sendParticles(new ParriableParticleOptions(creeper.getId(), !parryable),
				spot.x, spot.y, spot.z, 1, 0.0, 0.0, 0.0, 0.0);

		if (parryable) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spot.x, spot.y, spot.z,
					3, 0.10, 0.10, 0.10, 0.01);
		} else {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spot.x, spot.y, spot.z,
					BLUE_SPARKS, 0.32, 0.32, 0.32, 0.04);
		}

		level.playSound(null, creeper.getX(), creeper.getEyeY(), creeper.getZ(),
				parryable ? OffhandParry.INDICATOR_SOUND.get() : OffhandParry.BLUE_FLASH.get(),
				SoundSource.HOSTILE, 0.9F, 0.97F + creeper.getRandom().nextFloat() * 0.06F);
	}
}
