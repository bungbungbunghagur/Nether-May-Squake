package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes the hunger bar and, with the ULTRAKILL HUD on, the vanilla hearts and hotbar. */
@Mixin(Gui.class)
public class GuiMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$hideHotbar(GuiGraphics graphics, net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
        MovementConfig config = MovementConfig.get();
        if (config.ultrakillHud && !config.showVanillaHotbar) {
            ci.cancel();
        }
    }

    @Inject(method = "renderFoodLevel", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$hideHunger(GuiGraphics graphics, CallbackInfo ci) {
        if (MovementConfig.get().hideHungerBar) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void nethermaysquake$hideHearts(GuiGraphics graphics, Player player, int x, int y, int height,
            int offsetHeartIndex, float maxHealth, int currentHealth, int displayHealth, int absorptionAmount,
            boolean renderHighlight, CallbackInfo ci) {
        if (MovementConfig.get().ultrakillHud) {
            ci.cancel();
        }
    }
}
