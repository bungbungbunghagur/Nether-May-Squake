package com.offhandparry.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Draws the empty first-person hand, which vanilla only ever does from inside its own renderer. */
@Mixin(ItemInHandRenderer.class)
public interface ItemInHandRendererAccess {
	@Invoker("renderPlayerArm")
	void offhandparry$renderPlayerArm(PoseStack pose, MultiBufferSource buffer, int light,
			float equipProgress, float swingProgress, HumanoidArm arm);
}
