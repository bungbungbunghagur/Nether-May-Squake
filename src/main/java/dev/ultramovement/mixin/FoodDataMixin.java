package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Survival rules that live inside the food system itself, so they hold on both sides and
 * between server syncs.
 *
 * <ul>
 *     <li>Hunger is pinned before the vanilla food tick runs, so exhaustion and food loss
 *     never get a chance to happen.</li>
 *     <li>All food based healing (natural regeneration and saturation healing) goes through
 *     {@code Player#heal} inside {@code FoodData#tick}. Blocking just those calls leaves
 *     potions, golden apples and blood healing untouched.</li>
 * </ul>
 */
@Mixin(FoodData.class)
public class FoodDataMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void ultramovement$keepFoodFull(Player player, CallbackInfo ci) {
        if (!MovementConfig.get().removeHunger) {
            return;
        }
        FoodData food = (FoodData) (Object) this;
        if (food.getFoodLevel() != 20) {
            food.setFoodLevel(20);
        }
        if (food.getSaturationLevel() < 5.0f) {
            food.setSaturation(5.0f);
        }
        if (food.getExhaustionLevel() > 0.0f) {
            food.setExhaustion(0.0f);
        }
    }

    @Redirect(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V")
    )
    private void ultramovement$disableFoodRegen(Player player, float amount) {
        if (!MovementConfig.get().disableNaturalRegen) {
            player.heal(amount);
        }
    }
}
