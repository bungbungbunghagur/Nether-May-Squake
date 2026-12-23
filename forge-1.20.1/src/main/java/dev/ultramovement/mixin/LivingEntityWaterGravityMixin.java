package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;

import dev.ultramovement.water.WaterPhysics;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * With water physics off, a player in water falls under the normal gravity attribute, which is
 * heavier than water felt. This swaps the travel gravity constant for the configured water
 * gravity, so water reads as a normal area with a lighter pull instead of a hole you drop through.
 *
 * <p>1.20.1 has no {@code getDefaultGravity} method; the gravity is the 0.08 constant in
 * {@code travel}.</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityWaterGravityMixin {
    @ModifyConstant(method = "travel", constant = @Constant(doubleValue = 0.08D))
    private double ultramovement$waterGravity(double original) {
        if (WaterPhysics.removedFor((LivingEntity) (Object) this)) {
            return MovementConfig.get().waterGravity;
        }
        return original;
    }
}
