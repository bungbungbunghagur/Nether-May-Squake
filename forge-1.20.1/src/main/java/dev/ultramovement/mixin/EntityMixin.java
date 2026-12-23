package dev.ultramovement.mixin;

import dev.ultramovement.movement.ClientMovement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla builds up ground speed by accelerating the velocity every tick. Walking is driven
 * directly instead, so that acceleration would push past the configured speed (and fight the
 * instant stop when no keys are held).
 *
 * <p>The edge guard that stops a crouching player walking off a block is not here: this class is
 * client only and {@code Player} overrides that method, so it lives in {@link PlayerEdgeGuardMixin}
 * instead.</p>
 */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "moveRelative(FLnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void ultramovement$noVanillaAcceleration(float amount, Vec3 relative, CallbackInfo ci) {
        if (ClientMovement.overridesMovement((Entity) (Object) this)) {
            ci.cancel();
        }
    }
}
