package dev.ultramovement;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/**
 * Damage types this mod deals. Slam impact has its own type rather than a plain player
 * attack, so anything that reads damage sources (style meters, damage indicators, kill
 * counters) can tell a slam kill apart from a sword hit.
 */
public final class UltraDamageTypes {
    public static final ResourceKey<DamageType> SLAM =
            ResourceKey.create(Registries.DAMAGE_TYPE, UltraMovement.id("slam"));

    private UltraDamageTypes() {
    }
}
