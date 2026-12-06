package dev.ultramovement.mixin;

import dev.ultramovement.movement.ClientMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla multiplies horizontal velocity by 0.91 on every airborne tick, which is the slow
 * bleed that makes long jumps and wall jumps die out. On the ground that factor is
 * overwritten by the client each tick anyway; in the air this puts the velocity back.
 */
@Mixin(Player.class)
public abstract class PlayerTravelMixin {
    @Inject(method = "travel", at = @At("RETURN"))
    private void ultramovement$noAirDrag(Vec3 input, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.onGround() || self.shouldDiscardFriction()) {
            return;
        }
        if (!ClientMovement.overridesMovement(self)) {
            return;
        }
        Vec3 movement = self.getDeltaMovement();
        self.setDeltaMovement(movement.x / 0.91, movement.y, movement.z / 0.91);
    }
}
