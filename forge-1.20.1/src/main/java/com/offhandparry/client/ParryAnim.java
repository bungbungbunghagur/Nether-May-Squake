package com.offhandparry.client;

import net.minecraft.util.Mth;

/**
 * The deflect clip, used only for parried projectiles, primed TNT and boosted shots. Melee parries
 * and the plain punch keep vanilla's offhand swing, so this never plays for those.
 *
 * <p>It is built procedurally in camera space rather than from bone keyframes: a bone-space import
 * has to be re-mapped onto a first-person arm that is already raised ~65 degrees, and that mapping
 * kept pointing the hand up or sideways. Here every number is what the viewer sees - {@code z}
 * forward, {@code x} toward screen centre, {@code y} up, plus a small pitch.</p>
 *
 * <p>The gesture is the ULTRAKILL feedbacker jab: the arm snaps straight out fast, holds for a beat,
 * then draws back.</p>
 */
final class ParryAnim {
	/** 0.42s: out in 0.095s, held to 0.22s, back by 0.42s. */
	static final ParryAnim DEFLECT = new ParryAnim(0.42F, 0.095F, 0.22F, 0.40F, 0.14F, 0.03F, 26.0F);

	private final float duration;
	/** Seconds to full extension. */
	private final float outTime;
	/** Seconds the arm stays extended. */
	private final float holdUntil;
	/** Forward travel at full extension, in blocks. */
	private final float reach;
	/** Travel toward screen centre at full extension, in blocks. */
	private final float inward;
	/** Upward travel at full extension, in blocks. */
	private final float rise;
	/** Fist pitch at full extension, in degrees (applied negated). */
	private final float pitch;

	private ParryAnim(float duration, float outTime, float holdUntil, float reach, float inward,
			float rise, float pitch) {
		this.duration = duration;
		this.outTime = outTime;
		this.holdUntil = holdUntil;
		this.reach = reach;
		this.inward = inward;
		this.rise = rise;
		this.pitch = pitch;
	}

	long durationMillis() {
		return (long) (duration * 1000.0F);
	}

	/**
	 * Samples the clip, returning the hand transform as {@code {x, y, z, rotX, rotY, rotZ}} relative
	 * to the rest pose: translation in blocks, rotation in degrees. {@code mirror} is a left-handed
	 * player, whose offhand is the other arm, so the lateral axis flips.
	 */
	float[] sample(float seconds, boolean mirror) {
		float extension = extension(seconds);
		float side = mirror ? -1.0F : 1.0F;

		return new float[] {
				-inward * extension * side,
				rise * extension,
				-reach * extension,
				-pitch * extension,
				0.0F,
				0.0F};
	}

	/** 0 at rest, 1 at full extension: fast out, hold, slower draw back. */
	private float extension(float seconds) {
		if (seconds <= 0.0F) {
			return 0.0F;
		}

		if (seconds < outTime) {
			float progress = seconds / outTime;

			return 1.0F - (1.0F - progress) * (1.0F - progress);
		}

		if (seconds < holdUntil) {
			return 1.0F;
		}

		if (seconds < duration) {
			float progress = (seconds - holdUntil) / (duration - holdUntil);

			return Mth.clamp(1.0F - progress * progress, 0.0F, 1.0F);
		}

		return 0.0F;
	}

	/** Fades the empty-hand arm in and out so it does not pop on screen. */
	float visibility(float seconds) {
		float fadeIn = Mth.clamp(seconds / 0.03F, 0.0F, 1.0F);
		float fadeOut = Mth.clamp((duration - seconds) / 0.05F, 0.0F, 1.0F);

		return Math.min(fadeIn, fadeOut);
	}
}
