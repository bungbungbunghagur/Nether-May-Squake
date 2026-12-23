package dev.ultramovement.movement;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * A sliding player has to be shorter than a block. {@code Pose.SWIMMING} is the only
 * vanilla player pose below one block (0.6 x 0.6), and setting the pose already
 * refreshes the hitbox because {@code Entity#onSyncedDataUpdated} resizes on
 * {@code DATA_POSE}. NeoForge's forced pose keeps the game from snapping back to
 * standing/crouching while the player is still under an obstacle.
 *
 * <p>The slide also counts as a crouch for anything that asks. A sliding player is tracked here so
 * {@code Entity#isCrouching} can answer yes while they are down: that is a lie about the pose and
 * nothing else. The hitbox, the eye height, the speed and the input all stay exactly as they are,
 * because the slide itself never crouches.</p>
 */
public final class SlidePose {
    /** Who is sliding right now, on whichever side asked. */
    private static final Set<UUID> SLIDING = ConcurrentHashMap.newKeySet();

    private SlidePose() {
    }

    public static void setSliding(Player player, boolean sliding) {
        if (sliding) {
            SLIDING.add(player.getUUID());

            if (player.getForcedPose() != Pose.SWIMMING) {
                player.setForcedPose(Pose.SWIMMING);
            }
            if (player.getPose() != Pose.SWIMMING) {
                player.setPose(Pose.SWIMMING);
            }
        } else {
            SLIDING.remove(player.getUUID());

            if (player.getForcedPose() == Pose.SWIMMING) {
                // Clearing this lets vanilla pick standing/crouching again next tick, and it
                // still falls back to SWIMMING when there is no room to stand up.
                player.setForcedPose(null);
            }
        }
    }

    /**
     * True while this player is sliding, which is the only thing that makes them count as crouching
     * without actually crouching.
     */
    public static boolean isSliding(Player player) {
        return SLIDING.contains(player.getUUID());
    }
}
