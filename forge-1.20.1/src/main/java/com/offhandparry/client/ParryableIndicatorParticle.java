package com.offhandparry.client;

import com.offhandparry.particle.ParriableParticleOptions;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The parryable-attack icon shown in front of a shooter's face while its shot is held back.
 * It is a camera-facing billboard bound to the shooter, so it stays on the mob as it moves,
 * and it fades out over the windup. The blue variant is the same icon for an attack that
 * cannot be parried (a creeper blast with explosion parrying off).
 */
public class ParryableIndicatorParticle extends TextureSheetParticle {
	private final SpriteSet sprites;
	private final int entityId;

	protected ParryableIndicatorParticle(ClientLevel level, double x, double y, double z,
			SpriteSet sprites, int entityId, boolean blue) {
		super(level, x, y, z);
		this.sprites = sprites;
		        this.entityId = entityId;
        this.lifetime = 12;
		this.quadSize = 0.5F;
		this.gravity = 0.0F;
		this.friction = 1.0F;
		this.hasPhysics = false;
		if (blue) {
			this.setColor(0.40F, 0.65F, 1.0F);
		}
		this.setSpriteFromAge(sprites);
		this.followEntity();
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	public void tick() {
		super.tick();
		this.followEntity();
		this.setSpriteFromAge(this.sprites);
		this.setAlpha(1.0F - this.age / (float) this.lifetime);
	}

	private void followEntity() {
		Entity entity = this.level.getEntity(this.entityId);

		if (entity == null) {
			return;
		}

		Vec3 front = ParriableParticleOptions.frontOf(entity);
		this.setPos(front.x, front.y, front.z);
	}

	public static class Provider implements ParticleProvider<ParriableParticleOptions> {
		private final SpriteSet sprites;

		public Provider(SpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(ParriableParticleOptions options, ClientLevel level,
				double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
			return new ParryableIndicatorParticle(level, x, y, z, this.sprites,
					options.entityId(), options.blue());
		}
	}
}
