package com.offhandparry.arm;

/**
 * The offhand arms. The feedbacker is the parrying fist; the knuckleblaster is the heavy one:
 * a smaller hit up front, then a shockwave once the fist has landed. The whiplash is the green one:
 * it throws a spear on a winch and pulls, and never takes the other two's place.
 */
public enum ArmType {
	// The Feedbacker has no timer of its own: the shared punch exhaustion meter limits it.
	FEEDBACKER("feedbacker", 8.0F, 0, 0.4D),
	// Eight hearts of heavy punch. No cooldown of its own: its reload animation locks the arm,
	// then the shared punch exhaustion meter decides when it can punch again.
	KNUCKLEBLASTER("knuckleblaster", 16.0F, 0, 0.25D),
	// Half a second, as in ULTRAKILL: the arm comes back almost at once.
	WHIPLASH("whiplash", 0.2F, 10, 0.0D);

	/**
	 * Shared punch exhaustion meter: maximum points, the threshold needed to throw a punch, the
	 * regeneration rate per tick (1.25 points a second) and what each arm spends.
	 */
	public static final double EXHAUSTION_MAX = 2.0D;
	public static final double EXHAUSTION_THRESHOLD = 1.0D;
	public static final double EXHAUSTION_REGEN_PER_TICK = 1.25D / 20.0D;
	public static final double EXHAUSTION_FEEDBACKER_COST = 1.0D;
	public static final double EXHAUSTION_KNUCKLE_COST = 1.5D;
	/** Standard punch animation lock, in ticks (0.87s), for the heavy arm. */
	public static final int KNUCKLE_TAP_LOCK_TICKS = 17;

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
