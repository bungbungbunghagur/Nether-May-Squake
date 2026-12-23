package com.offhandparry.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the mod's custom damage reach mobs whose own hurt logic refuses every normal hit. */
@Mixin(LivingEntity.class)
public interface LivingEntityHurtInvoker {
	@Invoker("actuallyHurt")
	void offhandparry$actuallyHurt(DamageSource source, float amount);
}
