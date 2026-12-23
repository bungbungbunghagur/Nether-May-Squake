package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops Belowland's own brain for phase 2 Ethan and runs the Mina... Minos Prime controller
 * instead. The target class is named by string so Belowland stays optional.
 */
@Mixin(targets = "com.lock.belowland.entity.PlayerLikeBrain")
public abstract class BelowlandBrainMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$ethanPrimeBrain(CallbackInfo ci) {
        if (BelowlandCompat.tickEthanPrimeBrain((Object) this)) {
            ci.cancel();
        }
    }
}
