package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.compat.SisyphusPrime;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops Belowland's own phase shift and death handling for the summoned Pheely Prime. The
 * controller runs both phases itself and Belowland's phase-shift dialogue must never play.
 */
@Mixin(targets = "com.lock.belowland.entity.PheelyEntity")
public abstract class BelowlandPheelyBossMixin {
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$pheelyPrimeDie(DamageSource source, CallbackInfo ci) {
        if (SisyphusPrime.onBelowlandDie((LivingEntity) (Object) this, source)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void nethermaysquake$pheelyBaseStats(CallbackInfo ci) {
        BelowlandCompat.onPheelyTick((LivingEntity) (Object) this);
    }
}
