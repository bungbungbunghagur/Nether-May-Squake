package com.offhandparry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.offhandparry.arm.ArmType;
import com.nethermaysquake.config.NetherMaySquakeConfig;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Draws the player's offhand arm with its arm skin, and nothing else: the rest of the model keeps
 * the player's own skin.
 *
 * <p>The original arm is hidden while the player is drawn (see the render events), so this is the
 * arm itself rather than a shell around it. The player's own sleeve is hidden with it, and the
 * arm skin draws its own outer layer in its place.</p>
 */
public final class ArmSkinLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public ArmSkinLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** The offhand arm of this player: the one the mod throws out. */
	static HumanoidArm offhand(AbstractClientPlayer player) {
		return player.getMainArm().getOpposite();
	}

	static ModelPart arm(PlayerModel<AbstractClientPlayer> model, HumanoidArm side) {
		return side == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
	}

	static ModelPart sleeve(PlayerModel<AbstractClientPlayer> model, HumanoidArm side) {
		return side == HumanoidArm.LEFT ? model.leftSleeve : model.rightSleeve;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
			float netHeadYaw, float headPitch) {
		if (!NetherMaySquakeConfig.armSkins() || player.isInvisible()) {
			return;
		}

		HumanoidArm side = offhand(player);
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
		ArmType type = ArmClientState.of(player.getUUID());

		ArmSkinRenderer.render(pose, buffers, light, arm(getParentModel(), side),
				sleeve(getParentModel(), side), ArmTextures.of(type, slim));
	}

	/** Puts the model's arm parts back the way the player's own render expects them. */
	static void restore(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player) {
		model.leftArm.visible = true;
		model.rightArm.visible = true;
		model.leftSleeve.visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
		model.rightSleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
	}
}
