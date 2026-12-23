package dev.ultramovement.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Forgiving close-range hit detection for the mace: a 2x2x2 block box held in front of the
 * player and turned with their view, so it reaches forward and diagonally just as far as it does
 * sideways. The box is placed from the player's current position and view every swing, and is
 * clipped by the plane through the player's eyes so no part of it goes behind the camera.
 */
public final class MaceHitbox {
	/** Half width and height of the 2-block box, in blocks. */
	private static final double CUBE_HALF_EXTENT = 1.0D;
	/** How far the box reaches in front of the player, in blocks. */
	private static final double CUBE_FORWARD_REACH = 2.0D;
	/** Extra search room so large mobs whose centre is outside the box are still checked. */
	private static final double SEARCH_MARGIN = 4.0D;
	private static final double SEPARATION_EPSILON = 1.0E-7D;
	private static final Vec3 X_AXIS = new Vec3(1.0D, 0.0D, 0.0D);
	private static final Vec3 Y_AXIS = new Vec3(0.0D, 1.0D, 0.0D);
	private static final Vec3 Z_AXIS = new Vec3(0.0D, 0.0D, 1.0D);
	private static final Vec3[] WORLD_AXES = { X_AXIS, Y_AXIS, Z_AXIS };

	private MaceHitbox() {
	}

	/** Closest living target whose hitbox overlaps the front 2-block box, or null. */
	public static Entity findTarget(Player player) {
		if (player == null || player.level() == null) {
			return null;
		}

		Vec3 eye = player.getEyePosition();
		Vec3 forward = player.getViewVector(1.0F);

		if (forward.lengthSqr() < 1.0E-6D) {
			return null;
		}

		forward = forward.normalize();

		// Right stays level with the player's yaw; up is square to both so the box turns with
		// yaw and pitch.
		double yaw = Math.toRadians(player.getYRot());
		Vec3 right = new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));
		Vec3 up = right.cross(forward).normalize();

		Vec3 playerCenter = player.getBoundingBox().getCenter();

		// Start at the player's centre plane, or at the eye plane when looking up, so no part of
		// the box sits behind the camera.
		double eyeForward = eye.subtract(playerCenter).dot(forward);
		double back = Math.max(0.0D, eyeForward);

		if (back >= CUBE_FORWARD_REACH) {
			return null;
		}

		double halfDepth = (CUBE_FORWARD_REACH - back) * 0.5D;
		Vec3 boxCenter = playerCenter.add(forward.scale(back + halfDepth));

		AABB search = boxBounds(boxCenter, right, up, forward,
				CUBE_HALF_EXTENT, CUBE_HALF_EXTENT, halfDepth).inflate(SEARCH_MARGIN);

		Entity best = null;
		double bestDistance = Double.MAX_VALUE;

		for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class,
				search, entity -> canHit(player, entity))) {
			AABB box = candidate.getBoundingBox();

			if (!overlapsOrientedBox(box, boxCenter, right, up, forward,
					CUBE_HALF_EXTENT, CUBE_HALF_EXTENT, halfDepth)) {
				continue;
			}

			if (!player.hasLineOfSight(candidate)) {
				continue;
			}

			double distance = box.distanceToSqr(eye);

			if (distance < bestDistance) {
				bestDistance = distance;
				best = candidate;
			}
		}

		return best;
	}

	private static boolean canHit(Player player, LivingEntity entity) {
		return entity != player && entity.isAlive() && !entity.isSpectator()
				&& entity.isAttackable() && !entity.isInvulnerable()
				&& !entity.isPassenger() && !player.isAlliedTo(entity);
	}

	/** World-aligned bounds around an oriented box, used only to widen the entity search. */
	private static AABB boxBounds(Vec3 center, Vec3 right, Vec3 up, Vec3 forward,
			double halfRight, double halfUp, double halfForward) {
		double ex = Math.abs(right.x) * halfRight + Math.abs(up.x) * halfUp + Math.abs(forward.x) * halfForward;
		double ey = Math.abs(right.y) * halfRight + Math.abs(up.y) * halfUp + Math.abs(forward.y) * halfForward;
		double ez = Math.abs(right.z) * halfRight + Math.abs(up.z) * halfUp + Math.abs(forward.z) * halfForward;
		return new AABB(center.x - ex, center.y - ey, center.z - ez,
				center.x + ex, center.y + ey, center.z + ez);
	}

	/**
	 * Exact overlap test between an axis-aligned mob box and an oriented box, using the separating
	 * axis theorem. Both boxes are checked on the world axes, the oriented axes, and the cross
	 * products of each pair.
	 */
	private static boolean overlapsOrientedBox(AABB box, Vec3 center, Vec3 right, Vec3 up, Vec3 forward,
			double halfRight, double halfUp, double halfForward) {
		double halfX = (box.maxX - box.minX) * 0.5D;
		double halfY = (box.maxY - box.minY) * 0.5D;
		double halfZ = (box.maxZ - box.minZ) * 0.5D;
		Vec3 offset = box.getCenter().subtract(center);
		Vec3[] orientedAxes = { right, up, forward };
		double[] orientedHalves = { halfRight, halfUp, halfForward };

		for (Vec3 axis : WORLD_AXES) {
			if (axisSeparates(axis, offset, halfX, halfY, halfZ, orientedAxes, orientedHalves)) {
				return false;
			}
		}

		for (Vec3 axis : orientedAxes) {
			if (axisSeparates(axis, offset, halfX, halfY, halfZ, orientedAxes, orientedHalves)) {
				return false;
			}
		}

		for (Vec3 orientedAxis : orientedAxes) {
			for (Vec3 worldAxis : WORLD_AXES) {
				Vec3 axis = orientedAxis.cross(worldAxis);

				if (axis.lengthSqr() < 1.0E-8D) {
					continue;
				}

				if (axisSeparates(axis, offset, halfX, halfY, halfZ, orientedAxes, orientedHalves)) {
					return false;
				}
			}
		}

		return true;
	}

	/** True when both boxes are fully apart along the given axis. */
	private static boolean axisSeparates(Vec3 axis, Vec3 offset, double halfX, double halfY, double halfZ,
			Vec3[] orientedAxes, double[] orientedHalves) {
		double boxRadius = halfX * Math.abs(axis.x) + halfY * Math.abs(axis.y) + halfZ * Math.abs(axis.z);
		double orientedRadius = 0.0D;

		for (int i = 0; i < orientedAxes.length; i++) {
			orientedRadius += orientedHalves[i] * Math.abs(orientedAxes[i].dot(axis));
		}

		return Math.abs(offset.dot(axis)) > boxRadius + orientedRadius + SEPARATION_EPSILON;
	}
}
