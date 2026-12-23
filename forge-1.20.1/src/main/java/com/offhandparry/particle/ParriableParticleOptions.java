package com.offhandparry.particle;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A parryable indicator that knows which mob it belongs to. The particle carries the shooter's
 * entity id, so it is spawned once and then follows that mob instead of being re-sent every tick.
 *
 * <p>{@code blue} keeps the same icon but tints it blue: that is the warning used where the attack
 * cannot be parried at all (a creeper blast with explosion parrying turned off).</p>
 */
public record ParriableParticleOptions(int entityId, boolean blue) implements ParticleOptions {
	public ParriableParticleOptions(int entityId) {
		this(entityId, false);
	}

	public static ParriableParticleOptions fromNetwork(FriendlyByteBuf buf) {
		return new ParriableParticleOptions(buf.readVarInt(), buf.readBoolean());
	}

	/** Where the indicator sits: in front of the mob's face, clear of its hitbox. */
	public static Vec3 frontOf(Entity entity) {
		Vec3 look = entity.getViewVector(1.0F);
		double distance = entity.getBbWidth() * 0.5D + 0.40D;

		return new Vec3(entity.getX() + look.x * distance, entity.getEyeY() + 0.10D,
				entity.getZ() + look.z * distance);
	}

	@Override
	public void writeToNetwork(FriendlyByteBuf buf) {
		buf.writeVarInt(entityId);
		buf.writeBoolean(blue);
	}

	@Override
	public String writeToString() {
		return this.toString();
	}

	@Override
	public ParticleType<?> getType() {
		return com.offhandparry.OffhandParry.PARRIABLE.get();
	}
}
