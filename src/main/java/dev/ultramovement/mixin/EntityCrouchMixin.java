package dev.ultramovement.mixin;

import dev.ultramovement.movement.SlidePose;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A slide is a dummy crouch: anything that asks whether the player is crouching is told yes for as
 * long as the slide lasts. Nothing else changes, because nothing else is done - the pose stays
 * swimming, the hitbox stays 0.6 tall, the eye height stays where the slide puts it and no input is
 * faked. Mods that key off a crouching player therefore treat a slide the way it looks, while the
 * slide itself carries on exactly as before.
 *
 * <p>{@code isCrouching} is declared on {@code Entity} and not overridden by {@code Player}, so the
 * injection lives there and answers for players only.</p>
 */
@Mixin(Entity.class)
public abstract class EntityCrouchMixin {
    @Inject(method = "isCrouching", at = @At("HEAD"), cancellable = true)
    private void ultramovement$slideCountsAsCrouch(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && SlidePose.isSliding(player)) {
            cir.setReturnValue(true);
        }
    }
}
