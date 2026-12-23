package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Removes Pheely's random cave spawning. He can only appear through the Pheely Prime prison
 * summon. Belowland is named by string so it stays optional.
 */
@Mixin(targets = "com.lock.belowland.event.cave.PheelySpawnEvent")
public abstract class BelowlandPheelySpawnMixin {
    @Inject(method = "canFireFor", at = @At("HEAD"), cancellable = true, remap = false)
    private void nethermaysquake$noPheelyEvent(ServerPlayer player,
            CallbackInfoReturnable<Boolean> cir) {
        if (BelowlandCompat.primeBossesEnabled()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "fire", at = @At("HEAD"), cancellable = true, remap = false)
    private void nethermaysquake$noPheelyFire(ServerPlayer player, CallbackInfo ci) {
        if (BelowlandCompat.primeBossesEnabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "spawnAt", at = @At("HEAD"), cancellable = true, remap = false)
    private static void nethermaysquake$noPheelySpawn(ServerLevel level, ServerPlayer player,
            BlockPos spawn, CallbackInfo ci) {
        if (BelowlandCompat.primeBossesEnabled()) {
            ci.cancel();
        }
    }
}
