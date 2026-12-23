package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A stardial that reaches a player kills them and removes itself. When the player is parrying, the
 * kill is cancelled instead, the stardial is flashed as if hit with an eyeflare (so it continues its
 * three-attack cycle) and the parry is spent.
 *
 * <p>The belowland classes are not a compile dependency; the target is named by string and this
 * mixin is only applied by {@link com.nethermaysquake.compat.BelowlandMixinPlugin} when belowland
 * is loaded.</p>
 */
@Mixin(targets = "com.lock.belowland.entity.stardial.StardialEntity")
public abstract class BelowlandStardialMixin {
    @Inject(method = "killPlayer", at = @At("HEAD"), cancellable = true, remap = false)
    private void nethermaysquake$parryStardialKill(Player player, CallbackInfo ci) {
        if (BelowlandCompat.tryParryStardialKill((Entity) (Object) this, player)) {
            ci.cancel();
        }
    }
}
