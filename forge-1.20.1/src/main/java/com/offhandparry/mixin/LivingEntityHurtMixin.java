package com.offhandparry.mixin;

import com.offhandparry.parry.ModDamage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Swaps vanilla damage sources for the mod's own custom types when the hit came from an ULTRAKILL
 * feature (mace jackhammer, anvil, parried blast, boosted shot). Doing it at the head of
 * {@code hurt} means the whole vanilla pipeline (armor, effects, death message, kill credit) runs
 * on the custom type, and mobs that only resist vanilla player damage cannot shrug it off.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {
	@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private DamageSource nethermaysquake$ultraDamageSource(DamageSource source) {
		return ModDamage.convertSource((LivingEntity) (Object) this, source);
	}
}
