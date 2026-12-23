package com.nethermaysquake.compat.mixin;

import java.lang.reflect.Method;

import com.nethermaysquake.client.EthanAnimClient;
import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.net.EthanAnimPayload;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives phase 2 Ethan Prime poses for each Minos move on Belowland's humanoid model. Belowland's
 * Ethan is a plain humanoid mob with no attack animation of its own, so without this he only
 * slides around in the default standing pose.
 */
@Mixin(targets = "com.lock.belowland.entity.client.EthanModel")
public abstract class BelowlandEthanModelMixin {
    @Inject(method = "setupAnim(Lcom/lock/belowland/entity/EthanEntity;FFFFF)V", at = @At("TAIL"), remap = false)
    private void nethermaysquake$ethanPrimeAnimation(@Coerce LivingEntity entity, float limbSwing,
            float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
            CallbackInfo ci) {
        if (entity == null || !BelowlandCompat.primeBossesEnabled()
                || !BelowlandCompat.isPhaseTwoEthan(entity)) {
            return;
        }
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        ModelPart head = model.head;
        ModelPart body = model.body;
        ModelPart rightArm = model.rightArm;
        ModelPart leftArm = model.leftArm;
        ModelPart rightLeg = model.rightLeg;
        ModelPart leftLeg = model.leftLeg;

        int anim = EthanAnimClient.animFor(entity.getId());
        float p = anim == 0 ? 0.0F : EthanAnimClient.progressFor(entity.getId());

        if (anim == EthanAnimPayload.PHASE_TRANSITION) {
            // Reuse Belowland's own enrage transition pose (the phase 2 cutscene animation).
            applyBelowlandEnragePose(model, p * 251.0F);
            return;
        }
        if (anim == EthanAnimPayload.OUTRO) {
            applyOutroPose(model, p, ageInTicks);
            return;
        }

        // Floating battle stance so he is never frozen in the default standing pose.
        float breathe = (float) Math.sin(ageInTicks * 0.12F);
        rightArm.xRot += -0.16F + breathe * 0.04F;
        leftArm.xRot += -0.16F - breathe * 0.04F;
        rightArm.zRot += -0.12F - breathe * 0.03F;
        leftArm.zRot += 0.12F + breathe * 0.03F;
        rightLeg.xRot += 0.03F * breathe;
        leftLeg.xRot -= 0.03F * breathe;

        if (anim == 0) {
            return;
        }
        float pulse = (float) Math.sin(p * Math.PI);
        float ease = pulse * pulse;

        switch (anim) {
            case EthanAnimPayload.PUNCH_RIGHT -> {
                rightArm.xRot = -1.5F * pulse - 0.1F;
                rightArm.zRot = -0.05F;
                body.yRot = -0.35F * pulse;
                leftArm.xRot += 0.35F * pulse;
                leftArm.zRot += 0.25F * pulse;
            }
            case EthanAnimPayload.PUNCH_LEFT -> {
                leftArm.xRot = -1.5F * pulse - 0.1F;
                leftArm.zRot = 0.05F;
                body.yRot = 0.35F * pulse;
                rightArm.xRot += 0.35F * pulse;
                rightArm.zRot -= 0.25F * pulse;
            }
            case EthanAnimPayload.KICK_RIGHT -> {
                rightLeg.xRot = -1.45F * ease;
                rightLeg.yRot = 0.0F;
                rightLeg.zRot = 0.0F;
                body.xRot += 0.22F * ease;
                body.yRot += 0.2F * ease;
                rightArm.xRot += 0.45F * ease;
                leftArm.xRot += -0.6F * ease;
                leftLeg.xRot = 0.15F * ease;
            }
            case EthanAnimPayload.KICK_LEFT -> {
                leftLeg.xRot = -1.45F * ease;
                leftLeg.yRot = 0.0F;
                leftLeg.zRot = 0.0F;
                body.xRot += 0.22F * ease;
                body.yRot -= 0.2F * ease;
                leftArm.xRot += 0.45F * ease;
                rightArm.xRot += -0.6F * ease;
                rightLeg.xRot = 0.15F * ease;
            }
            case EthanAnimPayload.DROPKICK -> {
                body.xRot += 1.05F * ease;
                rightLeg.xRot = -1.55F * ease;
                leftLeg.xRot = -1.55F * ease;
                rightLeg.zRot = 0.08F * ease;
                leftLeg.zRot = -0.08F * ease;
                rightArm.xRot = 0.55F * ease + 0.1F;
                leftArm.xRot = 0.55F * ease + 0.1F;
                rightArm.zRot = -0.25F * ease;
                leftArm.zRot = 0.25F * ease;
                head.xRot += -0.45F * ease;
            }
            case EthanAnimPayload.DIVE -> {
                body.xRot += 0.85F * ease;
                rightLeg.xRot = -1.1F * ease;
                leftLeg.xRot = 0.55F * ease;
                rightArm.xRot = -2.2F * ease;
                leftArm.xRot = -1.2F * ease;
                rightArm.zRot = -0.2F * ease;
                leftArm.zRot = 0.3F * ease;
                head.xRot += -0.55F * ease;
            }
            case EthanAnimPayload.SLAM -> {
                float raise = p < 0.4F ? smooth(p / 0.4F)
                        : 1.0F - smooth((p - 0.4F) / 0.6F);
                float slam = p < 0.4F ? 0.0F : smooth((p - 0.4F) / 0.6F);
                rightArm.xRot = -2.85F * raise + 0.25F * slam;
                leftArm.xRot = -2.85F * raise + 0.25F * slam;
                rightArm.zRot = -0.35F * raise;
                leftArm.zRot = 0.35F * raise;
                body.xRot += 0.35F * slam;
                rightLeg.xRot += -0.25F * slam;
                leftLeg.xRot += -0.25F * slam;
            }
            case EthanAnimPayload.UPPERCUT -> {
                rightArm.xRot = -2.6F * pulse;
                rightArm.zRot = -0.1F;
                body.xRot += -0.25F * pulse;
                body.yRot += 0.25F * pulse;
                rightLeg.xRot += 0.3F * pulse;
                leftArm.xRot += 0.35F * pulse;
            }
            case EthanAnimPayload.OVERHEAD -> {
                float chop = p < 0.55F
                        ? -2.8F * smooth(p / 0.55F)
                        : -2.8F + 3.3F * smooth((p - 0.55F) / 0.45F);
                rightArm.xRot = chop;
                leftArm.xRot = chop;
                rightArm.zRot = -0.15F;
                leftArm.zRot = 0.15F;
                float down = smooth(p);
                body.xRot += 0.4F * down;
                head.xRot += 0.25F * down;
            }
            case EthanAnimPayload.SERPENT_THROW -> {
                rightArm.xRot = -1.5F * pulse - 0.1F;
                rightArm.zRot = -0.4F * pulse;
                body.yRot = -0.45F * pulse;
                leftArm.xRot += -0.35F * pulse;
            }
            default -> {
            }
        }
    }

    private static float smooth(float value) {
        float x = Math.max(0.0F, Math.min(1.0F, value));
        return x * x * (3.0F - 2.0F * x);
    }

    private static Method belowlandEnrageApply;
    private static boolean belowlandEnrageChecked;

    /** Calls Belowland's package-private EthanEnragePose.apply(EthanModel, float) reflectively. */
    private static void applyBelowlandEnragePose(Object model, float frame) {
        if (!belowlandEnrageChecked) {
            belowlandEnrageChecked = true;
            try {
                Class<?> pose = Class.forName("com.lock.belowland.entity.client.EthanEnragePose");
                Class<?> modelClass = Class.forName("com.lock.belowland.entity.client.EthanModel");
                belowlandEnrageApply = pose.getDeclaredMethod("apply", modelClass, float.class);
                belowlandEnrageApply.setAccessible(true);
            } catch (Throwable ignored) {
                belowlandEnrageApply = null;
            }
        }
        if (belowlandEnrageApply != null) {
            try {
                belowlandEnrageApply.invoke(null, model, frame);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Limp floating pose for the Minos Prime outro, shaking harder as he breaks apart. */
    private static void applyOutroPose(HumanoidModel<?> model, float progress, float ageInTicks) {
        ModelPart head = model.head;
        ModelPart body = model.body;
        ModelPart rightArm = model.rightArm;
        ModelPart leftArm = model.leftArm;
        ModelPart rightLeg = model.rightLeg;
        ModelPart leftLeg = model.leftLeg;
        float lift = smooth(Math.min(1.0F, progress / 0.65F));
        float breaking = smooth((progress - 0.72F) / 0.28F);
        float sway = (float) Math.sin(ageInTicks * 0.16F);
        float shake = (float) Math.sin(ageInTicks * 1.9F) * (0.015F + breaking * 0.09F);
        // Arms spread out and up, legs dangle as he rises.
        rightArm.xRot = -0.45F * lift + sway * 0.05F + shake;
        leftArm.xRot = -0.45F * lift - sway * 0.05F - shake;
        rightArm.zRot = -1.05F * lift - shake;
        leftArm.zRot = 1.05F * lift + shake;
        body.xRot = -0.18F * lift + shake * 0.5F;
        body.zRot = shake;
        head.xRot = -0.4F * lift + shake;
        head.zRot = -shake * 1.5F;
        rightLeg.xRot = 0.12F * lift + sway * 0.08F;
        leftLeg.xRot = -0.08F * lift - sway * 0.08F;
        rightLeg.zRot = -0.08F * lift;
        leftLeg.zRot = 0.08F * lift;
    }
}
