package com.nethermaysquake.client;

import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.config.MovementConfig;
import com.nethermaysquake.config.NetherMaySquakeConfig;

import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The mod's one settings screen: the arms and whiplash settings from ULTRA Arms, then the movement,
 * dash, slide, wall jump, slam, survival, water, sound and HUD settings.
 *
 * <p>Only ever touched when Cloth Config is installed: nothing else in the mod refers to it, so the
 * mod runs exactly the same without it. Every category writes into
 * {@code config/nethermaysquake-common.toml}.</p>
 */
public final class NetherMaySquakeConfigScreen {
	private NetherMaySquakeConfigScreen() {
	}

	public static Screen create(Screen parent) {
		MovementConfig cfg = MovementConfig.get();

		ConfigBuilder builder = ConfigBuilder.create()
				.setParentScreen(parent)
				.setTitle(Component.translatable("config.nethermaysquake.title"));
		ConfigEntryBuilder eb = builder.entryBuilder();

		// ---- Arms & parry
		ConfigCategory arms = category(builder, "arms");

		arms.addEntry(eb.startBooleanToggle(
						Component.translatable("config.offhandparry.knuckleblasterParry"),
						NetherMaySquakeConfig.knuckleblasterParry())
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.offhandparry.knuckleblasterParry.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setKnuckleblasterParry)
				.build());

		arms.addEntry(eb.startBooleanToggle(
						Component.translatable("config.offhandparry.parryExplosions"),
						NetherMaySquakeConfig.parryExplosions())
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.offhandparry.parryExplosions.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setParryExplosions)
				.build());

		arms.addEntry(eb.startDoubleField(
						Component.translatable("config.offhandparry.parryDamageMultiplier"),
						NetherMaySquakeConfig.parryDamageMultiplier())
				.setDefaultValue(2.0)
				.setTooltip(Component.translatable("config.offhandparry.parryDamageMultiplier.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setParryDamageMultiplier)
				.build());

		arms.addEntry(eb.startIntSlider(
						Component.translatable("config.offhandparry.maxAnvilParries"),
						NetherMaySquakeConfig.maxAnvilParries(), 1, 20)
				.setDefaultValue(2)
				.setTooltip(Component.translatable("config.offhandparry.maxAnvilParries.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setMaxAnvilParries)
				.build());

		arms.addEntry(eb.startBooleanToggle(
						Component.translatable("config.offhandparry.armSkins"),
						NetherMaySquakeConfig.armSkins())
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.offhandparry.armSkins.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setArmSkins)
				.build());

		// ---- Whiplash
		ConfigCategory whiplash = category(builder, "whiplash");

		whiplash.addEntry(eb.startBooleanToggle(
						Component.translatable("config.offhandparry.whiplashPlaceBlocks"),
						NetherMaySquakeConfig.whiplashPlaceBlocks())
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.offhandparry.whiplashPlaceBlocks.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setWhiplashPlaceBlocks)
				.build());

		whiplash.addEntry(eb.startBooleanToggle(
						Component.translatable("config.offhandparry.whiplashPlaceLights"),
						NetherMaySquakeConfig.whiplashPlaceLights())
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.offhandparry.whiplashPlaceLights.tooltip"))
				.setSaveConsumer(NetherMaySquakeConfig::setWhiplashPlaceLights)
				.build());

		// ---- Belowland (only shown when the Belowland mod is in the instance)
		if (BelowlandCompat.isBelowlandLoaded()) {
			ConfigCategory belowland = category(builder, "belowland");
			belowland.addEntry(eb.startBooleanToggle(
						Component.translatable("config.nethermaysquake.belowland.primeBosses"),
						NetherMaySquakeConfig.primeBosses())
					.setDefaultValue(false)
					.setTooltip(Component.translatable("config.nethermaysquake.belowland.primeBosses.tooltip"))
					.setSaveConsumer(NetherMaySquakeConfig::setPrimeBosses)
					.build());
		}

		// ---- Movement
		ConfigCategory movement = category(builder, "movement");

		movement.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.movement.walk"), cfg.walkSpeedMultiplier)
				.setDefaultValue(3.0)
				.setTooltip(Component.translatable("ultramovement.config.movement.walk.tooltip"))
				.setSaveConsumer(v -> cfg.walkSpeedMultiplier = v)
				.build());
		movement.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.movement.sprint"), cfg.allowSprinting)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("ultramovement.config.movement.sprint.tooltip"))
				.setSaveConsumer(v -> cfg.allowSprinting = v)
				.build());
		movement.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.movement.step"), cfg.stepHeight)
				.setDefaultValue(1.25)
				.setTooltip(Component.translatable("ultramovement.config.movement.step.tooltip"))
				.setSaveConsumer(v -> cfg.stepHeight = v)
				.build());
		movement.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.movement.cap"), cfg.speedCapEnabled)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("ultramovement.config.movement.cap.tooltip"))
				.setSaveConsumer(v -> cfg.speedCapEnabled = v)
				.build());
		movement.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.movement.cap.speed"), cfg.speedCap)
				.setDefaultValue(72.0)
				.setTooltip(Component.translatable("ultramovement.config.movement.cap.speed.tooltip"))
				.setSaveConsumer(v -> cfg.speedCap = v)
				.build());
		movement.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.movement.headRoll"), cfg.headRolling)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.movement.headRoll.tooltip"))
				.setSaveConsumer(v -> cfg.headRolling = v)
				.build());

		// ---- Jumping
		ConfigCategory jump = category(builder, "jump");

		jump.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.jump.height"), cfg.jumpBoost)
				.setDefaultValue(1.4133)
				.setTooltip(Component.translatable("ultramovement.config.jump.height.tooltip"))
				.setSaveConsumer(v -> cfg.jumpBoost = v)
				.build());

		// ---- Dash
		ConfigCategory dash = category(builder, "dash");

		dash.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.dash.enabled"), cfg.dashEnabled)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.dash.enabled.tooltip"))
				.setSaveConsumer(v -> cfg.dashEnabled = v)
				.build());
		dash.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.dash.max"), cfg.maxDashes, 0, 10)
				.setDefaultValue(3)
				.setTooltip(Component.translatable("ultramovement.config.dash.max.tooltip"))
				.setSaveConsumer(v -> cfg.maxDashes = v)
				.build());
		dash.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.dash.speed"), cfg.dashSpeed)
				.setDefaultValue(1.1)
				.setTooltip(Component.translatable("ultramovement.config.dash.speed.tooltip"))
				.setSaveConsumer(v -> cfg.dashSpeed = v)
				.build());
		dash.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.dash.duration"), cfg.dashDurationTicks, 1, 40)
				.setDefaultValue(8)
				.setTooltip(Component.translatable("ultramovement.config.dash.duration.tooltip"))
				.setSaveConsumer(v -> cfg.dashDurationTicks = v)
				.build());
		dash.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.dash.invulnerability"), cfg.dashInvulnerabilityTicks, 0, 40)
				.setDefaultValue(4)
				.setTooltip(Component.translatable("ultramovement.config.dash.invulnerability.tooltip"))
				.setSaveConsumer(v -> cfg.dashInvulnerabilityTicks = v)
				.build());
		dash.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.dash.recharge"), cfg.dashRechargeTicks, 1, 200)
				.setDefaultValue(30)
				.setTooltip(Component.translatable("ultramovement.config.dash.recharge.tooltip"))
				.setSaveConsumer(v -> cfg.dashRechargeTicks = v)
				.build());
		dash.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.dash.longjump"), cfg.dashLongJumpBoost)
				.setDefaultValue(1.1)
				.setTooltip(Component.translatable("ultramovement.config.dash.longjump.tooltip"))
				.setSaveConsumer(v -> cfg.dashLongJumpBoost = v)
				.build());
		dash.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.dash.longjump.window"), cfg.dashLongJumpWindowTicks, 0, 60)
				.setDefaultValue(12)
				.setTooltip(Component.translatable("ultramovement.config.dash.longjump.window.tooltip"))
				.setSaveConsumer(v -> cfg.dashLongJumpWindowTicks = v)
				.build());

		// ---- Slide
		ConfigCategory slide = category(builder, "slide");

		slide.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.slide.enabled"), cfg.slideEnabled)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.slide.enabled.tooltip"))
				.setSaveConsumer(v -> cfg.slideEnabled = v)
				.build());
		slide.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slide.speed"), cfg.slideSpeed)
				.setDefaultValue(1.2)
				.setTooltip(Component.translatable("ultramovement.config.slide.speed.tooltip"))
				.setSaveConsumer(v -> cfg.slideSpeed = v)
				.build());
		slide.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slide.jump"), cfg.slideJumpBoost)
				.setDefaultValue(1.25)
				.setTooltip(Component.translatable("ultramovement.config.slide.jump.tooltip"))
				.setSaveConsumer(v -> cfg.slideJumpBoost = v)
				.build());

		// ---- Wall jumping
		ConfigCategory wall = category(builder, "wall");

		wall.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.wall.enabled"), cfg.wallJumpEnabled)
				.setDefaultValue(true)
				.setSaveConsumer(v -> cfg.wallJumpEnabled = v)
				.build());
		wall.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.wall.max"), cfg.maxWallJumps, 0, 20)
				.setDefaultValue(3)
				.setTooltip(Component.translatable("ultramovement.config.wall.max.tooltip"))
				.setSaveConsumer(v -> cfg.maxWallJumps = v)
				.build());
		wall.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.wall.power"), cfg.wallJumpPower)
				.setDefaultValue(0.92)
				.setSaveConsumer(v -> cfg.wallJumpPower = v)
				.build());
		wall.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.wall.push"), cfg.wallJumpPush)
				.setDefaultValue(0.2)
				.setTooltip(Component.translatable("ultramovement.config.wall.push.tooltip"))
				.setSaveConsumer(v -> cfg.wallJumpPush = v)
				.build());
		wall.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.wall.slide"), cfg.wallSlideEnabled)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.wall.slide.tooltip"))
				.setSaveConsumer(v -> cfg.wallSlideEnabled = v)
				.build());
		wall.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.wall.slide.speed"), cfg.wallSlideFallSpeed)
				.setDefaultValue(0.08)
				.setSaveConsumer(v -> cfg.wallSlideFallSpeed = v)
				.build());

		// ---- Slam
		ConfigCategory slam = category(builder, "slam");

		slam.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.slam.enabled"), cfg.slamEnabled)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.slam.enabled.tooltip"))
				.setSaveConsumer(v -> cfg.slamEnabled = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.speed"), cfg.slamSpeed)
				.setDefaultValue(1.6)
				.setSaveConsumer(v -> cfg.slamSpeed = v)
				.build());
		slam.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.slam.window"), cfg.slamJumpWindowTicks, 0, 40)
				.setDefaultValue(18)
				.setTooltip(Component.translatable("ultramovement.config.slam.window.tooltip"))
				.setSaveConsumer(v -> cfg.slamJumpWindowTicks = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.height"), cfg.slamJumpHeight)
				.setDefaultValue(2.0)
				.setTooltip(Component.translatable("ultramovement.config.slam.height.tooltip"))
				.setSaveConsumer(v -> cfg.slamJumpHeight = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.base"), cfg.slamJumpBaseMultiplier)
				.setDefaultValue(6.0)
				.setTooltip(Component.translatable("ultramovement.config.slam.base.tooltip"))
				.setSaveConsumer(v -> cfg.slamJumpBaseMultiplier = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.gain"), cfg.slamJumpPerTick)
				.setDefaultValue(0.03)
				.setTooltip(Component.translatable("ultramovement.config.slam.gain.tooltip"))
				.setSaveConsumer(v -> cfg.slamJumpPerTick = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.max"), cfg.slamJumpMaxMultiplier)
				.setDefaultValue(12.0)
				.setTooltip(Component.translatable("ultramovement.config.slam.max.tooltip"))
				.setSaveConsumer(v -> cfg.slamJumpMaxMultiplier = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.wall"), cfg.slamWallJumpMultiplier)
				.setDefaultValue(3.5)
				.setTooltip(Component.translatable("ultramovement.config.slam.wall.tooltip"))
				.setSaveConsumer(v -> cfg.slamWallJumpMultiplier = v)
				.build());
		slam.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.slam.radius"), cfg.slamImpactRadius)
				.setDefaultValue(2.5)
				.setTooltip(Component.translatable("ultramovement.config.slam.radius.tooltip"))
				.setSaveConsumer(v -> cfg.slamImpactRadius = v)
				.build());

		// ---- Survival
		ConfigCategory survival = category(builder, "survival");

		survival.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.survival.hunger"), cfg.removeHunger)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.survival.hunger.tooltip"))
				.setSaveConsumer(v -> cfg.removeHunger = v)
				.build());
		survival.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.survival.fall"), cfg.disableFallDamage)
				.setDefaultValue(true)
				.setSaveConsumer(v -> cfg.disableFallDamage = v)
				.build());
		survival.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.survival.regen"), cfg.disableNaturalRegen)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.survival.regen.tooltip"))
				.setSaveConsumer(v -> cfg.disableNaturalRegen = v)
				.build());
		survival.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.survival.blood"), cfg.bloodHealEnabled)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("ultramovement.config.survival.blood.tooltip"))
				.setSaveConsumer(v -> cfg.bloodHealEnabled = v)
				.build());
		survival.addEntry(eb.startDoubleField(Component.translatable("ultramovement.config.survival.blood.radius"), cfg.bloodHealRadius)
				.setDefaultValue(2.0)
				.setSaveConsumer(v -> cfg.bloodHealRadius = v)
				.build());
		survival.addEntry(eb.startIntSlider(Component.translatable("ultramovement.config.survival.blood.intensity"), cfg.bloodIntensity, 0, 100)
				.setDefaultValue(50)
				.setTooltip(Component.translatable("ultramovement.config.survival.blood.intensity.tooltip"))
				.setSaveConsumer(v -> cfg.bloodIntensity = v)
				.build());

		// ---- Water
		ConfigCategory water = category(builder, "water");

		water.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.water.removePhysics"), cfg.removeWaterPhysics)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.nethermaysquake.water.removePhysics.tooltip"))
				.setSaveConsumer(v -> cfg.removeWaterPhysics = v)
				.build());
		water.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.water.noDrowning"), cfg.removeDrowning)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.nethermaysquake.water.noDrowning.tooltip"))
				.setSaveConsumer(v -> cfg.removeDrowning = v)
				.build());
		water.addEntry(eb.startDoubleField(Component.translatable("config.nethermaysquake.water.gravity"), cfg.waterGravity)
				.setDefaultValue(0.03)
				.setTooltip(Component.translatable("config.nethermaysquake.water.gravity.tooltip"))
				.setSaveConsumer(v -> cfg.waterGravity = v)
				.build());
		water.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.water.bounce"), cfg.slideBouncesOnWater)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.nethermaysquake.water.bounce.tooltip"))
				.setSaveConsumer(v -> cfg.slideBouncesOnWater = v)
				.build());

		// ---- Sounds
		ConfigCategory sounds = category(builder, "sounds");

		sounds.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.sounds.enabled"), cfg.soundsEnabled)
				.setDefaultValue(true)
				.setSaveConsumer(v -> cfg.soundsEnabled = v)
				.build());
		sounds.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.sounds.robot"), cfg.robotJumpSound)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("ultramovement.config.sounds.robot.tooltip"))
				.setSaveConsumer(v -> cfg.robotJumpSound = v)
				.build());
		sounds.addEntry(eb.startBooleanToggle(Component.translatable("ultramovement.config.sounds.jarmo"), cfg.jarmoJumpSound)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("ultramovement.config.sounds.jarmo.tooltip"))
				.setSaveConsumer(v -> cfg.jarmoJumpSound = v)
				.build());

		// ---- HUD
		ConfigCategory hud = category(builder, "hud");

		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.hideHunger"), cfg.hideHungerBar)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.hideHunger.tooltip"))
				.setSaveConsumer(v -> cfg.hideHungerBar = v)
				.build());
		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.ultrakill"), cfg.ultrakillHud)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.ultrakill.tooltip"))
				.setSaveConsumer(v -> cfg.ultrakillHud = v)
				.build());
		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.hotbar"), cfg.showVanillaHotbar)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.hotbar.tooltip"))
				.setSaveConsumer(v -> cfg.showVanillaHotbar = v)
				.build());
		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.crosshairDash"), cfg.showCrosshairDashBars)
				.setDefaultValue(true)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.crosshairDash.tooltip"))
				.setSaveConsumer(v -> cfg.showCrosshairDashBars = v)
				.build());
		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.centerHand"), cfg.centerMainHand)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.centerHand.tooltip"))
				.setSaveConsumer(v -> cfg.centerMainHand = v)
				.build());
		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.onTop"), cfg.hudAlwaysOnTop)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.onTop.tooltip"))
				.setSaveConsumer(v -> cfg.hudAlwaysOnTop = v)
				.build());
		hud.addEntry(eb.startBooleanToggle(Component.translatable("config.nethermaysquake.hud.speedometer"), cfg.speedometer)
				.setDefaultValue(false)
				.setTooltip(Component.translatable("config.nethermaysquake.hud.speedometer.tooltip"))
				.setSaveConsumer(v -> cfg.speedometer = v)
				.build());
		hud.addEntry(eb.startStrField(Component.translatable("config.nethermaysquake.hud.healthColor"), cfg.healthColorHex)
				.setDefaultValue("#FF1010")
				.setTooltip(Component.translatable("config.nethermaysquake.hud.healthColor.tooltip"))
				.setSaveConsumer(v -> cfg.healthColorHex = v)
				.build());
		hud.addEntry(eb.startStrField(Component.translatable("config.nethermaysquake.hud.dashColor"), cfg.dashColorHex)
				.setDefaultValue("#3C9BFF")
				.setTooltip(Component.translatable("config.nethermaysquake.hud.dashColor.tooltip"))
				.setSaveConsumer(v -> cfg.dashColorHex = v)
				.build());

		// The arms entries write the spec as they are edited; this flushes the movement fields into
		// the same spec and saves the one file.
		builder.setSavingRunnable(MovementConfig::save);

		return builder.build();
	}

	private static ConfigCategory category(ConfigBuilder builder, String name) {
		return builder.getOrCreateCategory(
				Component.translatable("config.nethermaysquake.category." + name));
	}
}
