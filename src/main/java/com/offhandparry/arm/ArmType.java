package com.offhandparry.arm;

/**
 * The offhand arms. The feedbacker is the parrying fist; the knuckleblaster is the heavy one:
 * a smaller hit up front, then a shockwave once the fist has landed. The whiplash is the green one:
 * it throws a spear on a winch and pulls, and never takes the other two's place.
 */
public enum ArmType {
	FEEDBACKER("feedbacker", 4.0F, 10, 0.4D),
	// Five hearts of punch, and six tenths of a second to match ULTRAKILL's heavy fist: the blast
	// lands during the cooldown.
	KNUCKLEBLASTER("knuckleblaster", 10.0F, 12, 0.25D),
	// Half a second, as in ULTRAKILL: the arm comes back almost at once.
	WHIPLASH("whiplash", 0.2F, 10, 0.0D);

	/**
	 * How long the bob takes to come back to the hand once the winch lets go (0.6s). The arm cannot
	 * throw again until it is home, and the first-person reel runs on the same clock.
	 */
	public static final int WHIPLASH_REEL_TICKS = 12;
	/**
	 * The longest a whippet can be out of action: a whiff at full reach still has to fly 25 blocks
	 * out (8 ticks) before the reel, so the arm is held for both.
	 */
	public static final int WHIPLASH_PULLBACK_TICKS = 20;

	private final String id;
	private final float punchDamage;
	private final int cooldownTicks;
	private final double knockback;

	ArmType(String id, float punchDamage, int cooldownTicks, double knockback) {
		this.id = id;
		this.punchDamage = punchDamage;
		this.cooldownTicks = cooldownTicks;
		this.knockback = knockback;
	}

	public String id() {
		return id;
	}

	/** Damage of the fist itself, in health points. */
	public float punchDamage() {
		return punchDamage;
	}

	/** Time before this arm may punch again. Each arm keeps its own timer. */
	public int cooldownTicks() {
		return cooldownTicks;
	}

	public double knockback() {
		return knockback;
	}

	public boolean knuckleblaster() {
		return this == KNUCKLEBLASTER;
	}

	public boolean whiplash() {
		return this == WHIPLASH;
	}

	public ArmType other() {
		return this == FEEDBACKER ? KNUCKLEBLASTER : FEEDBACKER;
	}

	public String translationKey() {
		return "arm.offhandparry." + id;
	}

	public static ArmType byOrdinal(int ordinal) {
		ArmType[] values = values();

		if (ordinal < 0 || ordinal >= values.length) {
			return FEEDBACKER;
		}

		return values[ordinal];
	}
}
