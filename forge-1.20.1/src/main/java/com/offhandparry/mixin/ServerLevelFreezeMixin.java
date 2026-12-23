package com.offhandparry.mixin;

import com.offhandparry.parry.ParryManager;

import net.minecraft.server.level.ServerLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** 1.20.1 has no tick freeze API, so the hit-stop stops the server levels for a few ticks. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelFreezeMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void offhandparry$freezeForHitStop(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        if (ParryManager.isHitStopFrozen((ServerLevel) (Object) this)) {
            ci.cancel();
        }
    }
}
