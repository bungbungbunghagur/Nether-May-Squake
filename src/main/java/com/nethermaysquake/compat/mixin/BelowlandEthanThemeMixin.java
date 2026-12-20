package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.client.EthanPrimeClient;

import net.neoforged.neoforge.client.event.ClientTickEvent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides Belowland's own boss theme while an Ethan Prime is alive, so the custom intro and fight
 * songs are the only music in the encounter.
 */
@Mixin(targets = "com.lock.belowland.client.sound.EthanTheme")
public abstract class BelowlandEthanThemeMixin {
    @Inject(method = "onClientTick", at = @At("HEAD"), cancellable = true)
    private static void nethermaysquake$suppressForEthanPrime(ClientTickEvent.Post event,
            CallbackInfo ci) {
        if (EthanPrimeClient.suppressBelowlandTheme()) {
            ci.cancel();
        }
    }
}
