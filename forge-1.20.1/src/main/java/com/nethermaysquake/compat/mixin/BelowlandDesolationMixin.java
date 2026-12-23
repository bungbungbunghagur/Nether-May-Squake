package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops Desolation from awakening phase 2 Ethan until the player confirms the popup (the original
 * method only runs again when the client sends Yes), and replaces the instant Ethan spawn with
 * Ethan Prime's falling netherrack summon and intro.
 */
@Mixin(targets = "com.lock.belowland.item.DesolationHandler")
public abstract class BelowlandDesolationMixin {
    @Inject(method = "onReleased", at = @At("HEAD"), cancellable = true, remap = false)
    private static void nethermaysquake$confirmEthanPrime(ServerPlayer player, int chargeTicks,
            CallbackInfo ci) {
        if (BelowlandCompat.shouldConfirmDesolation(player, chargeTicks)) {
            BelowlandCompat.sendDesolationConfirm(player);
            ci.cancel();
        }
    }

    @Inject(method = "angerEthan", at = @At("HEAD"), cancellable = true, remap = false)
    private static void nethermaysquake$summonEthanPrime(ServerPlayer player,
            CallbackInfoReturnable<Boolean> cir) {
        if (BelowlandCompat.trySummonEthanPrime(player)) {
            cir.setReturnValue(true);
        }
    }
}
