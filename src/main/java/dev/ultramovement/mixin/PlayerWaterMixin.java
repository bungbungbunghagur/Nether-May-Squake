package dev.ultramovement.mixin;

import dev.ultramovement.water.WaterPhysics;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player in water is not affected by fluids, so {@code LivingEntity#travel} skips its whole
 * swim / buoyancy / drag branch and runs the ordinary ground-and-air one instead. Swimming, the
 * slow-down and the sink are gone; nothing else about water changes.
 *
 * <p>Player overrides this method, so the injection goes on the override rather than on
 * {@code LivingEntity}.</p>
 */
@Mixin(Player.class)
public abstract class PlayerWaterMixin {
    @Inject(method = "isAffectedByFluids", at = @At("HEAD"), cancellable = true)
    private void ultramovement$noWaterPhysics(CallbackInfoReturnable<Boolean> cir) {
        if (WaterPhysics.removedFor((Player) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
