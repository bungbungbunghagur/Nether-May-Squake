package com.offhandparry.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A parryable indicator that knows which mob it belongs to. The particle carries the shooter's
 * entity id, so it is spawned once and then follows that mob instead of being re-sent every tick.
 */
public record ParriableParticleOptions(int entityId) implements ParticleOptions {
	public static final MapCodec<ParriableParticleOptions> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(Codec.INT.fieldOf("entity").forGetter(ParriableParticleOptions::entityId))
					.apply(instance, ParriableParticleOptions::new));

	public static final StreamCodec<ByteBuf, ParriableParticleOptions> STREAM_CODEC =
			ByteBufCodecs.VAR_INT.map(ParriableParticleOptions::new, ParriableParticleOptions::entityId);

	/** Where the indicator sits: in front of the mob's face, clear of its hitbox. */
	public static Vec3 frontOf(Entity entity) {
		Vec3 look = entity.getViewVector(1.0F);
		double distance = entity.getBbWidth() * 0.5D + 0.40D;

		return new Vec3(entity.getX() + look.x * distance, entity.getEyeY() + 0.10D,
				entity.getZ() + look.z * distance);
	}

	@Override
	public ParticleType<?> getType() {
		return com.offhandparry.OffhandParry.PARRIABLE.get();
	}
}
