package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Belowland's Tomas dies to any single hit while the Prime boss toggle is on. */
@Mixin(targets = "com.lock.belowland.entity.TomasEntity")
public abstract class BelowlandTomasMixin {
    @Inject(method = "hurt", at = @At("HEAD"))
    private void nethermaysquake$oneHitNoCooldown(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if (BelowlandCompat.primeBossesEnabled()) {
            ((LivingEntity) (Object) this).invulnerableTime = 0;
        }
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float nethermaysquake$oneHitKill(float amount) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return amount;
        }
        return 1_000_000.0F;
    }
}
