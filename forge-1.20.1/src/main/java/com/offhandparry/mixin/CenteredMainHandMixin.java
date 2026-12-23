package com.offhandparry.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nethermaysquake.config.MovementConfig;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quake's viewmodel: the main hand held in the middle of the screen instead of off to one side.
 *
 * <p>Vanilla offsets the arm by 0.56 blocks to whatever side it is on. Cancelling that offset after
 * the pose has been pushed for this hand centres the arm and whatever it holds, and leaves the
 * offhand where it is.</p>
 */
@Mixin(ItemInHandRenderer.class)
public class CenteredMainHandMixin {
	@Inject(
			method = "renderArmWithItem",
			at = @At(value = "INVOKE",
					target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
					ordinal = 0,
					shift = At.Shift.AFTER))
	private void nethermaysquake$centerMainHand(AbstractClientPlayer player, float partialTicks,
			float pitch, InteractionHand hand, float swingProgress, ItemStack stack,
			float equipProgress, PoseStack pose, MultiBufferSource buffer, int light,
			CallbackInfo ci) {
		if (hand != InteractionHand.MAIN_HAND || !MovementConfig.get().centerMainHand) {
			return;
		}

		int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
		pose.translate(-side * 0.56F, 0.0F, 0.0F);
	}
}
