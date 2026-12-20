package dev.ultramovement.mixin;

import net.minecraft.client.gui.screens.DeathScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hardcore death uses the normal death screen with Respawn, not the hardcore title lockout. */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static boolean ultramovement$noHardcoreDeath(boolean hardcore) {
        return false;
    }
}
