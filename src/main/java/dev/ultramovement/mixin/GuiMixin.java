package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes the hunger bar from the HUD. Air bubbles move up into the space it leaves. */
@Mixin(Gui.class)
public class GuiMixin {
    @Inject(method = "renderFoodLevel", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$hideHunger(GuiGraphics graphics, CallbackInfo ci) {
        if (MovementConfig.get().hideHungerBar) {
            ci.cancel();
        }
    }
}
