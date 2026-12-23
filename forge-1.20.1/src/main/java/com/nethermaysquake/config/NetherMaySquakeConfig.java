package com.nethermaysquake.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The mod's one config file: {@code config/nethermaysquake-common.toml}.
 *
 * <p>Both halves of the mod keep their settings here, in their own section: {@code [arms]} and
 * {@code [whiplash]} came from ULTRA Arms, everything from {@code [movement]} down came from
 * UltraMovement. The arms and whiplash values are read straight out of the spec with the getters
 * below; the movement values are mirrored into {@link MovementConfig}, which the movement code reads
 * every tick.</p>
 *
 * <p>Everything that changes how the mod plays is opt-in, so installing it never changes vanilla
 * behaviour on its own.</p>
 */
public final class NetherMaySquakeConfig {
	public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

	// ------------------------------------------------------------------ arms
	/** Off by default: an explosion caught by the parry window does nothing at all. */
	public static final ForgeConfigSpec.BooleanValue PARRY_EXPLOSIONS;
	/** Off by default: the knuckleblaster is a punch and a blast, not a parry. */
	public static final ForgeConfigSpec.BooleanValue KNUCKLEBLASTER_PARRY;
	/** How hard every parry hits back, as a multiple of the hit it turned aside. */
	public static final ForgeConfigSpec.DoubleValue PARRY_DAMAGE_MULTIPLIER;
	/** How many times a parried anvil can hit mobs before it breaks on the last hit. */
	public static final ForgeConfigSpec.IntValue MAX_ANVIL_PARRIES;
	/** The arm skins: the offhand arm alone is drawn with them, the rest of the player is untouched. */
	public static final ForgeConfigSpec.BooleanValue ARM_SKINS;

	// -------------------------------------------------------------- whiplash
	/** Off by default: a whiplash that quietly builds is a surprise. */
	public static final ForgeConfigSpec.BooleanValue WHIPLASH_PLACE_BLOCKS;
	/** On by default: lighting the wall the hook bites into is the point of carrying a lantern. */
	public static final ForgeConfigSpec.BooleanValue WHIPLASH_PLACE_LIGHTS;

	// -------------------------------------------------------------- belowland
	/** On by default: Belowland's Ethan and Pheely fights become the Prime bosses. */
	public static final ForgeConfigSpec.BooleanValue BELOWLAND_PRIME_BOSSES;

	// -------------------------------------------------------------- movement
	public static final ForgeConfigSpec.DoubleValue WALK_SPEED_MULTIPLIER;
	public static final ForgeConfigSpec.BooleanValue ALLOW_SPRINTING;
	public static final ForgeConfigSpec.DoubleValue JUMP_BOOST;
	public static final ForgeConfigSpec.DoubleValue STEP_HEIGHT;
	public static final ForgeConfigSpec.BooleanValue SPEED_CAP_ENABLED;
	public static final ForgeConfigSpec.DoubleValue SPEED_CAP;
	/** On by default: the camera rolls slightly when the player moves sideways. */
	public static final ForgeConfigSpec.BooleanValue HEAD_ROLLING;

	// ------------------------------------------------------------------ dash
	public static final ForgeConfigSpec.BooleanValue DASH_ENABLED;
	public static final ForgeConfigSpec.IntValue MAX_DASHES;
	public static final ForgeConfigSpec.DoubleValue DASH_SPEED;
	public static final ForgeConfigSpec.IntValue DASH_DURATION_TICKS;
	public static final ForgeConfigSpec.IntValue DASH_INVULNERABILITY_TICKS;
	public static final ForgeConfigSpec.IntValue DASH_RECHARGE_TICKS;
	public static final ForgeConfigSpec.DoubleValue DASH_LONG_JUMP_BOOST;
	public static final ForgeConfigSpec.IntValue DASH_LONG_JUMP_WINDOW_TICKS;

	// ----------------------------------------------------------------- slide
	public static final ForgeConfigSpec.BooleanValue SLIDE_ENABLED;
	public static final ForgeConfigSpec.DoubleValue SLIDE_SPEED;
	public static final ForgeConfigSpec.DoubleValue SLIDE_JUMP_BOOST;

	// ------------------------------------------------------------- wall jump
	public static final ForgeConfigSpec.BooleanValue WALL_JUMP_ENABLED;
	public static final ForgeConfigSpec.IntValue MAX_WALL_JUMPS;
	public static final ForgeConfigSpec.DoubleValue WALL_JUMP_POWER;
	public static final ForgeConfigSpec.DoubleValue WALL_JUMP_PUSH;
	public static final ForgeConfigSpec.BooleanValue WALL_SLIDE_ENABLED;
	public static final ForgeConfigSpec.DoubleValue WALL_SLIDE_FALL_SPEED;

	// ----------------------------------------------------------------- slam
	public static final ForgeConfigSpec.BooleanValue SLAM_ENABLED;
	public static final ForgeConfigSpec.DoubleValue SLAM_SPEED;
	public static final ForgeConfigSpec.IntValue SLAM_JUMP_WINDOW_TICKS;
	public static final ForgeConfigSpec.DoubleValue SLAM_JUMP_HEIGHT;
	public static final ForgeConfigSpec.DoubleValue SLAM_JUMP_BASE_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue SLAM_JUMP_PER_TICK;
	public static final ForgeConfigSpec.DoubleValue SLAM_JUMP_MAX_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue SLAM_WALL_JUMP_MULTIPLIER;
	public static final ForgeConfigSpec.IntValue SLAM_CHARGE_MAX_TICKS;
	public static final ForgeConfigSpec.DoubleValue SLAM_IMPACT_RADIUS;
	public static final ForgeConfigSpec.DoubleValue SLAM_IMPACT_HEIGHT;

	// ------------------------------------------------------------- survival
	public static final ForgeConfigSpec.BooleanValue REMOVE_HUNGER;
	public static final ForgeConfigSpec.BooleanValue DISABLE_FALL_DAMAGE;
	public static final ForgeConfigSpec.BooleanValue DISABLE_NATURAL_REGEN;
	public static final ForgeConfigSpec.BooleanValue BLOOD_HEAL_ENABLED;
	public static final ForgeConfigSpec.DoubleValue BLOOD_HEAL_RADIUS;
	/** Blood particle intensity, 0 (off) to 100 (excessive), with 50 as normal. */
	public static final ForgeConfigSpec.IntValue BLOOD_INTENSITY;

	// ---------------------------------------------------------------- water
	public static final ForgeConfigSpec.BooleanValue REMOVE_WATER_PHYSICS;
	public static final ForgeConfigSpec.BooleanValue REMOVE_DROWNING;
	public static final ForgeConfigSpec.DoubleValue WATER_GRAVITY;
	public static final ForgeConfigSpec.BooleanValue SLIDE_BOUNCES_ON_WATER;

	// --------------------------------------------------------------- sounds
	public static final ForgeConfigSpec.BooleanValue SOUNDS_ENABLED;
	public static final ForgeConfigSpec.BooleanValue ROBOT_JUMP_SOUND;
	public static final ForgeConfigSpec.BooleanValue JARMO_JUMP_SOUND;

	// ------------------------------------------------------------------- hud
	public static final ForgeConfigSpec.BooleanValue HIDE_HUNGER_BAR;
	public static final ForgeConfigSpec.BooleanValue ULTRAKILL_HUD;
	public static final ForgeConfigSpec.BooleanValue SHOW_VANILLA_HOTBAR;
	public static final ForgeConfigSpec.BooleanValue SHOW_CROSSHAIR_DASH_BARS;
	public static final ForgeConfigSpec.BooleanValue CENTER_MAIN_HAND;
	/** On draws the ULTRAKILL HUD in front of the first-person hands and items. Off keeps the hands in front. */
	public static final ForgeConfigSpec.BooleanValue HUD_ALWAYS_ON_TOP;
	public static final ForgeConfigSpec.BooleanValue SPEEDOMETER;
	/** Hex code of the ULTRAKILL HUD health bar fill. */
	public static final ForgeConfigSpec.ConfigValue<String> HEALTH_COLOR;
	/** Hex code of the ULTRAKILL HUD dash bar fill. */
	public static final ForgeConfigSpec.ConfigValue<String> DASH_COLOR;

	public static final ForgeConfigSpec SPEC;

	static {
		// -------------------------------------------------------------- arms
		BUILDER.push("arms");

		PARRY_EXPLOSIONS = BUILDER
				.comment("A parry also catches explosions: no damage and no knockback while the parry window is open.")
				.define("parryExplosions", false);

		KNUCKLEBLASTER_PARRY = BUILDER
				.comment("The Knuckleblaster parries too: its punch opens the same parry window as the Feedbacker.",
						"Off by default, so the heavy arm is purely a punch and a shockwave.")
				.define("knuckleblasterParry", false);

		PARRY_DAMAGE_MULTIPLIER = BUILDER
				.comment("How hard a parry hits back, as a multiple of the hit it turned aside.",
						"2.0 doubles every parry type: the riposte, a reflected projectile, a parried TNT",
						"blast and a boosted shot. 1.0 sends it back exactly as it came in.")
				.defineInRange("parryDamageMultiplier", 2.0D, 1.0D, 20.0D);

		MAX_ANVIL_PARRIES = BUILDER
				.comment("How many times an anvil can hit a mob before it breaks on the last hit.",
						"2 by default: it bounces up off the mob, comes back down for a second hit,",
						"and breaks on that second hit. Every parry also raises its damage.")
				.defineInRange("maxAnvilParries", 2, 1, 20);

		ARM_SKINS = BUILDER
				.comment("Draw the Feedbacker / Knuckleblaster arm skin on the offhand arm, in the world and in first person.")
				.define("armSkins", true);

		BUILDER.pop();

		// ---------------------------------------------------------- whiplash
		BUILDER.push("whiplash");

		WHIPLASH_PLACE_BLOCKS = BUILDER
				.comment("The whiplash puts the block held in the offhand onto the face its spear strikes.",
						"Off by default. Torches and lanterns are separate, and on.")
				.define("whiplashPlaceBlocks", false);

		WHIPLASH_PLACE_LIGHTS = BUILDER
				.comment("The whiplash still places torches and lanterns from the offhand with block placement off,",
						"so a hooked wall comes back lit. On by default.")
				.define("whiplashPlaceLights", true);

		BUILDER.pop();

		// ---------------------------------------------------------- belowland
		BUILDER.push("belowland");

		BELOWLAND_PRIME_BOSSES = BUILDER
				.comment("Turn Belowland's Ethan and Pheely fights into the ULTRAKILL Prime boss fights.",
						"On: phase 2 Ethan becomes Ethan Prime, Pheely is summoned as Pheely Prime through",
						"the iron-bar prison, the /BelowPrimes reset command works, and Tomas keeps his",
						"one-hit kill.",
						"Off: Belowland fights run as normal, with Ethan and Pheely both at 550 HP",
						"and 1.5x damage, and Tomas keeps his normal stats. On by default.",
						"Only shown when Belowland is installed.")
				.define("primeBosses", true);

		BUILDER.pop();

		// ---------------------------------------------------------- movement
		BUILDER.push("movement");

		WALK_SPEED_MULTIPLIER = BUILDER
				.comment("Multiple of vanilla walking speed, which is about 4.3 blocks a second:",
						"3 walks at roughly 13 blocks a second. 0.7 is 3 blocks a second.")
				.defineInRange("walkSpeedMultiplier", 3.0D, 0.5D, 6.0D);

		ALLOW_SPRINTING = BUILDER
				.comment("Off removes running entirely, including the sprint speed boost and sprint jump.")
				.define("allowSprinting", false);

		JUMP_BOOST = BUILDER
				.comment("Multiplies the vanilla jump, which clears 1.25 blocks:",
						"1.4133 is a 2.5 block jump, 2.0 is about 5 blocks.")
				.defineInRange("jumpBoost", 1.4133D, 1.0D, 3.0D);

		STEP_HEIGHT = BUILDER
				.comment("How high a block a player walks straight up, in blocks. 1.25 climbs a full",
						"block like a slope; vanilla players stop dead at anything over 0.6.")
				.defineInRange("stepHeight", 1.25D, 0.0D, 2.0D);

		SPEED_CAP_ENABLED = BUILDER
				.comment("Hold your horizontal speed to the speed cap below, whatever caused it:",
						"walking, a dash, a slide, a slam-fed slide or a launched jump.",
						"On by default, so nothing you do outruns the cap below unless you turn it off.")
				.define("speedCapEnabled", true);

		SPEED_CAP = BUILDER
				.comment("The speed cap in blocks a second, used only while the cap is on:",
						"72 is the slide speed limit.")
				.defineInRange("speedCap", 72.0D, 1.0D, 200.0D);

		HEAD_ROLLING = BUILDER
				.comment("Roll the camera slightly when you move sideways. On by default.")
				.define("headRolling", true);

		BUILDER.pop();

		// -------------------------------------------------------------- dash
		BUILDER.push("dash");

		DASH_ENABLED = BUILDER
				.comment("Dash in the direction you are moving, or the way you are facing.")
				.define("enabled", true);

		MAX_DASHES = BUILDER
				.comment("How many dashes you can store at once.")
				.defineInRange("maxDashes", 3, 0, 10);

		DASH_SPEED = BUILDER
				.comment("Blocks per tick while dashing.")
				.defineInRange("speed", 1.1D, 0.1D, 5.0D);

		DASH_DURATION_TICKS = BUILDER
				.comment("20 ticks = 1 second. A dash is purely horizontal and never changes your height.")
				.defineInRange("durationTicks", 8, 1, 60);

		DASH_INVULNERABILITY_TICKS = BUILDER
				.comment("Damage is ignored for this long after dashing. 4 ticks = 0.2 seconds.")
				.defineInRange("invulnerabilityTicks", 4, 0, 40);

		DASH_RECHARGE_TICKS = BUILDER
				.comment("Time to recover one dash charge.")
				.defineInRange("rechargeTicks", 30, 1, 200);

		DASH_LONG_JUMP_BOOST = BUILDER
				.comment("Jumping out of a ground dash keeps the dash speed and multiplies it by this.")
				.defineInRange("longJumpBoost", 1.1D, 1.0D, 4.0D);

		DASH_LONG_JUMP_WINDOW_TICKS = BUILDER
				.comment("How long after a ground dash a jump still counts as a long jump.")
				.defineInRange("longJumpWindowTicks", 12, 0, 100);

		BUILDER.pop();

		// ------------------------------------------------------------- slide
		BUILDER.push("slide");

		SLIDE_ENABLED = BUILDER
				.comment("Hold crouch on the ground, standing still or moving.",
						"The slide keeps going until you let go or hit a wall.")
				.define("enabled", true);

		SLIDE_SPEED = BUILDER
				.comment("Instant blocks per tick when a slide starts. 1.2 is 24 blocks a second.")
				.defineInRange("speed", 1.2D, 0.05D, 3.0D);

		SLIDE_JUMP_BOOST = BUILDER
				.comment("Multiplies slide speed when you jump out of a slide.")
				.defineInRange("jumpBoost", 1.25D, 1.0D, 4.0D);

		BUILDER.pop();

		// --------------------------------------------------------- wall jump
		BUILDER.push("wall_jump");

		WALL_JUMP_ENABLED = BUILDER
				.comment("Jump while touching a wall in the air.")
				.define("enabled", true);

		MAX_WALL_JUMPS = BUILDER
				.comment("Wall jumps allowed before touching the ground again.")
				.defineInRange("maxJumps", 3, 0, 20);

		WALL_JUMP_POWER = BUILDER
				.comment("Upward power of a wall jump.")
				.defineInRange("power", 0.92D, 0.1D, 3.0D);

		WALL_JUMP_PUSH = BUILDER
				.comment("How hard you are pushed away from the wall.")
				.defineInRange("push", 0.2D, 0.0D, 3.0D);

		WALL_SLIDE_ENABLED = BUILDER
				.comment("Slows your fall while you hold into a wall in the air.")
				.define("slideEnabled", true);

		WALL_SLIDE_FALL_SPEED = BUILDER
				.comment("Downward speed while wall sliding.")
				.defineInRange("slideFallSpeed", 0.08D, 0.01D, 1.0D);

		BUILDER.pop();

		// -------------------------------------------------------------- slam
		BUILDER.push("slam");

		SLAM_ENABLED = BUILDER
				.comment("Hold crouch in the air to slam down.")
				.define("enabled", true);

		SLAM_SPEED = BUILDER
				.comment("Downward blocks per tick while slamming.")
				.defineInRange("speed", 1.6D, 0.1D, 6.0D);

		SLAM_JUMP_WINDOW_TICKS = BUILDER
				.comment("How long after landing you can still use the stored slam height.")
				.defineInRange("jumpWindowTicks", 18, 0, 40);

		SLAM_JUMP_HEIGHT = BUILDER
				.comment("How high a slam jump goes before any bonus. Everything else multiplies this height.")
				.defineInRange("jumpHeight", 2.0D, 0.5D, 30.0D);

		SLAM_JUMP_BASE_MULTIPLIER = BUILDER
				.comment("The slam jump's starting multiplier, 2 by default, so the shortest slam",
						"jumps twice the base height. Every wall jump taken during the slam",
						"multiplies it again.")
				.defineInRange("jumpBaseMultiplier", 2.0D, 1.0D, 20.0D);

		SLAM_JUMP_PER_TICK = BUILDER
				.comment("Percentage of the base multiplier added for every tick spent in the slam state,",
						"including wall-jump slam storage, so the longer the fall the higher the jump.")
				.defineInRange("jumpPerTick", 0.25D, 0.0D, 0.5D);

		SLAM_JUMP_MAX_MULTIPLIER = BUILDER
				.comment("Upper limit for the time-spent-slamming multiplier, before wall jump storage stacks on top.")
				.defineInRange("jumpMaxMultiplier", 8.0D, 1.0D, 40.0D);

		SLAM_WALL_JUMP_MULTIPLIER = BUILDER
				.comment("Every wall jump taken while slamming stacks another multiplier on the slam storage",
						"(2 by default). The slam keeps going.")
				.defineInRange("wallJumpMultiplier", 3.5D, 1.0D, 10.0D);

		SLAM_CHARGE_MAX_TICKS = BUILDER
				.comment("The slam stops charging after this many ticks (200 = 10 seconds).")
				.defineInRange("chargeMaxTicks", 200, 0, 1000);

		SLAM_IMPACT_RADIUS = BUILDER
				.comment("How far from the impact the harmless Power Slam shockwave launches enemies.")
				.defineInRange("impactRadius", 2.5D, 0.0D, 10.0D);

		SLAM_IMPACT_HEIGHT = BUILDER
				.comment("How tall the shockwave box is, above the landing block.")
				.defineInRange("impactHeight", 1.5D, 0.0D, 10.0D);

		BUILDER.pop();

		// ---------------------------------------------------------- survival
		BUILDER.push("survival");

		REMOVE_HUNGER = BUILDER
				.comment("Keeps your hunger bar full and clears exhaustion.")
				.define("removeHunger", true);

		DISABLE_FALL_DAMAGE = BUILDER
				.comment("Fall damage is disabled.")
				.define("disableFallDamage", true);

		DISABLE_NATURAL_REGEN = BUILDER
				.comment("You no longer heal from a full hunger bar.")
				.define("disableNaturalRegen", true);

		BLOOD_HEAL_ENABLED = BUILDER
				.comment("Damaging a mob at close range heals you.")
				.define("bloodHealEnabled", true);

		BLOOD_HEAL_RADIUS = BUILDER
				.comment("How close a mob has to be for the hit to heal you, measured between hitboxes.",
						"Hits within your normal melee reach always count, whatever this is set to.")
				.defineInRange("bloodHealRadius", 2.0D, 0.0D, 16.0D);

		BLOOD_INTENSITY = BUILDER
				.comment("How much blood splatter is drawn. 0 turns blood off, 50 is normal, and 100 is",
						"excessive. High values spawn many particles and can cause lag.")
				.defineInRange("bloodIntensity", 50, 0, 100);

		BUILDER.pop();

		// --------------------------------------------------------------- water
		BUILDER.push("water");

		REMOVE_WATER_PHYSICS = BUILDER
				.comment("Players are not affected by water at all: no swimming, no buoyancy, no slow-down.",
						"Water becomes ordinary air with its own, lighter gravity. Currents and the splash are",
						"untouched. Off restores vanilla water movement.")
				.define("removeWaterPhysics", true);

		REMOVE_DROWNING = BUILDER
				.comment("Players never drown: the air bar is kept full, so there is no damage and no",
						"bubble warning. The underwater HUD and the bubbles are untouched.")
				.define("removeDrowning", true);

		WATER_GRAVITY = BUILDER
				.comment("Gravity for players in water, in blocks per tick squared. Vanilla air is 0.08.")
				.defineInRange("waterGravity", 0.03D, 0.0D, 0.08D);

		SLIDE_BOUNCES_ON_WATER = BUILDER
				.comment("A slide skips off the water surface instead of sinking into it.")
				.define("slideBouncesOnWater", true);

		BUILDER.pop();

		// ------------------------------------------------------------ sounds
		BUILDER.push("sounds");

		SOUNDS_ENABLED = BUILDER
				.comment("Play the mod's dash, jump, slide and slam sounds.")
				.define("soundsEnabled", true);

		ROBOT_JUMP_SOUND = BUILDER
				.comment("Play the robotic HUT sound instead of the normal jump sound.")
				.define("robotJumpSound", false);

		JARMO_JUMP_SOUND = BUILDER
				.comment("Play the Jarmo jump sound instead. Requires the robot jump sound to be enabled.")
				.define("jarmoJumpSound", false);

		BUILDER.pop();

		// ----------------------------------------------------------------- hud
		BUILDER.push("hud");

		HIDE_HUNGER_BAR = BUILDER
				.comment("The hunger bar is not drawn. Air bubbles move up into the space it leaves.")
				.define("hideHungerBar", true);

		ULTRAKILL_HUD = BUILDER
				.comment("Draw the ULTRAKILL-style red health bar and blue dash bars at the bottom left,",
						"and hide the vanilla hearts. On by default.")
				.define("ultrakillHud", true);

		SHOW_VANILLA_HOTBAR = BUILDER
				.comment("Draw the default Minecraft hotbar at the bottom of the screen while the ULTRAKILL HUD",
						"is on. Off by default: the ULTRAKILL HUD shows the hotbar items in its own item section.")
				.define("showVanillaHotbar", false);

		SHOW_CROSSHAIR_DASH_BARS = BUILDER
				.comment("Show the small dash charge bars above the crosshair. They fade away one second",
						"after they fully refill. On by default.")
				.define("showCrosshairDashBars", true);

		CENTER_MAIN_HAND = BUILDER
				.comment("Draw the first-person main hand in the middle of the screen, Quake style.",
						"Off by default.")
				.define("centerMainHand", false);

		HUD_ALWAYS_ON_TOP = BUILDER
				.comment("Draw the ULTRAKILL HUD always on top of the first-person hands and items.",
						"Off by default: the hands stay in front of it, like in ULTRAKILL.")
				.define("hudAlwaysOnTop", false);

		SPEEDOMETER = BUILDER
				.comment("Show a speedometer above the health HUD, in blocks per second.",
						"Off by default.")
				.define("speedometer", false);

		HEALTH_COLOR = BUILDER
				.comment("Hex color of the ULTRAKILL HUD health bar fill, such as #FF1010 for red.")
				.define("healthColor", "#FF1010");

		DASH_COLOR = BUILDER
				.comment("Hex color of the ULTRAKILL HUD dash bars, such as #3C9BFF for blue.")
				.define("dashColor", "#3C9BFF");

		BUILDER.pop();

		SPEC = BUILDER.build();
	}

	private NetherMaySquakeConfig() {
	}

	public static boolean parryExplosions() {
		return PARRY_EXPLOSIONS.get();
	}

	public static boolean knuckleblasterParry() {
		return KNUCKLEBLASTER_PARRY.get();
	}

	public static double parryDamageMultiplier() {
		return PARRY_DAMAGE_MULTIPLIER.get();
	}

	public static int maxAnvilParries() {
		return MAX_ANVIL_PARRIES.get();
	}

	public static boolean armSkins() {
		return ARM_SKINS.get();
	}

	public static boolean whiplashPlaceBlocks() {
		return WHIPLASH_PLACE_BLOCKS.get();
	}

	public static boolean whiplashPlaceLights() {
		return WHIPLASH_PLACE_LIGHTS.get();
	}

	public static boolean primeBosses() {
		return BELOWLAND_PRIME_BOSSES.get();
	}

	/** Set from the settings screen, which writes every value before asking to save. */
	public static void setParryExplosions(boolean value) {
		set(PARRY_EXPLOSIONS, value);
	}

	public static void setKnuckleblasterParry(boolean value) {
		set(KNUCKLEBLASTER_PARRY, value);
	}

	public static void setArmSkins(boolean value) {
		set(ARM_SKINS, value);
	}

	public static void setParryDamageMultiplier(double value) {
		if (SPEC.isLoaded()) {
			PARRY_DAMAGE_MULTIPLIER.set(value);
		}
	}

	public static void setMaxAnvilParries(int value) {
		if (SPEC.isLoaded()) {
			MAX_ANVIL_PARRIES.set(value);
		}
	}

	public static void setWhiplashPlaceBlocks(boolean value) {
		set(WHIPLASH_PLACE_BLOCKS, value);
	}

	public static void setWhiplashPlaceLights(boolean value) {
		set(WHIPLASH_PLACE_LIGHTS, value);
	}

	public static void setPrimeBosses(boolean value) {
		set(BELOWLAND_PRIME_BOSSES, value);
	}

	private static void set(ForgeConfigSpec.BooleanValue entry, boolean value) {
		// Outside a game the spec has no file behind it yet, and setting a value would throw.
		if (SPEC.isLoaded()) {
			entry.set(value);
		}
	}

	/** Writes the screen's values out to the common config file. */
	public static void save() {
		if (SPEC.isLoaded()) {
			SPEC.save();
		}
	}
}
