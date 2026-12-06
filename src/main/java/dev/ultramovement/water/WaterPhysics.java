package dev.ultramovement.water;

import com.nethermaysquake.config.MovementConfig;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Water, for players, is not water: it is ordinary air with lower gravity.
 *
 * <p>Removing it is a single, narrow decision — a player in water is not affected by fluids and
 * falls with the configured water gravity — so vanilla's swim, buoyancy, drag and sink branches in
 * {@code LivingEntity#travel} never run and normal land/air movement takes over. Water currents,
 * drowning and everything that is not movement physics are left exactly as vanilla has them.</p>
 */
public final class WaterPhysics {
    private WaterPhysics() {
    }

    /** Whether vanilla water physics must be skipped for this entity right now. */
    public static boolean removedFor(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        if (player.isSpectator() || player.getAbilities().flying || player.isPassenger()) {
            return false;
        }
        if (!MovementConfig.get().removeWaterPhysics) {
            return false;
        }
        // Lava keeps its own physics: it is meant to hurt.
        return player.isInWater() && !player.isInLava();
    }
}
