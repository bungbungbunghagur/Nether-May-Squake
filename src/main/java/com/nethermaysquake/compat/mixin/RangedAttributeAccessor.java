package com.nethermaysquake.compat.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the mod raise the vanilla maximum-health attribute cap past 1024. */
@Mixin(RangedAttribute.class)
public interface RangedAttributeAccessor {
	@Accessor("maxValue")
	double nethermaysquake$getMaxValue();

	@Mutable
	@Accessor("maxValue")
	void nethermaysquake$setMaxValue(double value);
}
