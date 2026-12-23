package dev.ultramovement.mixin;

import dev.ultramovement.movement.SlidePose;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A sliding player passes straight through mobs: they are not pushable while sliding, and they
 * do not push mobs either. That lets a slide carry you through a crowd without being blocked.
 */
@Mixin(LivingEntity.class)
public abstract class SlidingPushMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void ultramovement$notPushableWhileSliding(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && SlidePose.isSliding(player)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "push", at = @At("HEAD"), cancellable = true)
    private void ultramovement$noPushWhileSliding(Entity entity, CallbackInfo ci) {
        if ((Object) this instanceof Player player && SlidePose.isSliding(player)
                && !(entity instanceof Player)) {
            ci.cancel();
        }
    }
}
