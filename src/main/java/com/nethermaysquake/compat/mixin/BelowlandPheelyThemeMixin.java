package com.nethermaysquake.compat.mixin;

import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.compat.SisyphusPrime;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides Belowland's own Pheely theme while Pheely Prime is alive, so the custom intro and fight
 * songs are the only music in the encounter.
 */
@Mixin(targets = "com.lock.belowland.client.sound.PheelyTheme")
public abstract class BelowlandPheelyThemeMixin {
    @Inject(method = "onClientTick", at = @At("HEAD"), cancellable = true)
    private static void nethermaysquake$suppressForPheelyPrime(ClientTickEvent.Post event,
            CallbackInfo ci) {
        if (!BelowlandCompat.primeBossesEnabled()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.isAlive()
                    && SisyphusPrime.isNamedPrime(living)) {
                ci.cancel();
                return;
            }
        }
    }
}
