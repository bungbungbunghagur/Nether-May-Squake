package dev.ultramovement.survival;

import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * ULTRAKILL blood healing. Each qualifying attack calls in with its own value from the table
 * instead of healing off raw damage dealt:
 * <ul>
 *   <li>Punch torso: 10 HP, limb: 20 HP, critical / no weak point: 30 HP</li>
 *   <li>Knuckleblaster shockwave: 3 HP per enemy hit, up to 15 HP per shockwave</li>
 *   <li>Knuckleblaster or ground slam fatal hit: 120 HP</li>
 *   <li>Whiplash: 10 HP</li>
 *   <li>Ground slam non-fatal hit: 10 HP</li>
 * </ul>
 * Healing only happens when the mob is close enough ({@code bloodHealRadius}, measured between
 * hitboxes), enemies are within the same limit, and the player is not already at full health.
 */
public final class BloodHeal {
    public static final float PUNCH_TORSO = 10.0F;
    public static final float PUNCH_LIMB = 20.0F;
    public static final float PUNCH_CRITICAL = 30.0F;
    public static final float SHOCKWAVE_PER_HIT = 3.0F;
    public static final float SHOCKWAVE_MAX = 15.0F;
    public static final float FATAL = 120.0F;
    public static final float WHIPLASH = 10.0F;
    public static final float SLAM_HIT = 10.0F;

    /** Height fraction on the target's box at or above which a punch counts as critical. */
    private static final double CRITICAL_HEIGHT_FRACTION = 0.72D;
    /** Below this height fraction a punch counts as a limb (legs). */
    private static final double LEG_HEIGHT_FRACTION = 0.35D;
    /** Fraction of the half-width from the centre where a hit counts as a limb (arm or leg). */
    private static final double LIMB_SIDE_FRACTION = 0.28D;
    /** How far the look ray is followed when finding where on the target a punch lands. */
    private static final double PUNCH_RAY_LENGTH = 6.0D;

    private BloodHeal() {
    }

    /** Heals one close-range hit on {@code target}. */
    public static void healTarget(ServerPlayer player, LivingEntity target, float amount) {
        if (!inRange(player, target)) {
            return;
        }
        heal(player, amount);
    }

    /** True when the mob's hitbox is within the blood heal radius of the player's hitbox. */
    public static boolean inRange(ServerPlayer player, LivingEntity target) {
        MovementConfig config = MovementConfig.get();
        if (!config.bloodHealEnabled) {
            return false;
        }
        if (gapBetween(target.getBoundingBox(), player.getBoundingBox()) > config.bloodHealRadius) {
            return false;
        }
        return true;
    }

    /** Heals the player directly, if healing is on and health is missing. */
    public static void heal(ServerPlayer player, float amount) {
        MovementConfig config = MovementConfig.get();
        if (!config.bloodHealEnabled || amount <= 0.0F) {
            return;
        }
        if (player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        player.heal(amount);
        if (config.soundsEnabled) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.HP_GET.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /**
     * Which body part a punch hit, from the look ray through the target's box: the top of the box is
     * the head (critical, 30 HP), the sides and lower legs are limbs (20 HP), the rest is torso
     * (10 HP). Creatures with no weak point (slimes and magma cubes) always give the critical 30 HP.
     */
    public static float punchAmount(ServerPlayer player, LivingEntity target) {
        if (target instanceof Slime) {
            return PUNCH_CRITICAL;
        }
        AABB box = target.getBoundingBox();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F).normalize();
        Optional<Vec3> hit = box.clip(eye, eye.add(look.scale(PUNCH_RAY_LENGTH)));
        if (hit.isEmpty()) {
            return PUNCH_TORSO;
        }
        Vec3 point = hit.get();
        double height = Math.max(box.getYsize(), 1.0E-4D);
        double heightFraction = (point.y - box.minY) / height;
        if (heightFraction >= CRITICAL_HEIGHT_FRACTION) {
            return PUNCH_CRITICAL;
        }
        double sideX = Math.abs(point.x - box.getCenter().x);
        double sideZ = Math.abs(point.z - box.getCenter().z);
        boolean onSide = sideX >= box.getXsize() * LIMB_SIDE_FRACTION
                || sideZ >= box.getZsize() * LIMB_SIDE_FRACTION;
        if (onSide || heightFraction < LEG_HEIGHT_FRACTION) {
            return PUNCH_LIMB;
        }
        return PUNCH_TORSO;
    }

    /** Straight-line gap between two hitboxes, in blocks: zero when they touch or overlap. */
    public static double gapBetween(AABB a, AABB b) {
        double dx = Math.max(0.0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
        double dy = Math.max(0.0, Math.max(a.minY - b.maxY, b.minY - a.maxY));
        double dz = Math.max(0.0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
