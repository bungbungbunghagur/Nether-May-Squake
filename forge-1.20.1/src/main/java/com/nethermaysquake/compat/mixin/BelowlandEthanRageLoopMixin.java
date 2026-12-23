package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lowers the volume of Belowland's rage loop, the background noise Ethan plays while he is near
 * the player. The loop keeps playing; it just sits under the intro vocals, outro and voice lines.
 */
@Mixin(targets = "com.lock.belowland.client.sound.EthanRageLoop")
public abstract class BelowlandEthanRageLoopMixin {
    private static final float NETHERMAYSQUAKE_AMBIENCE_VOLUME = 0.3F;

    @Inject(method = "tick", at = @At("TAIL"))
    private void nethermaysquake$lowerAmbienceVolume(CallbackInfo ci) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        SoundInstanceVolumeAccessor accessor = (SoundInstanceVolumeAccessor) (Object) this;
        if (accessor.nethermaysquake$getVolume() > NETHERMAYSQUAKE_AMBIENCE_VOLUME) {
            accessor.nethermaysquake$setVolume(NETHERMAYSQUAKE_AMBIENCE_VOLUME);
        }
    }
}
