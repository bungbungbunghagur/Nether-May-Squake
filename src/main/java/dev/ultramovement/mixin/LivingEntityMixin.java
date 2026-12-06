package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Running is removed: vanilla applies the sprint boost as a modifier on the movement speed
 * attribute while {@code isSprinting()} is true, and the client re-enables sprinting at the
 * start of every tick, so cancelling the flag here is the only place the boost never lands.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void ultramovement$noSprinting(boolean sprinting, CallbackInfo ci) {
        if (sprinting && !MovementConfig.get().allowSprinting && (Object) this instanceof Player) {
            ci.cancel();
        }
    }
}
