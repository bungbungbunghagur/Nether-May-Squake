package com.offhandparry.mixin;

import net.minecraft.client.MouseHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the frozen mace hit-stop still turn the camera. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Invoker("turnPlayer")
	void offhandparry$turnPlayer(double partialTick);
}
