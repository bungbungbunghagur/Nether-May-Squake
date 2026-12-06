package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;

import dev.ultramovement.water.WaterPhysics;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * With water physics off, a player in water falls under the normal gravity attribute, which is
 * heavier than water felt. This swaps in the configured water gravity, so water reads as a normal
 * area with a lighter pull instead of a hole you drop through.
 *
 * <p>{@code Entity#getGravity} is final and asks this for the value, and a dash (which turns gravity
 * off entirely) is untouched because that check happens before this is ever reached.</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityWaterGravityMixin {
    @Inject(method = "getDefaultGravity", at = @At("HEAD"), cancellable = true)
    private void ultramovement$waterGravity(CallbackInfoReturnable<Double> cir) {
        if (WaterPhysics.removedFor((LivingEntity) (Object) this)) {
            cir.setReturnValue(MovementConfig.get().waterGravity);
        }
    }
}
