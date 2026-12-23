package com.nethermaysquake.config;

/**
 * The movement half of the config, as plain fields the movement code reads every tick.
 *
 * <p>The toml file is still the one source of truth: this class mirrors the {@code [movement]},
 * {@code [dash]}, {@code [slide]}, {@code [wall_jump]}, {@code [slam]}, {@code [survival]},
 * {@code [water]}, {@code [sounds]} and {@code [hud]} sections of {@link NetherMaySquakeConfig}
 * into typed fields, refreshed whenever the config loads or reloads, and written back when the
 * settings screen saves.</p>
 */
public final class MovementConfig {
	private static final MovementConfig INSTANCE = new MovementConfig();

	/** Whether the fields below still match the config file. */
	private static boolean synced;

	// Walking
	/**
	 * Multiple of vanilla walking speed (vanilla is about 4.3 blocks a second), so 2.3 walks
	 * at roughly 10 blocks a second. Walking is driven directly, so this is exact.
	 */
	public double walkSpeedMultiplier = 3.0;
	public boolean allowSprinting = false;
	/** How high a block a player can walk up; vanilla players manage 0.6. */
	public double stepHeight = 1.25;
	/** On by default: nothing outruns the cap unless you turn it off. */
	public boolean speedCapEnabled = true;
	/** Horizontal speed limit, in blocks a second, when the cap is on. */
	public double speedCap = 72.0;
	/** Roll the camera slightly when moving sideways. On by default. */
	public boolean headRolling = true;

	// Dash
	public boolean dashEnabled = true;
	public int maxDashes = 3;
	public double dashSpeed = 1.1;
	public int dashDurationTicks = 8;
	public int dashInvulnerabilityTicks = 4;
	public int dashRechargeTicks = 30;
	public double dashLongJumpBoost = 1.1;
	public int dashLongJumpWindowTicks = 12;

	// Jumping
	/** Vanilla's 0.42 jump clears 1.25 blocks; 1.4133 of this is a 2.5 block jump. */
	public double jumpBoost = 1.4133;

	// Slide
	public boolean slideEnabled = true;
	public double slideSpeed = 1.2;
	public double slideJumpBoost = 1.25;

	// Wall jumping
	public boolean wallJumpEnabled = true;
	public int maxWallJumps = 3;
	public double wallJumpPower = 0.92;
	public double wallJumpPush = 0.2;
	public boolean wallSlideEnabled = true;
	public double wallSlideFallSpeed = 0.08;

	// Slam
	public boolean slamEnabled = true;
	public double slamSpeed = 1.6;
	public int slamJumpWindowTicks = 18;
	/** Height in blocks of a slam jump before any multiplier; everything scales this. */
	public double slamJumpHeight = 2.0;
	/** Minimum slam jump multiplier, before any time spent in the slam. */
	public double slamJumpBaseMultiplier = 2.0;
	/** Extra percentage of the base multiplier for every tick in the slam state: the longer the fall, the higher. */
	public double slamJumpPerTick = 0.25;
	public double slamJumpMaxMultiplier = 8.0;
	/** Every wall jump taken while slamming multiplies the slam storage by this. */
	public double slamWallJumpMultiplier = 3.5;
	public int slamChargeMaxTicks = 200;
	public double slamImpactRadius = 2.5;
	public double slamImpactHeight = 1.5;

	// Survival
	public boolean removeHunger = true;
	public boolean disableFallDamage = true;
	public boolean disableNaturalRegen = true;
	public boolean bloodHealEnabled = true;
	public double bloodHealRadius = 2.0;
	/** Blood particle intensity: 0 off, 50 normal, 100 excessive. */
	public int bloodIntensity = 50;

	// Water
	public boolean removeWaterPhysics = true;
	public boolean removeDrowning = true;
	public double waterGravity = 0.03;
	public boolean slideBouncesOnWater = true;

	// Sounds
	public boolean soundsEnabled = true;
	public boolean robotJumpSound = false;
	public boolean jarmoJumpSound = false;

	// HUD
	public boolean hideHungerBar = true;
	public boolean ultrakillHud = true;
	/** Draw the vanilla Minecraft hotbar while the ULTRAKILL HUD is on. Off by default. */
	public boolean showVanillaHotbar = false;
	public boolean showCrosshairDashBars = true;
	/** Quake's centred viewmodel: the main hand is drawn in the middle of the screen. */
	public boolean centerMainHand = false;
	/** Draw the ULTRAKILL HUD over the first-person hands and items. Off keeps the hands in front. */
	public boolean hudAlwaysOnTop = false;
	/** Speedometer above the health HUD, in blocks per second. Off by default. */
	public boolean speedometer = false;
	/** ULTRAKILL HUD health bar color, as a #RRGGBB hex code and as parsed ARGB. */
	public String healthColorHex = "#FF1010";
	public int healthColor = 0xFFFF1010;
	/** ULTRAKILL HUD dash bar color, as a #RRGGBB hex code and as parsed ARGB. */
	public String dashColorHex = "#3C9BFF";
	public int dashColor = 0xFF3C9BFF;

	/** Default health bar fill, red. */
	public static final int DEFAULT_HEALTH_COLOR = 0xFFFF1010;
	/** Default dash bar fill, blue. */
	public static final int DEFAULT_DASH_COLOR = 0xFF3C9BFF;

	private MovementConfig() {
	}

	public static MovementConfig get() {
		// The config file is loaded a moment after the mod is built; the first read after that
		// picks the values up.
		if (!synced && NetherMaySquakeConfig.SPEC.isLoaded()) {
			syncFromSpec();
		}

		return INSTANCE;
	}

	/** Copies the config file into the fields; called when the config loads, reloads, or is saved. */
	public static void syncFromSpec() {
		if (!NetherMaySquakeConfig.SPEC.isLoaded()) {
			return;
		}

		INSTANCE.walkSpeedMultiplier = NetherMaySquakeConfig.WALK_SPEED_MULTIPLIER.get();
		INSTANCE.allowSprinting = NetherMaySquakeConfig.ALLOW_SPRINTING.get();
		INSTANCE.jumpBoost = NetherMaySquakeConfig.JUMP_BOOST.get();
		INSTANCE.stepHeight = NetherMaySquakeConfig.STEP_HEIGHT.get();
		INSTANCE.speedCapEnabled = NetherMaySquakeConfig.SPEED_CAP_ENABLED.get();
		INSTANCE.speedCap = NetherMaySquakeConfig.SPEED_CAP.get();
		INSTANCE.headRolling = NetherMaySquakeConfig.HEAD_ROLLING.get();

		INSTANCE.dashEnabled = NetherMaySquakeConfig.DASH_ENABLED.get();
		INSTANCE.maxDashes = NetherMaySquakeConfig.MAX_DASHES.get();
		INSTANCE.dashSpeed = NetherMaySquakeConfig.DASH_SPEED.get();
		INSTANCE.dashDurationTicks = NetherMaySquakeConfig.DASH_DURATION_TICKS.get();
		INSTANCE.dashInvulnerabilityTicks = NetherMaySquakeConfig.DASH_INVULNERABILITY_TICKS.get();
		INSTANCE.dashRechargeTicks = NetherMaySquakeConfig.DASH_RECHARGE_TICKS.get();
		INSTANCE.dashLongJumpBoost = NetherMaySquakeConfig.DASH_LONG_JUMP_BOOST.get();
		INSTANCE.dashLongJumpWindowTicks = NetherMaySquakeConfig.DASH_LONG_JUMP_WINDOW_TICKS.get();

		INSTANCE.slideEnabled = NetherMaySquakeConfig.SLIDE_ENABLED.get();
		INSTANCE.slideSpeed = NetherMaySquakeConfig.SLIDE_SPEED.get();
		INSTANCE.slideJumpBoost = NetherMaySquakeConfig.SLIDE_JUMP_BOOST.get();

		INSTANCE.wallJumpEnabled = NetherMaySquakeConfig.WALL_JUMP_ENABLED.get();
		INSTANCE.maxWallJumps = NetherMaySquakeConfig.MAX_WALL_JUMPS.get();
		INSTANCE.wallJumpPower = NetherMaySquakeConfig.WALL_JUMP_POWER.get();
		INSTANCE.wallJumpPush = NetherMaySquakeConfig.WALL_JUMP_PUSH.get();
		INSTANCE.wallSlideEnabled = NetherMaySquakeConfig.WALL_SLIDE_ENABLED.get();
		INSTANCE.wallSlideFallSpeed = NetherMaySquakeConfig.WALL_SLIDE_FALL_SPEED.get();

		INSTANCE.slamEnabled = NetherMaySquakeConfig.SLAM_ENABLED.get();
		INSTANCE.slamSpeed = NetherMaySquakeConfig.SLAM_SPEED.get();
		INSTANCE.slamJumpWindowTicks = NetherMaySquakeConfig.SLAM_JUMP_WINDOW_TICKS.get();
		INSTANCE.slamJumpHeight = NetherMaySquakeConfig.SLAM_JUMP_HEIGHT.get();
		INSTANCE.slamJumpBaseMultiplier = NetherMaySquakeConfig.SLAM_JUMP_BASE_MULTIPLIER.get();
		INSTANCE.slamJumpPerTick = NetherMaySquakeConfig.SLAM_JUMP_PER_TICK.get();
		INSTANCE.slamJumpMaxMultiplier = NetherMaySquakeConfig.SLAM_JUMP_MAX_MULTIPLIER.get();
		INSTANCE.slamWallJumpMultiplier = NetherMaySquakeConfig.SLAM_WALL_JUMP_MULTIPLIER.get();
		INSTANCE.slamChargeMaxTicks = NetherMaySquakeConfig.SLAM_CHARGE_MAX_TICKS.get();
		INSTANCE.slamImpactRadius = NetherMaySquakeConfig.SLAM_IMPACT_RADIUS.get();
		INSTANCE.slamImpactHeight = NetherMaySquakeConfig.SLAM_IMPACT_HEIGHT.get();

		INSTANCE.removeHunger = NetherMaySquakeConfig.REMOVE_HUNGER.get();
		INSTANCE.disableFallDamage = NetherMaySquakeConfig.DISABLE_FALL_DAMAGE.get();
		INSTANCE.disableNaturalRegen = NetherMaySquakeConfig.DISABLE_NATURAL_REGEN.get();
		INSTANCE.bloodHealEnabled = NetherMaySquakeConfig.BLOOD_HEAL_ENABLED.get();
		INSTANCE.bloodHealRadius = NetherMaySquakeConfig.BLOOD_HEAL_RADIUS.get();
		INSTANCE.bloodIntensity = NetherMaySquakeConfig.BLOOD_INTENSITY.get();

		INSTANCE.removeWaterPhysics = NetherMaySquakeConfig.REMOVE_WATER_PHYSICS.get();
		INSTANCE.removeDrowning = NetherMaySquakeConfig.REMOVE_DROWNING.get();
		INSTANCE.waterGravity = NetherMaySquakeConfig.WATER_GRAVITY.get();
		INSTANCE.slideBouncesOnWater = NetherMaySquakeConfig.SLIDE_BOUNCES_ON_WATER.get();

		INSTANCE.soundsEnabled = NetherMaySquakeConfig.SOUNDS_ENABLED.get();
		INSTANCE.robotJumpSound = NetherMaySquakeConfig.ROBOT_JUMP_SOUND.get();
		INSTANCE.jarmoJumpSound = NetherMaySquakeConfig.JARMO_JUMP_SOUND.get();

		INSTANCE.hideHungerBar = NetherMaySquakeConfig.HIDE_HUNGER_BAR.get();
		INSTANCE.ultrakillHud = NetherMaySquakeConfig.ULTRAKILL_HUD.get();
		INSTANCE.showVanillaHotbar = NetherMaySquakeConfig.SHOW_VANILLA_HOTBAR.get();
		INSTANCE.showCrosshairDashBars = NetherMaySquakeConfig.SHOW_CROSSHAIR_DASH_BARS.get();
		INSTANCE.centerMainHand = NetherMaySquakeConfig.CENTER_MAIN_HAND.get();
		INSTANCE.hudAlwaysOnTop = NetherMaySquakeConfig.HUD_ALWAYS_ON_TOP.get();
		INSTANCE.speedometer = NetherMaySquakeConfig.SPEEDOMETER.get();
		INSTANCE.healthColorHex = NetherMaySquakeConfig.HEALTH_COLOR.get();
		INSTANCE.dashColorHex = NetherMaySquakeConfig.DASH_COLOR.get();

		INSTANCE.sanitize();
		synced = true;
	}

	/** Writes the fields back into the config file, clamped to their allowed ranges. */
	public static void save() {
		if (!NetherMaySquakeConfig.SPEC.isLoaded()) {
			return;
		}

		INSTANCE.sanitize();

		NetherMaySquakeConfig.WALK_SPEED_MULTIPLIER.set(INSTANCE.walkSpeedMultiplier);
		NetherMaySquakeConfig.ALLOW_SPRINTING.set(INSTANCE.allowSprinting);
		NetherMaySquakeConfig.JUMP_BOOST.set(INSTANCE.jumpBoost);
		NetherMaySquakeConfig.STEP_HEIGHT.set(INSTANCE.stepHeight);
		NetherMaySquakeConfig.SPEED_CAP_ENABLED.set(INSTANCE.speedCapEnabled);
		NetherMaySquakeConfig.SPEED_CAP.set(INSTANCE.speedCap);
		NetherMaySquakeConfig.HEAD_ROLLING.set(INSTANCE.headRolling);

		NetherMaySquakeConfig.DASH_ENABLED.set(INSTANCE.dashEnabled);
		NetherMaySquakeConfig.MAX_DASHES.set(INSTANCE.maxDashes);
		NetherMaySquakeConfig.DASH_SPEED.set(INSTANCE.dashSpeed);
		NetherMaySquakeConfig.DASH_DURATION_TICKS.set(INSTANCE.dashDurationTicks);
		NetherMaySquakeConfig.DASH_INVULNERABILITY_TICKS.set(INSTANCE.dashInvulnerabilityTicks);
		NetherMaySquakeConfig.DASH_RECHARGE_TICKS.set(INSTANCE.dashRechargeTicks);
		NetherMaySquakeConfig.DASH_LONG_JUMP_BOOST.set(INSTANCE.dashLongJumpBoost);
		NetherMaySquakeConfig.DASH_LONG_JUMP_WINDOW_TICKS.set(INSTANCE.dashLongJumpWindowTicks);

		NetherMaySquakeConfig.SLIDE_ENABLED.set(INSTANCE.slideEnabled);
		NetherMaySquakeConfig.SLIDE_SPEED.set(INSTANCE.slideSpeed);
		NetherMaySquakeConfig.SLIDE_JUMP_BOOST.set(INSTANCE.slideJumpBoost);

		NetherMaySquakeConfig.WALL_JUMP_ENABLED.set(INSTANCE.wallJumpEnabled);
		NetherMaySquakeConfig.MAX_WALL_JUMPS.set(INSTANCE.maxWallJumps);
		NetherMaySquakeConfig.WALL_JUMP_POWER.set(INSTANCE.wallJumpPower);
		NetherMaySquakeConfig.WALL_JUMP_PUSH.set(INSTANCE.wallJumpPush);
		NetherMaySquakeConfig.WALL_SLIDE_ENABLED.set(INSTANCE.wallSlideEnabled);
		NetherMaySquakeConfig.WALL_SLIDE_FALL_SPEED.set(INSTANCE.wallSlideFallSpeed);

		NetherMaySquakeConfig.SLAM_ENABLED.set(INSTANCE.slamEnabled);
		NetherMaySquakeConfig.SLAM_SPEED.set(INSTANCE.slamSpeed);
		NetherMaySquakeConfig.SLAM_JUMP_WINDOW_TICKS.set(INSTANCE.slamJumpWindowTicks);
		NetherMaySquakeConfig.SLAM_JUMP_HEIGHT.set(INSTANCE.slamJumpHeight);
		NetherMaySquakeConfig.SLAM_JUMP_BASE_MULTIPLIER.set(INSTANCE.slamJumpBaseMultiplier);
		NetherMaySquakeConfig.SLAM_JUMP_PER_TICK.set(INSTANCE.slamJumpPerTick);
		NetherMaySquakeConfig.SLAM_JUMP_MAX_MULTIPLIER.set(INSTANCE.slamJumpMaxMultiplier);
		NetherMaySquakeConfig.SLAM_WALL_JUMP_MULTIPLIER.set(INSTANCE.slamWallJumpMultiplier);
		NetherMaySquakeConfig.SLAM_CHARGE_MAX_TICKS.set(INSTANCE.slamChargeMaxTicks);
		NetherMaySquakeConfig.SLAM_IMPACT_RADIUS.set(INSTANCE.slamImpactRadius);
		NetherMaySquakeConfig.SLAM_IMPACT_HEIGHT.set(INSTANCE.slamImpactHeight);

		NetherMaySquakeConfig.REMOVE_HUNGER.set(INSTANCE.removeHunger);
		NetherMaySquakeConfig.DISABLE_FALL_DAMAGE.set(INSTANCE.disableFallDamage);
		NetherMaySquakeConfig.DISABLE_NATURAL_REGEN.set(INSTANCE.disableNaturalRegen);
		NetherMaySquakeConfig.BLOOD_HEAL_ENABLED.set(INSTANCE.bloodHealEnabled);
		NetherMaySquakeConfig.BLOOD_HEAL_RADIUS.set(INSTANCE.bloodHealRadius);
		NetherMaySquakeConfig.BLOOD_INTENSITY.set(INSTANCE.bloodIntensity);

		NetherMaySquakeConfig.REMOVE_WATER_PHYSICS.set(INSTANCE.removeWaterPhysics);
		NetherMaySquakeConfig.REMOVE_DROWNING.set(INSTANCE.removeDrowning);
		NetherMaySquakeConfig.WATER_GRAVITY.set(INSTANCE.waterGravity);
		NetherMaySquakeConfig.SLIDE_BOUNCES_ON_WATER.set(INSTANCE.slideBouncesOnWater);

		NetherMaySquakeConfig.SOUNDS_ENABLED.set(INSTANCE.soundsEnabled);
		NetherMaySquakeConfig.ROBOT_JUMP_SOUND.set(INSTANCE.robotJumpSound);
		NetherMaySquakeConfig.JARMO_JUMP_SOUND.set(INSTANCE.jarmoJumpSound);

		NetherMaySquakeConfig.HIDE_HUNGER_BAR.set(INSTANCE.hideHungerBar);
		NetherMaySquakeConfig.ULTRAKILL_HUD.set(INSTANCE.ultrakillHud);
		NetherMaySquakeConfig.SHOW_VANILLA_HOTBAR.set(INSTANCE.showVanillaHotbar);
		NetherMaySquakeConfig.SHOW_CROSSHAIR_DASH_BARS.set(INSTANCE.showCrosshairDashBars);
		NetherMaySquakeConfig.CENTER_MAIN_HAND.set(INSTANCE.centerMainHand);
		NetherMaySquakeConfig.HUD_ALWAYS_ON_TOP.set(INSTANCE.hudAlwaysOnTop);
		NetherMaySquakeConfig.SPEEDOMETER.set(INSTANCE.speedometer);
		NetherMaySquakeConfig.HEALTH_COLOR.set(INSTANCE.healthColorHex);
		NetherMaySquakeConfig.DASH_COLOR.set(INSTANCE.dashColorHex);

		NetherMaySquakeConfig.save();

		// Re-read, so the fields hold exactly what the file now says.
		synced = false;
	}

	public void sanitize() {
		walkSpeedMultiplier = clamp(walkSpeedMultiplier, 0.5, 6.0);
		slamJumpHeight = clamp(slamJumpHeight, 0.5, 30.0);
		slamJumpBaseMultiplier = clamp(slamJumpBaseMultiplier, 1.0, 20.0);
		slamJumpMaxMultiplier = clamp(slamJumpMaxMultiplier, 1.0, 40.0);
		slamWallJumpMultiplier = clamp(slamWallJumpMultiplier, 1.0, 10.0);
		maxDashes = clampInt(maxDashes, 0, 10);
		dashSpeed = clamp(dashSpeed, 0.1, 5.0);
		dashDurationTicks = clampInt(dashDurationTicks, 1, 60);
		dashInvulnerabilityTicks = clampInt(dashInvulnerabilityTicks, 0, 40);
		dashRechargeTicks = clampInt(dashRechargeTicks, 1, 200);
		dashLongJumpBoost = clamp(dashLongJumpBoost, 1.0, 4.0);
		dashLongJumpWindowTicks = clampInt(dashLongJumpWindowTicks, 0, 100);
		jumpBoost = clamp(jumpBoost, 1.0, 3.0);
		stepHeight = clamp(stepHeight, 0.0, 2.0);
		speedCap = clamp(speedCap, 1.0, 200.0);
		slideSpeed = clamp(slideSpeed, 0.05, 3.0);
		slideJumpBoost = clamp(slideJumpBoost, 1.0, 4.0);
		maxWallJumps = clampInt(maxWallJumps, 0, 20);
		wallJumpPower = clamp(wallJumpPower, 0.1, 3.0);
		wallJumpPush = clamp(wallJumpPush, 0.0, 3.0);
		wallSlideFallSpeed = clamp(wallSlideFallSpeed, 0.01, 1.0);
		slamSpeed = clamp(slamSpeed, 0.1, 6.0);
		slamJumpWindowTicks = clampInt(slamJumpWindowTicks, 0, 40);
		slamJumpPerTick = clamp(slamJumpPerTick, 0.0, 0.5);
		slamChargeMaxTicks = clampInt(slamChargeMaxTicks, 0, 1000);
		slamImpactRadius = clamp(slamImpactRadius, 0.0, 10.0);
		slamImpactHeight = clamp(slamImpactHeight, 0.0, 10.0);
		bloodHealRadius = clamp(bloodHealRadius, 0.0, 16.0);
		bloodIntensity = clampInt(bloodIntensity, 0, 100);
		waterGravity = clamp(waterGravity, 0.0, 0.08);
		healthColorHex = normalizeHex(healthColorHex, "#FF1010");
		healthColor = parseHexColor(healthColorHex, DEFAULT_HEALTH_COLOR);
		dashColorHex = normalizeHex(dashColorHex, "#3C9BFF");
		dashColor = parseHexColor(dashColorHex, DEFAULT_DASH_COLOR);
	}

	/** Turns a user-written hex code into #RRGGBB, or gives back the fallback when it is not one. */
	public static String normalizeHex(String value, String fallback) {
		if (value == null) {
			return fallback;
		}
		String hex = value.trim();
		if (hex.startsWith("#")) {
			hex = hex.substring(1);
		}
		if (hex.length() == 8) {
			// Accept an ARGB code by dropping its alpha.
			hex = hex.substring(2);
		}
		if (hex.length() != 6) {
			return fallback;
		}
		for (int i = 0; i < hex.length(); i++) {
			if (Character.digit(hex.charAt(i), 16) < 0) {
				return fallback;
			}
		}
		return "#" + hex.toUpperCase(java.util.Locale.ROOT);
	}

	/** Parses a #RRGGBB hex code into an opaque ARGB color. */
	public static int parseHexColor(String value, int fallback) {
		String hex = normalizeHex(value, "");
		if (hex.isEmpty()) {
			return fallback;
		}
		try {
			return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
		} catch (NumberFormatException ignored) {
			return fallback;
		}
	}

	private static int clampInt(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
