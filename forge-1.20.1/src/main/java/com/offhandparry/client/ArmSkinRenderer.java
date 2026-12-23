package com.offhandparry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * Draws one arm with an arm skin instead of the player's own skin. Only that arm part is rendered,
 * so the rest of the player keeps their skin.
 *
 * <p>The arm it replaces is hidden while the player is drawn, so this is the arm, not a shell over
 * it: no gap, no z-fighting, and the size is exactly the player's own.</p>
 */
public final class ArmSkinRenderer {
	private static PlayerModel<Player> wideModel;
	private static PlayerModel<Player> slimModel;

	private ArmSkinRenderer() {
	}

	/**
	 * The first-person arm. The transform is vanilla's own for this view, so the arm lands where the
	 * player's normally would and the swing pose still reads.
	 */
	public static void drawFirstPerson(PoseStack pose, MultiBufferSource buffers, int light, HumanoidArm side,
			float swingProgress, float equipProgress, ResourceLocation texture, boolean slimArm) {
		boolean right = side == HumanoidArm.RIGHT;
		float f = right ? 1.0F : -1.0F;
		float root = Mth.sqrt(swingProgress);
		float drop = -0.3F * Mth.sin(root * (float) Math.PI);
		float lift = 0.4F * Mth.sin(root * ((float) Math.PI * 2.0F));
		float back = -0.4F * Mth.sin(swingProgress * (float) Math.PI);
		pose.translate(f * (drop + 0.64F), lift - 0.6F + equipProgress * -0.6F, back - 0.72F);
		pose.mulPose(Axis.YP.rotationDegrees(f * 45.0F));
		float twist = Mth.sin(swingProgress * swingProgress * (float) Math.PI);
		float swing = Mth.sin(root * (float) Math.PI);
		pose.mulPose(Axis.YP.rotationDegrees(f * swing * 70.0F));
		pose.mulPose(Axis.ZP.rotationDegrees(f * twist * -20.0F));
		pose.translate(f * -1.0F, 3.6F, 3.5F);
		pose.mulPose(Axis.ZP.rotationDegrees(f * 120.0F));
		pose.mulPose(Axis.XP.rotationDegrees(200.0F));
		pose.mulPose(Axis.YP.rotationDegrees(f * -135.0F));
		pose.translate(f * 5.6F, 0.0F, 0.0F);

		PlayerModel<Player> model = model(slimArm);
		render(pose, buffers, light, right ? model.rightArm : model.leftArm,
				right ? model.rightSleeve : model.leftSleeve, texture);
	}

	/**
	 * Draws a single arm part from whatever model is in hand, at exactly the arm's own size: the arm
	 * it belongs to is not drawn by the player's own render, so there is nothing to cover up.
	 *
	 * <p>That hidden arm is switched back on for this one draw: {@link ModelPart#render} skips a part
	 * that is not visible, which would otherwise leave the player with no arm at all.</p>
	 */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm,
			ModelPart sleeve, ResourceLocation texture) {
		renderPart(pose, buffers, light, arm, texture);
		// The arm skin's own outer layer (its sleeve): skins keep a second layer on these UVs, and
		// without drawing it the arm looks flat next to the player's own skin.
		renderPart(pose, buffers, light, sleeve, texture);
	}

	private static void renderPart(PoseStack pose, MultiBufferSource buffers, int light, ModelPart part,
			ResourceLocation texture) {
		boolean visible = part.visible;
		part.visible = true;
		part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light,
				OverlayTexture.NO_OVERLAY);
		part.visible = visible;
	}

	private static PlayerModel<Player> model(boolean slimArm) {
		if (slimArm) {
			if (slimModel == null) {
				slimModel = bake(ModelLayers.PLAYER_SLIM, true);
			}

			return slimModel;
		}

		if (wideModel == null) {
			wideModel = bake(ModelLayers.PLAYER, false);
		}

		return wideModel;
	}

	private static PlayerModel<Player> bake(ModelLayerLocation layer, boolean slim) {
		PlayerModel<Player> model = new PlayerModel<>(
				Minecraft.getInstance().getEntityModels().bakeLayer(layer), slim);

		// Only an arm and its sleeve are ever drawn; a part has to be visible to render at all.
		model.setAllVisible(false);
		model.rightArm.visible = true;
		model.leftArm.visible = true;
		model.rightSleeve.visible = true;
		model.leftSleeve.visible = true;

		return model;
	}
}
