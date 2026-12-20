package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forces Belowland's Ethan to enter phase 2 with 1024 maximum health and keeps that value for
 * any phase 2 Ethan already in a saved world. Belowland is not a compile dependency; the target
 * is named by string and this mixin is only applied by {@link BelowlandMixinPlugin} when
 * Belowland is loaded.
 */
@Mixin(targets = "com.lock.belowland.entity.EthanEntity")
public abstract class BelowlandEthanMixin {
    @Inject(method = "enterPhaseTwo", at = @At("HEAD"))
    private void nethermaysquake$phaseTwoHealth(CallbackInfo ci) {
        BelowlandCompat.forceEthanPhaseTwoHealth((LivingEntity) (Object) this);
    }

    @Inject(method = "enterPhaseTwo", at = @At("TAIL"))
    private void nethermaysquake$enterEthanPrime(CallbackInfo ci) {
        BelowlandCompat.onEthanPhaseTwoEntered((LivingEntity) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void nethermaysquake$keepPhaseTwoHealth(CallbackInfo ci) {
        BelowlandCompat.onEthanTick((LivingEntity) (Object) this);
    }

    /** Removes Belowland's kill cutscene when Ethan kills a player, so respawn is immediate. */
    @Inject(method = "killedEntity", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$noKillCutscene(ServerLevel level, LivingEntity victim,
            CallbackInfoReturnable<Boolean> cir) {
        if (victim instanceof Player) {
            // Returning true matches Entity's default: normal death drops and events still run,
            // but Belowland never sets its kill-cutscene state on Ethan.
            cir.setReturnValue(true);
        }
    }
}
