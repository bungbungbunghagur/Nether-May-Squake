package dev.ultramovement.mixin;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Crouch is the mod's slam and slide key, so holding it never applies vanilla's crouch pose.
 * Vanilla would switch a shift-holding player to {@code Pose.CROUCHING} (hitbox 0.6 x 1.5 and eye
 * height 1.27), which lingers after a slam landing or a stopped slide while the button stays held.
 * This runs at the end of the pose update and replaces that crouch pose with standing when there is
 * room, or swimming (0.6 tall) when a low ceiling blocks standing. The hitbox and eye height follow
 * the pose, so both stay at their standing (or swimming) values until the key is released.
 */
@Mixin(Player.class)
public abstract class PlayerCrouchPoseMixin {
    @Inject(method = "updatePlayerPose", at = @At("TAIL"))
    private void ultramovement$noVanillaCrouchPose(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (player.getPose() != Pose.CROUCHING) {
            return;
        }
        if (!player.isShiftKeyDown() || player.getAbilities().flying) {
            return;
        }
        Pose pose;
        if (player.isSpectator() || player.isPassenger()) {
            pose = Pose.STANDING;
        } else if (player.level().noCollision(player, player.getDimensions(Pose.STANDING)
                .makeBoundingBox(player.position()).deflate(1.0E-7))) {
            pose = Pose.STANDING;
        } else {
            pose = Pose.SWIMMING;
        }
        player.setPose(pose);
    }
}
