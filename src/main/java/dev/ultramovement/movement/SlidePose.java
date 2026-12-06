package dev.ultramovement.movement;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * A sliding player has to be shorter than a block. {@code Pose.SWIMMING} is the only
 * vanilla player pose below one block (0.6 x 0.6), and setting the pose already
 * refreshes the hitbox because {@code Entity#onSyncedDataUpdated} resizes on
 * {@code DATA_POSE}. NeoForge's forced pose keeps the game from snapping back to
 * standing/crouching while the player is still under an obstacle.
 */
public final class SlidePose {
    private SlidePose() {
    }

    public static void setSliding(Player player, boolean sliding) {
        if (sliding) {
            if (player.getForcedPose() != Pose.SWIMMING) {
                player.setForcedPose(Pose.SWIMMING);
            }
            if (player.getPose() != Pose.SWIMMING) {
                player.setPose(Pose.SWIMMING);
            }
        } else if (player.getForcedPose() == Pose.SWIMMING) {
            // Clearing this lets vanilla pick standing/crouching again next tick, and it
            // still falls back to SWIMMING when there is no room to stand up.
            player.setForcedPose(null);
        }
    }
}
