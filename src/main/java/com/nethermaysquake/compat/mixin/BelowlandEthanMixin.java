package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forces Belowland's Ethan to enter phase 2 with 1024 maximum health and keeps that value for
 * any phase 2 Ethan already in a saved world. Belowland is not a compile dependency; the target
 * is named by string and this mixin is only applied by {@link BelowlandMixinPlugin} when
 * Belowland is loaded.
 */
@Mixin(targets = "com.lock.belowland.entity.EthanEntity")
public abstract class BelowlandEthanMixin {
    @Shadow
    public abstract int getPhase();

    @Inject(method = "enterPhaseTwo", at = @At("HEAD"))
    private void nethermaysquake$phaseTwoHealth(CallbackInfo ci) {
        BelowlandCompat.forceEthanPhaseTwoHealth((LivingEntity) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void nethermaysquake$keepPhaseTwoHealth(CallbackInfo ci) {
        if (getPhase() == 2) {
            BelowlandCompat.forceEthanPhaseTwoHealth((LivingEntity) (Object) this);
        }
    }
}
