package dev.ultramovement.mixin;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A crouching player is normally held back from the edge of a block, so that sneaking never walks
 * you off. That is why a slide used to stop dead at a ledge instead of flying off it: the slide
 * holds crouch, so the clamp was always on.
 *
 * <p>{@code Player} overrides {@code maybeBackOffFromEdge}, so the injection has to be here rather
 * than on {@code Entity} — a mixin on the base method never runs for a player.</p>
 */
@Mixin(Player.class)
public abstract class PlayerEdgeGuardMixin {
    @Inject(method = "maybeBackOffFromEdge", at = @At("HEAD"), cancellable = true)
    private void ultramovement$noEdgeGuard(Vec3 movement, MoverType type, CallbackInfoReturnable<Vec3> cir) {
        // Crouch walking feels sticky with the clamp on, and a slide has to be able to leave the
        // block it started on, so players are never held back from an edge.
        cir.setReturnValue(movement);
    }
}
