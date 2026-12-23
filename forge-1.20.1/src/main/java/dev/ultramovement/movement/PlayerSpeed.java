package dev.ultramovement.movement;

import dev.ultramovement.UltraMovement;
import com.nethermaysquake.config.MovementConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Sprinting is removed and the walk speed attribute is left alone: walking speed is applied
 * directly to the player's velocity every tick, which is the only way to make it exact.
 */
public final class PlayerSpeed {
    /** Left over from the attribute based speed; removed so old saves go back to normal. */
    private static final ResourceLocation WALK_SPEED_ID = UltraMovement.id("walk_speed");

    private PlayerSpeed() {
    }

    public static void apply(Player player) {
        MovementConfig config = MovementConfig.get();

        // No running: without the sprint flag the game never adds the +30% sprint modifier,
        // and sprint jumping does not get its forward boost either.
        if (!config.allowSprinting && player.isSprinting()) {
            player.setSprinting(false);
        }

        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(com.nethermaysquake.compat.AttrCompat.uuid(WALK_SPEED_ID)) != null) {
            speed.removeModifier(com.nethermaysquake.compat.AttrCompat.uuid(WALK_SPEED_ID));
        }

        // Stepping up a block instead of being stopped dead by it: vanilla players manage 0.6,
        // which is less than a full block. Setting it on both sides keeps the client and the
        // server agreeing about where the player can walk.
        if (player.maxUpStep() != config.stepHeight) {
            player.setMaxUpStep((float) config.stepHeight);
        }
    }
}
