package dev.ultramovement.movement;

import dev.ultramovement.ModSounds;
import dev.ultramovement.UltraMovementClient;
import dev.ultramovement.client.LoopSound;
import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.net.DashPayload;
import dev.ultramovement.net.SlamImpactPayload;
import dev.ultramovement.net.SlidePayload;
import dev.ultramovement.water.WaterPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.nethermaysquake.network.Network;

/**
 * Client side ULTRAKILL movement. Minecraft players are moved by their own client,
 * so every velocity change here happens on the client and is synced to the server
 * through the normal movement packets.
 */
public final class ClientMovement {
    private static final double VANILLA_JUMP = 0.42;
    /** How high vanilla's 0.42 jump velocity actually carries a player. */
    private static final double VANILLA_JUMP_HEIGHT = 1.2522;
    /** Vanilla walking works out at about 4.317 blocks a second. */
    private static final double VANILLA_WALK_PER_TICK = 0.21585;
    /** How close to the water surface the feet must be for a slide to skim instead of sink. */
    private static final double WATER_SURFACE_DEPTH = 0.95;
    /** Ticks between water jumps, so holding jump cannot fly you straight up a pool. */
    private static final int WATER_JUMP_COOLDOWN_TICKS = 8;
    /** Ticks a wall jump keeps pushing you off the wall, so holding into it cannot pin you there. */
    private static final int WALL_PUSH_TICKS = 6;
    /**
     * How much of a slam's jump multiplier goes into the slide's speed. A multiplier is a height,
     * and sliding at that many times the slide speed would be hundreds of blocks a second, so it is
     * taken as a quarter: a plain slam still slides at well over twice the normal speed.
     */
    private static final double SLAM_SLIDE_SCALE = 0.25;
    /** Fastest a slide may go, in blocks per tick (72 blocks a second). */
    private static final double SLIDE_MAX_SPEED = 3.6;
    /** Fastest a slam-fed slide may go, in blocks per tick. */
    private static final double SLAM_SLIDE_MAX = SLIDE_MAX_SPEED;
    /** Extra horizontal speed a Super Slide Jump gets over a normal slide jump. */
    private static final double SUPER_SLIDE_MULT = 1.15;
    /** Ticks after letting go of slide in which a jump is a Super Slide Jump (1-3 frames). */
    private static final int SLIDE_RELEASE_TICKS = 3;
    /** Ground friction that pulls excess slide speed back down toward the base slide speed. */
    private static final double SLIDE_FRICTION = 0.025;
    /** How soon after leaving the ground a slide press becomes an airborne dive instead of a slam. */
    private static final int DIVE_WINDOW_TICKS = 4;
    /** Ticks the slam key must stay held after touching down for a Power Slam shockwave (0.1s). */
    private static final int POWER_SLAM_HOLD_TICKS = 2;
    /** A fall shorter than this is a step, not a landing worth a sound. */
    private static final double LANDING_SOUND_FALL = 0.35;
    /** How fast the strafe keys nudge a slide sideways, in blocks per tick (5 blocks a second). */
    private static final double SLIDE_STRAFE_SPEED = 0.25;
    /** How fast the player can drift while slamming, in blocks per tick (0.48 blocks a second). */
    private static final double SLAM_AIR_SPEED = 0.024;
    /** A slide starts when the ground is this close below the feet (half a block). */
    private static final double SLIDE_GROUND_REACH = 0.5;
    /** A jump pressed while sliding still works if it comes this soon after leaving the ground (5 ticks). */
    private static final int SLIDE_JUMP_BUFFER_TICKS = 5;
    /** How long a jump press waits to bounce off a mob hit by a slam (5 ticks = 0.25 seconds). */
    private static final int SLAM_BOUNCE_BUFFER_TICKS = 5;
    /** How much of the last slam jump's height each chained slam jump keeps. */
    private static final double SLAM_CARRY_RETENTION = 0.8;
    /** Damage growth for every tick spent in the slam state (5% per tick, not 25%). */
    private static final double SLAM_DAMAGE_PER_TICK = 0.05;

    private static LoopSound slideLoop;
    private static LoopSound wallSlideLoop;
    private static LoopSound slamLoop;

    private static int dashTicks;
    private static int dashCharges = -1;
    private static int rechargeTimer;
    private static Vec3 dashDir = Vec3.ZERO;
    /** Ticks left in which jumping still carries the horizontal speed of a ground dash. */
    private static int dashMomentumTicks;

    private static boolean sliding;
    /** True last tick if a slide was running, so its end sound plays however it stopped. */
    private static boolean wasSliding;
    private static Vec3 slideDir = Vec3.ZERO;
    private static double slideSpeed;
    private static boolean sentSliding;
    /** Ticks a slide jump press stays queued while waiting to be jumpable (5 ticks). */
    private static int slideJumpBufferTicks;
    /** Set for the tick a slide jump fires, so the jump boost cannot be overwritten. */
    private static boolean slideJumpedThisTick;
    /** Used so a jump press is read from the key itself as well as its click queue. */
    private static boolean jumpWasDown;

    private static int wallJumps;
    private static int wallJumpCooldown;

    private static boolean slamming;
    private static int slamCharge;
    private static int slamWindow;
    /** True while the dash is holding gravity off, so nothing else can leave it off. */
    private static boolean gravityHeld;
    /** Wall jumps taken during the current slam, each one worth a storage multiplier. */
    private static int slamStorageStacks;
    /** Multiplier of the last slam jump, so chained slam jumps keep part of its height. */
    private static double slamCarriedMultiplier;
    /** Height of the last slam storage jump, the ceiling for slam jumps chained after it. */
    private static double slamStorageCapMultiplier;
    /** Damage multiplier of the last slam, so chained slams carry damage scaling too. */
    private static double slamCarriedDamageMultiplier;
    /** Damage ceiling after a storage jump, matching slamStorageCapMultiplier. */
    private static double slamDamageStorageCapMultiplier;
    /** Ticks left in which a jump still takes the height a slam-fed slide is carrying. */
    private static int slideSlamTicks;
    /** That height, in blocks. */
    private static double slideSlamHeight;
    /** Ticks left in which the push from a wall jump keeps you off the wall. */
    private static int wallPushTicks;
    /** Unit vector pointing away from the wall that was jumped off. */
    private static Vec3 wallPushDir = Vec3.ZERO;

    private static boolean wasOnGround;
    /** How far the current fall has gone, so a landing knows it was worth a sound. */
    private static double fallSinceAirborne;
    private static boolean wallJumpedThisTick;
    /** Set once the out-of-stamina cue has played this tick, so one attempt cannot double up. */
    private static boolean outOfDashCued;
    /** Used so the slam fires on the press, not while crouch is held. */
    private static boolean sneakWasDown;
    /** Ticks left before another jump in water is allowed. */
    private static int waterJumpCooldown;
    /** Ticks left in which a mace wind burst keeps its own velocity instead of input control. */
    private static int windBurstTicks;
    /** Ticks a jump press during a slam waits for a mob to hit. */
    private static int slamJumpBufferTicks;
    /** Ticks after a slam hits a mob in which jump still bounces off its top. */
    private static int slamMobBounceTicks;
    /** Ticks until a pending Power Slam shockwave fires, and the charge it carries. */
    private static int powerSlamTicks;
    private static int powerSlamCharge;
    private static float powerSlamDamageMultiplier;
    /** True while the slam key has stayed held since the slam began. */
    private static boolean slamPowerEligible;
    /** Airborne ticks since leaving the ground, used to spot a jump-then-slide dive. */
    private static int ticksSinceAir;
    /** Ticks left for a Super Slide Jump after letting go of slide. */
    private static int slideReleaseTicks;
    private static Vec3 slideReleaseDir = Vec3.ZERO;
    private static double slideReleaseSpeed;

    private ClientMovement() {
    }

    /**
     * Loop sounds resolve their sound events lazily: deferred holders are only bound
     * after the registry events run, which happens after the mod constructor.
     */
    private static void ensureLoops() {
        if (slideLoop == null) {
            slideLoop = new LoopSound(ModSounds.SLIDE_LOOP.get(), 0.5f);
            wallSlideLoop = new LoopSound(ModSounds.WALL_SLIDE_LOOP.get(), 0.5f);
            slamLoop = new LoopSound(ModSounds.SLAM_AIR.get(), 0.7f);
        }
    }

    public static boolean isSliding() {
        return sliding;
    }

    /** Charges the crosshair indicator should draw as filled. */
    public static int getDashCharges() {
        MovementConfig config = MovementConfig.get();
        if (dashCharges < 0) {
            return config.maxDashes;
        }
        return Math.min(dashCharges, config.maxDashes);
    }

    /** 0..1 progress of the charge currently recharging. */
    public static float getRechargeProgress() {
        MovementConfig config = MovementConfig.get();
        if (dashCharges >= config.maxDashes) {
            return 1.0f;
        }
        int ticks = Math.max(1, config.dashRechargeTicks);
        return Math.max(0.0f, Math.min(1.0f, rechargeTimer / (float) ticks));
    }

    /**
     * A slam was banked and the next jump should spend it. Charge is not required: even a
     * slam that touched down at once gets the base multiplier.
     */
    private static boolean slamJumpReady() {
        return slamWindow > 0;
    }

    public static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            reset(minecraft);
            return;
        }
        ensureLoops();

        MovementConfig config = MovementConfig.get();
        PlayerSpeed.apply(player);

        if (dashCharges < 0) {
            dashCharges = config.maxDashes;
        }
        outOfDashCued = false;
        recharge(config, minecraft, player);

        if (wallJumpCooldown > 0) {
            wallJumpCooldown--;
        }
        if (slamWindow > 0) {
            slamWindow--;
            if (slamWindow == 0) {
                slamCarriedMultiplier = 0.0;
                slamStorageCapMultiplier = 0.0;
                slamCarriedDamageMultiplier = 0.0;
                slamDamageStorageCapMultiplier = 0.0;
            }
        }
        if (dashMomentumTicks > 0) {
            dashMomentumTicks--;
        }
        if (waterJumpCooldown > 0) {
            waterJumpCooldown--;
        }
        if (slideSlamTicks > 0) {
            slideSlamTicks--;
        }
        if (slideJumpBufferTicks > 0) {
            slideJumpBufferTicks--;
        }
        if (wallPushTicks > 0) {
            wallPushTicks--;
        }
        if (windBurstTicks > 0) {
            windBurstTicks--;
        }
        if (slamJumpBufferTicks > 0) {
            slamJumpBufferTicks--;
        }
        if (slamMobBounceTicks > 0) {
            slamMobBounceTicks--;
        }
        if (slideReleaseTicks > 0) {
            slideReleaseTicks--;
        }
        wallJumpedThisTick = false;
        slideJumpedThisTick = false;

        boolean onGround = player.onGround();
        if (onGround) {
            ticksSinceAir = 0;
        } else {
            ticksSinceAir++;
        }
        boolean sneaking = player.input.shiftKeyDown;
        boolean slamPressed = sneaking && !sneakWasDown;
        boolean jumpDown = minecraft.options.keyJump.isDown();
        boolean jumpPressed = UltraMovementClient.consumeJumpPress() || (jumpDown && !jumpWasDown);
        boolean canMove = !player.getAbilities().flying && !player.isSpectator() && !player.isDeadOrDying();

        if (onGround) {
            wallJumps = 0;
        }

        // Landing
        if (onGround && !wasOnGround) {
            if (!slamming && slamCharge > 0) {
                slamWindow = config.slamJumpWindowTicks;
            } else if (!slamming && !slamJumpReady()) {
                // A normal landing without a banked slam ends the slam jump chain.
                slamCarriedMultiplier = 0.0;
                slamStorageCapMultiplier = 0.0;
                slamCarriedDamageMultiplier = 0.0;
                slamDamageStorageCapMultiplier = 0.0;
            }
            // A slam has its own, heavier landing sound; everything else lands on "Landing".
            if (!slamming && fallSinceAirborne > LANDING_SOUND_FALL) {
                play(minecraft, player, ModSounds.LANDING.get(), 1.0f);
            }
            fallSinceAirborne = 0.0;
            player.fallDistance = 0.0f;
        } else if (!onGround) {
            fallSinceAirborne = Math.max(fallSinceAirborne, player.fallDistance);
        }

        // A Power Slam shockwave fires only after the key stays held 0.1s past touch-down.
        if (powerSlamTicks > 0) {
            if (!sneaking) {
                powerSlamTicks = 0;
                sendSlamImpact(minecraft, player, false, powerSlamCharge, powerSlamDamageMultiplier);
            } else if (--powerSlamTicks == 0) {
                sendSlamImpact(minecraft, player, true, powerSlamCharge, powerSlamDamageMultiplier);
            }
        }
        // Only drop stored slam height once it is really spent: a slam that lands in this
        // very tick still has to bank its charge and hit for it.
        if (onGround && !slamming && !slamJumpReady() && slamCharge > 0) {
            slamCharge = 0;
        }
        if (!canMove) {
            sliding = false;
            dashTicks = 0;
            slamming = false;
            powerSlamTicks = 0;
            holdGravity(player, false);
            syncSlide(minecraft, player);
            stopLoops(minecraft);
            updateSlideEndSound(minecraft, player);
            wasOnGround = onGround;
            sneakWasDown = sneaking;
            jumpWasDown = jumpDown;
            return;
        }

        // Dash: one real press is one dash. Holding the button, or the key repeat it sends, cannot
        // queue another dash; there is no wait between presses beyond the dash already running.
        if (UltraMovementClient.consumeDashPress()) {
            // No wait between presses: a press during a dash starts the next dash at once, as long
            // as a charge is left. Only the held button, and its key repeat, cannot dash again.
            if (config.dashEnabled && dashCharges > 0) {
                // A jump on the same tick wins: the dash would only swallow it.
                if (!(onGround && player.getDeltaMovement().y > 0.02)) {
                    startDash(minecraft, player, config, onGround);
                }
            } else if (config.dashEnabled && config.maxDashes > 0 && dashTicks <= 0) {
                // Pressed with nothing in the meter: the dash is refused, and that refusal is
                // what the out-of-dash sound is for. Pressing mid-dash is not a refusal.
                playOutOfDash(minecraft, player);
            }
        }

        boolean dashingThisTick = dashTicks > 0;
        if (dashingThisTick) {
            // Vertical movement is stopped dead for the whole dash: no fall, no lift and no
            // drift. Gravity is off so nothing pulls you down while it runs.
            double vertical = player.getDeltaMovement().y;
            // Checked against the ground from before the tick: a jump already lifted the
            // player, so onGround is false by the time this runs on that very tick.
            boolean jumped = wasOnGround && vertical > 0.02;
            // A fresh crouch press on a grounded dash leaves the dash into a slide at once,
            // carrying the dash speed into it. The press is never swallowed by the dash.
            boolean slideOut = !jumped && slamPressed && config.slideEnabled
                    && (onGround || withinSlideGroundReach(player));
            if (slideOut) {
                dashTicks = 0;
                dashMomentumTicks = 0;
                slideReleaseTicks = 0;
                holdGravity(player, false);
                Vec3 input = movementInput(player);
                slideDir = input.lengthSqr() > 1.0E-4 ? input : dashDir;
                slideSpeed = Math.min(SLIDE_MAX_SPEED,
                        Math.max(Math.max(player.getDeltaMovement().horizontalDistance(),
                                config.dashSpeed), config.slideSpeed));
                if (slamJumpReady()) {
                    double multiplier = slamMultiplier(config);
                    double damageMultiplier = slamDamageMultiplier(config);
                    slideSlamHeight = config.slamJumpHeight * multiplier;
                    slideSlamTicks = slamWindow;
                    recordSlamJump(multiplier, damageMultiplier);
                }
                sliding = true;
                slideJumpBufferTicks = jumpPressed ? SLIDE_JUMP_BUFFER_TICKS : 0;
                player.setDeltaMovement(slideDir.x * slideSpeed, 0.0, slideDir.z * slideSpeed);
                player.fallDistance = 0.0f;
                stopLoops(minecraft);
            } else {
            if (!jumped) {
                // A hair of downward movement keeps the ground contact alive. With a flat
                // zero the game reports you as airborne, which silently blocks jumping -
                // and that is why the dash used to swallow every jump.
                double hold = withinGroundReach(player) ? -0.02 : 0.0;
                player.setDeltaMovement(dashDir.x * config.dashSpeed, hold, dashDir.z * config.dashSpeed);
            }
            holdGravity(player, true);
            player.fallDistance = 0.0f;
            dashTicks--;
            sliding = false;
            slamming = false;
            if (jumped) {
                // Jumping on the ground ends the dash on the spot and throws you forwards
                // instead of waiting the dash out; applyJump adds the jump height on top.
                // That throw is the long jump, and it costs a second dash charge: two charges
                // ready are enough for the boost, an emptied meter is not.
                dashTicks = 0;
                dashMomentumTicks = 0;
                boolean longJump = spendLongJump();
                double boost = longJump ? config.dashLongJumpBoost : 1.0;
                player.setDeltaMovement(
                        dashDir.x * config.dashSpeed * boost,
                        vertical,
                        dashDir.z * config.dashSpeed * boost
                );
                if (longJump) {
                    play(minecraft, player, ModSounds.LONG_JUMP.get(), 1.0f);
                } else {
                    // The jump goes ahead, the long jump does not: no charge was spare to pay
                    // for it, so the same out-of-stamina cue as a refused dash.
                    playOutOfDash(minecraft, player);
                }
            }
            if (dashTicks <= 0) {
                holdGravity(player, false);
            }
            stopLoops(minecraft);
            }
        } else {
            Direction wall = findWall(player);
            boolean mobBouncedThisTick = false;

            // Slam: pressing crouch in the air starts it and it stays on until you land.
            // The downward force is applied once, on that press. Nothing keeps pushing you
            // down afterwards, so a wall jump during a slam keeps the height it gives you
            // while the slam state carries on and keeps banking charge. A slide pressed just
            // after a jump while moving is an airborne dive instead.
            if (config.slamEnabled && !onGround && slamPressed && !sliding && !slamming) {
                if (canStartDive(player, config)) {
                    startDive(player, config);
                } else {
                    slamming = true;
                    slamPowerEligible = true;
                    slamCharge = 0;
                    slamStorageStacks = 0;
                    slamJumpBufferTicks = 0;
                    slamMobBounceTicks = 0;
                    powerSlamTicks = 0;
                    slideReleaseTicks = 0;
                    // A slam kills all horizontal and upward speed at once, like a down-dash.
                    player.setDeltaMovement(0.0, -config.slamSpeed, 0.0);
                    player.fallDistance = 0.0f;
                }
            }
            // Letting go of the key in mid-air cancels the shockwave for this slam.
            if (slamming && !sneaking) {
                slamPowerEligible = false;
            }
            if (slamming && jumpPressed) {
                slamJumpBufferTicks = SLAM_BOUNCE_BUFFER_TICKS;
            }
            if (slamming) {
                boolean landedOnMob = !onGround && slamHitEntity(player);
                boolean mobBounce = landedOnMob && (jumpPressed || slamJumpBufferTicks > 0);
                if (mobBounce) {
                    bounceOffSlamMob(minecraft, player, config, true);
                    mobBouncedThisTick = true;
                    slamJumpBufferTicks = 0;
                } else if (onGround || landedOnMob) {
                    // The slam ends the instant it hits the ground or lands on a mob: the
                    // dive is dropped, no downward force is left over, and the impact hits
                    // what is around it. Holding slide through touch-down keeps the slam's
                    // power for a Power Slam and turns straight into a slam-fed slide.
                    boolean power = sneaking && slamPowerEligible;
                    int charge = slamCharge;
                    slamming = false;
                    slamPowerEligible = false;
                    slamWindow = config.slamJumpWindowTicks;
                    if (landedOnMob) {
                        wallJumps = 0;
                    }
                    player.setDeltaMovement(player.getDeltaMovement().x, 0.0, player.getDeltaMovement().z);
                    player.fallDistance = 0.0f;
                    slamLoop.stop(minecraft);
                    play(minecraft, player, ModSounds.SLAM_LAND.get(), 1.0f);
                    float slamDamage = (float) slamDamageMultiplier(config);
                    if (power) {
                        powerSlamTicks = POWER_SLAM_HOLD_TICKS;
                        powerSlamCharge = charge;
                        powerSlamDamageMultiplier = slamDamage;
                    } else {
                        sendSlamImpact(minecraft, player, false, charge, slamDamage);
                    }
                    slamMobBounceTicks = landedOnMob ? SLAM_BOUNCE_BUFFER_TICKS : 0;
                    slamJumpBufferTicks = 0;
                } else {
                    player.fallDistance = 0.0f;
                    // The charge keeps growing for the whole fall: the jump multiplier has its
                    // own cap, while the shockwave launch scales with no upper limit.
                    if (slamCharge < 1_000_000) {
                        slamCharge++;
                    }
                }
            }
            // A jump pressed right after the slam clipped a mob's top still bounces off it.
            if (!slamming && !mobBouncedThisTick && slamMobBounceTicks > 0 && !onGround
                    && jumpPressed) {
                bounceOffSlamMob(minecraft, player, config, false);
                mobBouncedThisTick = true;
                slamMobBounceTicks = 0;
                slamJumpBufferTicks = 0;
            }

            // Water is air with less gravity now, so the plain jump has to work in it too.
            // Vanilla cannot do it here: its ground jump and its swim are both inside the
            // isAffectedByFluids branch, which water turns off. This applies in the air and on
            // the bottom alike, otherwise a deep pool would be a trap.
            if (config.removeWaterPhysics && jumpPressed && !sliding && !slamming
                    && !mobBouncedThisTick && player.isInWater() && waterJumpCooldown <= 0) {
                player.setDeltaMovement(player.getDeltaMovement().x,
                        Math.max(player.getDeltaMovement().y, VANILLA_JUMP) * config.jumpBoost,
                        player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
                waterJumpCooldown = WATER_JUMP_COOLDOWN_TICKS;
                playJump(minecraft, player, config);
            }

            // Slide
            if (sliding) {
                if (jumpPressed) {
                    slideJumpBufferTicks = SLIDE_JUMP_BUFFER_TICKS;
                }
                boolean jumpable = slideJumpBufferTicks > 0
                        && (onGround || withinSlideGroundReach(player) || player.getDeltaMovement().y > 0.02);
                if (jumpable) {
                    // The jump is detected before the crouch release check, so letting go of crouch
                    // and jumping on the same tick still gets the slide jump and its boost.
                    double upward = Math.max(player.getDeltaMovement().y, VANILLA_JUMP);
                    player.setDeltaMovement(slideDir.x * slideSpeed * config.slideJumpBoost, upward,
                            slideDir.z * slideSpeed * config.slideJumpBoost);
                    player.fallDistance = 0.0f;
                    sliding = false;
                    slideJumpBufferTicks = 0;
                    slideJumpedThisTick = true;
                    slideReleaseTicks = 0;
                } else if (!sneaking || player.horizontalCollision || !config.slideEnabled) {
                    if (!sneaking && !player.horizontalCollision && onGround && slideSpeed > 0.05) {
                        // Letting go of slide remembers its momentum for a Super Slide Jump.
                        slideReleaseTicks = SLIDE_RELEASE_TICKS;
                        slideReleaseDir = slideDir;
                        slideReleaseSpeed = slideSpeed;
                    }
                    sliding = false;
                    slideJumpBufferTicks = 0;
                } else {
                    // A slide is not tied to the ground: off a ledge it keeps its speed and
                    // carries on through the air. Over a liquid surface it skims across at full
                    // speed, but once fully submerged it no longer bounces upward.
                    double vertical = player.getDeltaMovement().y;
                    boolean skim = config.slideBouncesOnWater && atWaterSurface(player) && vertical < 0.02;
                    Vec3 lateral = slideStrafe(player);
                    // Ground friction slowly bleeds any speed above the base slide speed away.
                    if (onGround && slideSpeed > config.slideSpeed) {
                        slideSpeed = Math.max(config.slideSpeed, slideSpeed - SLIDE_FRICTION);
                    }
                    double vx = slideDir.x * slideSpeed + lateral.x;
                    double vz = slideDir.z * slideSpeed + lateral.z;
                    double total = Math.hypot(vx, vz);
                    if (total > SLIDE_MAX_SPEED) {
                        vx *= SLIDE_MAX_SPEED / total;
                        vz *= SLIDE_MAX_SPEED / total;
                    }
                    // Holding the water gravity as the vertical speed cancels the pull exactly, so
                    // the slide skims along the surface without bobbing up or sinking.
                    player.setDeltaMovement(vx, skim ? config.waterGravity : vertical, vz);
                    if (onGround || skim) {
                        player.fallDistance = 0.0f;
                    }
                }
            } else if (withinSlideGroundReach(player) && slamPressed && config.slideEnabled) {
                // Slides start from a standstill too: with no movement keys held you slide
                // the way you are facing. A slide always needs a fresh crouch press: holding
                // the key through a slam landing or a jump cannot start one by itself.
                Vec3 input = movementInput(player);
                slideDir = input.lengthSqr() > 1.0E-4 ? input : facing(player);
                slideSpeed = Math.min(SLIDE_MAX_SPEED,
                        Math.max(player.getDeltaMovement().horizontalDistance(), config.slideSpeed));
                // A slide started out of a dash carries the dash speed for one stamina bar.
                dashMomentumTicks = 0;
                slideReleaseTicks = 0;
                // A slam that feeds a slide spends its multiplier on the slide's speed instead
                // of the next jump's height. Both live out the rest of the slam window, so a jump
                // pressed after the slide still takes the height, and 0.9 seconds after landing
                // the multiplier is gone either way.
                if (slamJumpReady()) {
                    double multiplier = slamMultiplier(config);
                    double damageMultiplier = slamDamageMultiplier(config);
                    double slammed = config.slideSpeed * (1.0 + (multiplier - 1.0) * SLAM_SLIDE_SCALE);
                    slideSpeed = Math.max(slideSpeed, Math.min(slammed, SLAM_SLIDE_MAX));
                    slideSlamHeight = config.slamJumpHeight * multiplier;
                    slideSlamTicks = slamWindow;
                    recordSlamJump(multiplier, damageMultiplier);
                }
                if (jumpPressed) {
                    // Crouch and jump pressed together: start the slide and throw it straight
                    // into the boosted slide jump without waiting for another tick.
                    double upward = Math.max(player.getDeltaMovement().y, VANILLA_JUMP);
                    player.setDeltaMovement(slideDir.x * slideSpeed * config.slideJumpBoost, upward,
                            slideDir.z * slideSpeed * config.slideJumpBoost);
                    sliding = false;
                    slideJumpBufferTicks = 0;
                    slideJumpedThisTick = true;
                    slideReleaseTicks = 0;
                } else {
                    sliding = true;
                    player.setDeltaMovement(slideDir.x * slideSpeed, player.getDeltaMovement().y, slideDir.z * slideSpeed);
                }
                player.fallDistance = 0.0f;
            }

            // A jump that has just left the floor is a ground jump, even with a wall at your
            // shoulder; turning it into a wall jump would replace the jump you asked for.
            boolean jumpedFromGround = wasOnGround && !onGround && player.getDeltaMovement().y > 0.02;

            // Wall jump
            if (wall != null && !onGround && jumpPressed && !jumpedFromGround
                    && !mobBouncedThisTick && config.wallJumpEnabled && wallJumpCooldown <= 0) {
                if (wallJumps < config.maxWallJumps) {
                    wallJumps++;
                    Vec3 normal = Vec3.atLowerCornerOf(wall.getNormal()).scale(-1.0);
                    player.setDeltaMovement(
                            player.getDeltaMovement().x * 0.15 + normal.x * config.wallJumpPush,
                            config.wallJumpPower,
                            player.getDeltaMovement().z * 0.15 + normal.z * config.wallJumpPush
                    );
                    player.fallDistance = 0.0f;
                    wallJumpCooldown = 3;
                    wallJumpedThisTick = true;
                    // The push only lasts a moment, but that moment is enough to peel you off
                    // the wall instead of leaving a held movement key pinning you against it.
                    wallPushTicks = WALL_PUSH_TICKS;
                    wallPushDir = normal;
                    sliding = false;
                    if (slamming) {
                        // Slam storage: the slam keeps running, nothing yanks you back down,
                        // and every wall jump taken while slamming adds another multiplier
                        // to the jump you get when you finally land.
                        slamStorageStacks++;
                    }
                    // The "max reached" cue belongs to the last wall jump you can use.
                    boolean lastWallJump = wallJumps >= config.maxWallJumps;
                    play(minecraft, player,
                            lastWallJump ? ModSounds.WALL_JUMP_MAX.get() : ModSounds.WALL_JUMP.get(), 1.0f);
                } else {
                    wallJumpCooldown = 8;
                }
            }

            // Wall slide
            boolean wallSliding = wall != null && !onGround && !slamming && !sliding
                    && config.wallSlideEnabled && pressingIntoWall(player, wall);
            if (wallSliding && player.getDeltaMovement().y < 0.0) {
                player.setDeltaMovement(player.getDeltaMovement().x,
                        Math.max(player.getDeltaMovement().y, -config.wallSlideFallSpeed),
                        player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
            }

            // Loops
            if (config.soundsEnabled) {
                // The metal scrape is the scrape of the ground: in the air it would be a lie.
                slideLoop.update(minecraft, sliding && onGround);
                wallSlideLoop.update(minecraft, wallSliding);
                slamLoop.update(minecraft, slamming && !onGround);
            } else {
                stopLoops(minecraft);
            }
        }

        // Jumping: boosts the plain jump, spends a banked slam and turns a ground dash plus
        // a jump into a long jump. Running this after the vanilla jump has been applied is
        // what lets the slam bonus actually raise the jump instead of being overwritten.
        if (!wallJumpedThisTick && (wasOnGround || slideJumpedThisTick)
                && player.getDeltaMovement().y > 0.02) {
            applyJump(minecraft, player, config);
        }

        if (!dashingThisTick) {
            // Gravity is only ever off for a dash, so it can never be left off by anything else.
            holdGravity(player, false);
            // A slide jump already carries its boosted speed; do not overwrite it this tick.
            if (!slideJumpedThisTick) {
                applyMovementControl(player, config, onGround);
            }
        }

        // Off by default; when it is on it is the last word on your own horizontal speed.
        if (config.speedCapEnabled) {
            clampSpeed(player, config);
        }

        // The slide hitbox has to be shared with the server, otherwise it pushes the player
        // back out of the gap the client just slid into.
        syncSlide(minecraft, player);
        updateSlideEndSound(minecraft, player);

        wasOnGround = onGround;
        sneakWasDown = sneaking;
        jumpWasDown = jumpDown;
    }

    private static void applyJump(Minecraft minecraft, LocalPlayer player, MovementConfig config) {
        double vx = player.getDeltaMovement().x;
        double vz = player.getDeltaMovement().z;
        double vy = Math.max(player.getDeltaMovement().y, VANILLA_JUMP) * config.jumpBoost;

        if (slamJumpReady()) {
            double multiplier = slamMultiplier(config);
            double damageMultiplier = slamDamageMultiplier(config);
            vy = Math.max(vy, velocityForHeight(config.slamJumpHeight * multiplier));
            recordSlamJump(multiplier, damageMultiplier);
        }

        // Jumping right after a slam-fed slide still takes the height the slide was carrying.
        if (slideSlamTicks > 0) {
            vy = Math.max(vy, velocityForHeight(slideSlamHeight));
            slideSlamTicks = 0;
            slideSlamHeight = 0.0;
        }

        // Super Slide Jump: jumping within 1-3 frames of letting go of slide bursts forward
        // faster than a normal slide jump.
        if (slideReleaseTicks > 0 && slideReleaseSpeed > 0.05) {
            vx = slideReleaseDir.x * slideReleaseSpeed * config.slideJumpBoost * SUPER_SLIDE_MULT;
            vz = slideReleaseDir.z * slideReleaseSpeed * config.slideJumpBoost * SUPER_SLIDE_MULT;
            slideReleaseTicks = 0;
        }

        Vec3 momentum = new Vec3(vx, 0.0, vz);
        // Jumping a moment after the dash ended is still a long jump, on the same terms: a
        // second charge spent, or no boost when the dash had already emptied the meter.
        boolean dashBoosted = false;
        if (dashMomentumTicks > 0 && momentum.lengthSqr() > 1.0E-4
                && momentum.normalize().dot(dashDir) > 0.5) {
            if (spendLongJump()) {
                // Still carrying the dash: keep it going instead of letting ground friction eat it.
                vx = dashDir.x * config.dashSpeed * config.dashLongJumpBoost;
                vz = dashDir.z * config.dashSpeed * config.dashLongJumpBoost;
                dashTicks = 0;
                holdGravity(player, false);
                dashBoosted = true;
                play(minecraft, player, ModSounds.LONG_JUMP.get(), 1.0f);
            } else {
                // The window was open but the meter had nothing spare: the jump is a plain one.
                playOutOfDash(minecraft, player);
            }
        }
        dashMomentumTicks = 0;

        player.setDeltaMovement(vx, vy, vz);
        player.fallDistance = 0.0f;
        playJump(minecraft, player, config);
    }

    /**
     * Walking is driven directly instead of through vanilla acceleration: full speed from
     * the first tick a movement key is held and a dead stop the tick it is released, so
     * there is no spin-up and no sliding to a halt. Ice is left entirely to vanilla so you
     * still glide on it, and in the air momentum is kept exactly (vanilla's airborne drag
     * is undone in {@code PlayerTravelMixin}).
     */
    private static void applyMovementControl(LocalPlayer player, MovementConfig config, boolean onGround) {
        if (sliding || dashTicks > 0 || windBurstTicks > 0 || !overridesMovement(player)) {
            return;
        }
        Vec3 velocity = player.getDeltaMovement();
        Vec3 input = movementInput(player);
        if (slamming) {
            // Slamming keeps falling straight down, but the movement keys may drift you slowly.
            if (input.lengthSqr() > 1.0E-4) {
                player.setDeltaMovement(input.x * SLAM_AIR_SPEED, velocity.y, input.z * SLAM_AIR_SPEED);
            }
            return;
        }
        double walk = config.walkSpeedMultiplier * VANILLA_WALK_PER_TICK;
        if (onGround) {
            player.setDeltaMovement(input.x * walk, velocity.y, input.z * walk);
        } else if (input.lengthSqr() > 1.0E-4) {
            // Air control never costs speed: the new direction keeps whatever speed you
            // already had, or walking speed when that was slower.
            double speed = Math.max(velocity.horizontalDistance(), walk);
            double vx = input.x * speed;
            double vz = input.z * speed;
            if (wallPushTicks > 0) {
                // Just off a wall: holding into it may not cancel the push that got you away,
                // so the inward part of the input is dropped and a light drift is added back.
                double inward = vx * wallPushDir.x + vz * wallPushDir.z;
                if (inward < 0.0) {
                    vx -= wallPushDir.x * inward;
                    vz -= wallPushDir.z * inward;
                }
                double fade = wallPushTicks / (double) WALL_PUSH_TICKS;
                vx += wallPushDir.x * config.wallJumpPush * fade;
                vz += wallPushDir.z * config.wallJumpPush * fade;
            }
            player.setDeltaMovement(vx, velocity.y, vz);
        }
    }

    /**
     * True when jump is only held down on the ground, so vanilla must not jump again on landing.
     * The player has to release jump and press it again for a new ground jump. Flight, riding,
     * climbing and non-removed water physics keep their own held-jump controls.
     */
    public static boolean suppressHeldGroundJump(LocalPlayer player) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!jumpWasDown || minecraft == null || !minecraft.options.keyJump.isDown()) {
            return false;
        }
        if (!player.onGround() || player.getAbilities().flying || player.isPassenger()
                || player.onClimbable() || player.isSpectator() || player.isDeadOrDying()) {
            return false;
        }
        return !(player.isInWater() || player.isInLava()) || WaterPhysics.removedFor(player);
    }

    /** True while this mod, and not vanilla, decides the player's horizontal movement. */
    public static boolean overridesMovement(Entity entity) {
        if (!(entity instanceof LocalPlayer player)) {
            return false;
        }
        if (player.isSpectator() || player.isDeadOrDying() || player.getAbilities().flying) {
            return false;
        }
        if (player.isPassenger() || player.isFallFlying() || player.onClimbable()) {
            return false;
        }
        // Water has no physics for players any more (see WaterPhysics), so it is driven like
        // air; lava keeps vanilla's handling.
        if (player.isInLava() || (player.isInWater() && !WaterPhysics.removedFor(player))) {
            return false;
        }
        // Ice keeps vanilla friction and acceleration, which is what sliding on it is.
        return !(player.onGround() && onSlipperyGround(player));
    }

    private static boolean onSlipperyGround(LocalPlayer player) {
        BlockPos pos = BlockPos.containing(player.getX(), player.getBoundingBox().minY - 0.500001, player.getZ());
        return player.level().getBlockState(pos).getBlock().getFriction() >= 0.8f;
    }

    /**
     * On the ground, or within two pixels of it, so landing from a jump can roll straight
     * into the next slide instead of having to touch down for a full tick first.
     */
    private static boolean withinGroundReach(LocalPlayer player) {
        return withinGroundReach(player, 0.125);
    }

    /** A slide starts from up to half a block above the ground, not just two pixels. */
    private static boolean withinSlideGroundReach(LocalPlayer player) {
        return withinGroundReach(player, SLIDE_GROUND_REACH);
    }

    private static boolean withinGroundReach(LocalPlayer player, double depth) {
        if (player.onGround()) {
            return true;
        }
        if (player.getDeltaMovement().y > 0.02) {
            return false;
        }
        AABB box = player.getBoundingBox();
        AABB probe = new AABB(
                box.minX + 1.0E-4,
                box.minY - depth,
                box.minZ + 1.0E-4,
                box.maxX - 1.0E-4,
                box.minY,
                box.maxZ - 1.0E-4
        );
        return player.level().getBlockCollisions(player, probe).iterator().hasNext();
    }

    /** Bounces the player off a mob hit from above during a slam. */
    private static void bounceOffSlamMob(Minecraft minecraft, LocalPlayer player,
            MovementConfig config, boolean sendImpact) {
        double multiplier = slamMultiplier(config);
        float slamDamage = (float) slamDamageMultiplier(config);
        double bounce = Math.max(velocityForHeight(config.slamJumpHeight * multiplier),
                VANILLA_JUMP * config.jumpBoost);
        Vec3 velocity = player.getDeltaMovement();
        boolean sneaking = player.input.shiftKeyDown;
        int charge = slamCharge;
        boolean power = sneaking && slamPowerEligible;

        slamming = false;
        slamPowerEligible = false;
        // Enemy step reset: landing a slam on a mob refreshes your wall-jump count.
        wallJumps = 0;
        if (sendImpact) {
            if (power) {
                powerSlamTicks = POWER_SLAM_HOLD_TICKS;
                powerSlamCharge = charge;
                powerSlamDamageMultiplier = slamDamage;
            } else {
                sendSlamImpact(minecraft, player, false, charge, slamDamage);
            }
        }
        player.setDeltaMovement(velocity.x, bounce, velocity.z);
        player.fallDistance = 0.0f;
        recordSlamJump(multiplier, slamDamage);
        if (slamLoop != null) {
            slamLoop.stop(minecraft);
        }
        play(minecraft, player, ModSounds.SLAM_LAND.get(), 1.0f);
        playJump(minecraft, player, config);
    }

    /** Sideways drift while sliding: the strafe keys move you slowly left or right. */
    private static Vec3 slideStrafe(LocalPlayer player) {
        double sideways = player.input.leftImpulse;
        if (Math.abs(sideways) < 1.0E-4) {
            return Vec3.ZERO;
        }
        double yaw = Math.toRadians(player.getYRot());
        double x = sideways * Math.cos(yaw);
        double z = sideways * Math.sin(yaw);
        Vec3 direction = new Vec3(x, 0.0, z);
        if (direction.lengthSqr() < 1.0E-6) {
            return Vec3.ZERO;
        }
        return direction.normalize().scale(SLIDE_STRAFE_SPEED);
    }

    /** A mace hit clears the slam so the same swing cannot also land a slam impact. */
    public static void onMaceHit() {
        if (slamming) {
            slamming = false;
            slamCharge = 0;
            slamWindow = 0;
            slamStorageStacks = 0;
            slamCarriedMultiplier = 0.0;
            slamStorageCapMultiplier = 0.0;
            slamCarriedDamageMultiplier = 0.0;
            slamDamageStorageCapMultiplier = 0.0;
            slamJumpBufferTicks = 0;
            slamMobBounceTicks = 0;
            slideSlamTicks = 0;
            if (slamLoop != null) {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft != null) {
                    slamLoop.stop(minecraft);
                }
            }
        }
    }

    /** Throws the player along the wind burst direction, holding that course for a few ticks. */
    public static void startWindBurst(LocalPlayer player, Vec3 velocity) {
        player.setOnGround(false);
        player.setDeltaMovement(velocity);
        player.hasImpulse = true;
        player.hurtMarked = true;
        player.fallDistance = 0.0f;
        windBurstTicks = 4;
    }

    private static void sendSlamImpact(Minecraft minecraft, LocalPlayer player, boolean power,
            int chargeTicks, float damageMultiplier) {
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null || !Network.isRemotePresent(connection.getConnection())) {
            return;
        }
        Network.sendToServer(new SlamImpactPayload(chargeTicks, power, damageMultiplier));
    }

    /**
     * The slam jump's multiplier. Every tick spent in the slam state adds a percentage of the base
     * multiplier, so a longer fall (including a wall-jump slam storage) gives a higher jump. Every
     * wall jump taken during the slam stacks the storage multiplier on top. A chained slam jump
     * keeps most of the height of the last one, and after a storage jump it never rises past that
     * storage jump's height unless this slam adds new wall-jump storage of its own.
     */
    private static double slamMultiplier(MovementConfig config) {
        double timeMultiplier = Math.min(config.slamJumpMaxMultiplier,
                config.slamJumpBaseMultiplier * (1.0 + slamCharge * config.slamJumpPerTick));
        double fresh = timeMultiplier * Math.pow(config.slamWallJumpMultiplier, slamStorageStacks);
        if (slamCarriedMultiplier <= 0.0) {
            return fresh;
        }
        double chained = Math.max(fresh, slamCarriedMultiplier * SLAM_CARRY_RETENTION);
        if (slamStorageCapMultiplier > 0.0 && slamStorageStacks == 0) {
            chained = Math.min(chained, slamStorageCapMultiplier);
        }
        return chained;
    }

    /**
     * The slam's damage multiplier: the same shape as the slam jump height multiplier (base, cap,
     * wall-jump storage stacks, 80% chain carry and storage ceiling) but only 5% per tick.
     */
    private static double slamDamageMultiplier(MovementConfig config) {
        double timeMultiplier = Math.min(config.slamJumpMaxMultiplier,
                config.slamJumpBaseMultiplier * (1.0 + slamCharge * SLAM_DAMAGE_PER_TICK));
        double fresh = timeMultiplier * Math.pow(config.slamWallJumpMultiplier, slamStorageStacks);
        if (slamCarriedDamageMultiplier <= 0.0) {
            return fresh;
        }
        double chained = Math.max(fresh, slamCarriedDamageMultiplier * SLAM_CARRY_RETENTION);
        if (slamDamageStorageCapMultiplier > 0.0 && slamStorageStacks == 0) {
            chained = Math.min(chained, slamDamageStorageCapMultiplier);
        }
        return chained;
    }

    /** Stores the height and damage multiplier of the slam jump just spent and clears the charge. */
    private static void recordSlamJump(double multiplier, double damageMultiplier) {
        slamCarriedMultiplier = multiplier;
        slamCarriedDamageMultiplier = damageMultiplier;
        if (slamStorageStacks > 0) {
            slamStorageCapMultiplier = multiplier;
            slamDamageStorageCapMultiplier = damageMultiplier;
        }
        slamCharge = 0;
        slamWindow = 0;
        slamStorageStacks = 0;
    }

    /** True when the player is at the water surface, not submerged deep under it. */
    private static boolean atWaterSurface(LocalPlayer player) {
        if (!player.isInWater()) {
            return false;
        }
        // Head under water is submerged: no skimming, so the slide sinks normally.
        if (player.level().getFluidState(BlockPos.containing(player.getEyePosition()))
                .is(FluidTags.WATER)) {
            return false;
        }
        BlockPos feet = player.blockPosition();
        FluidState fluid = player.level().getFluidState(feet);
        if (!fluid.is(FluidTags.WATER)) {
            // In a water column the feet block may be empty while the body is in water.
            feet = player.blockPosition().below();
            fluid = player.level().getFluidState(feet);
            if (!fluid.is(FluidTags.WATER)) {
                return false;
            }
        }
        double surface = feet.getY() + fluid.getHeight(player.level(), feet);
        return player.getY() >= surface - WATER_SURFACE_DEPTH;
    }

    /** True when a slide press just after a moving jump should be an airborne dive. */
    private static boolean canStartDive(LocalPlayer player, MovementConfig config) {
        if (ticksSinceAir > DIVE_WINDOW_TICKS) {
            return false;
        }
        double horizontal = player.getDeltaMovement().horizontalDistance();
        double walk = config.walkSpeedMultiplier * VANILLA_WALK_PER_TICK;
        return horizontal > Math.max(0.05, walk * 0.8);
    }

    /** Launches into an airborne dive: smaller slide pose, momentum kept, normal gravity. */
    private static void startDive(LocalPlayer player, MovementConfig config) {
        Vec3 velocity = player.getDeltaMovement();
        Vec3 flat = new Vec3(velocity.x, 0.0, velocity.z);
        slideDir = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : facing(player);
        slideSpeed = Math.min(SLIDE_MAX_SPEED, Math.max(flat.length(), config.slideSpeed));
        sliding = true;
        slideJumpBufferTicks = 0;
        dashMomentumTicks = 0;
        slideReleaseTicks = 0;
        player.setDeltaMovement(slideDir.x * slideSpeed, Math.min(velocity.y, 0.0),
                slideDir.z * slideSpeed);
        player.fallDistance = 0.0f;
    }

    /**
     * Spends the extra dash charge a long jump costs. Two charges ready are enough: the dash spends
     * one and the long jump the other, so only an empty meter turns the boost down.
     */
    private static boolean spendLongJump() {
        if (dashCharges <= 0) {
            return false;
        }
        dashCharges--;
        rechargeTimer = 0;
        return true;
    }

    /** Holds horizontal speed to the configured blocks a second, whatever produced it. */
    private static void clampSpeed(LocalPlayer player, MovementConfig config) {
        Vec3 velocity = player.getDeltaMovement();
        double cap = Math.max(0.0, config.speedCap) / 20.0;
        double horizontal = velocity.horizontalDistance();
        if (horizontal <= cap || horizontal < 1.0E-6) {
            return;
        }
        double scale = cap / horizontal;
        player.setDeltaMovement(velocity.x * scale, velocity.y, velocity.z * scale);
    }

    /** Jump velocity that clears the given height, using vanilla's jump as the scale. */
    private static double velocityForHeight(double height) {
        return VANILLA_JUMP * Math.sqrt(Math.max(0.0, height) / VANILLA_JUMP_HEIGHT);
    }

    private static void holdGravity(LocalPlayer player, boolean hold) {
        if (hold == gravityHeld && player.isNoGravity() == hold) {
            return;
        }
        gravityHeld = hold;
        player.setNoGravity(hold);
    }

    /**
     * A slam stops on the first mob it really comes down on, not just on the floor. The box
     * travelled through this tick is swept so a fast slam cannot pass straight through one.
     */
    private static boolean slamHitEntity(LocalPlayer player) {
        if (player.getDeltaMovement().y >= 0.0) {
            return false;
        }
        AABB current = player.getBoundingBox();
        AABB previous = current.move(player.xo - player.getX(), player.yo - player.getY(), player.zo - player.getZ());
        AABB sweep = current.minmax(previous).inflate(0.1);
        return !player.level().getEntitiesOfClass(
                LivingEntity.class,
                sweep,
                entity -> entity.isAlive() && !(entity instanceof Player)).isEmpty();
    }

    private static void startDash(Minecraft minecraft, LocalPlayer player, MovementConfig config, boolean onGround) {
        dashDir = dashDirection(player);
        dashTicks = config.dashDurationTicks;
        dashCharges--;
        rechargeTimer = 0;
        // Remember that this dash came from the floor so a following jump can long jump.
        dashMomentumTicks = onGround ? config.dashLongJumpWindowTicks : 0;
        player.setDeltaMovement(dashDir.x * config.dashSpeed, 0.0, dashDir.z * config.dashSpeed);
        holdGravity(player, true);
        player.fallDistance = 0.0f;
        sliding = false;
        slideJumpBufferTicks = 0;
        slideJumpedThisTick = false;
        slamming = false;
        slamPowerEligible = false;
        powerSlamTicks = 0;
        slideReleaseTicks = 0;
        slamJumpBufferTicks = 0;
        slamMobBounceTicks = 0;
        play(minecraft, player, ModSounds.DASH.get(), 1.0f);
        // Only send when the server actually knows the channel (singleplayer or a server
        // running this mod); otherwise the dash stays purely client side.
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null && Network.isRemotePresent(connection.getConnection())) {
            Network.sendToServer(new DashPayload(config.dashInvulnerabilityTicks));
        }
    }

    /** Plays the slide-end sound whenever a slide stops, however it stopped. */
    private static void updateSlideEndSound(Minecraft minecraft, LocalPlayer player) {
        if (wasSliding && !sliding) {
            play(minecraft, player, ModSounds.SLIDE_END.get(), 1.0f);
        }
        wasSliding = sliding;
    }

    private static void syncSlide(Minecraft minecraft, LocalPlayer player) {
        SlidePose.setSliding(player, sliding);
        if (sliding == sentSliding) {
            return;
        }
        sentSliding = sliding;
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null && Network.isRemotePresent(connection.getConnection())) {
            Network.sendToServer(new SlidePayload(sliding));
        }
    }

    private static void recharge(MovementConfig config, Minecraft minecraft, LocalPlayer player) {
        // A paused singleplayer game must not refill dashes or play refill sounds.
        if (minecraft.isPaused()) {
            return;
        }
        if (dashCharges >= config.maxDashes) {
            dashCharges = config.maxDashes;
            rechargeTimer = 0;
            return;
        }
        // A slide holds the meter where it is: nothing comes back while you are sliding.
        if (sliding) {
            return;
        }
        rechargeTimer++;
        if (rechargeTimer >= config.dashRechargeTicks) {
            rechargeTimer = 0;
            dashCharges++;
            // The refill sound plays at the moment a bar becomes full, never while it fills.
            // First bar: sound 1. Last bar: sound 3. Every bar in between: sound 2.
            play(minecraft, player, dashRefillSound(dashCharges, config.maxDashes), 1.0f);
        }
    }

    /** Which dash bar refill sound a charge count plays: 1 first, 3 last, 2 in between. */
    private static SoundEvent dashRefillSound(int filled, int maxDashes) {
        if (filled >= maxDashes) {
            return ModSounds.DASH_REFILL_3.get();
        }
        if (filled <= 1) {
            return ModSounds.DASH_REFILL_1.get();
        }
        return ModSounds.DASH_REFILL_2.get();
    }

    private static void playJump(Minecraft minecraft, LocalPlayer player, MovementConfig config) {
        SoundEvent sound = ModSounds.JUMP.get();
        if (config.robotJumpSound) {
            sound = config.jarmoJumpSound ? ModSounds.JARMO_JUMP.get() : ModSounds.ROBOT_JUMP.get();
        }
        play(minecraft, player, sound, 1.0f);
    }

    /**
     * The out-of-stamina cue, at most once a tick: a dash refused for an empty meter, a long jump
     * refused for a spare charge, or both from one input on the same tick, sound once.
     */
    private static void playOutOfDash(Minecraft minecraft, LocalPlayer player) {
        if (outOfDashCued) {
            return;
        }
        outOfDashCued = true;
        play(minecraft, player, ModSounds.OUT_OF_DASH.get(), 0.9f);
    }

    private static void play(Minecraft minecraft, LocalPlayer player, SoundEvent sound, float volume) {
        if (!MovementConfig.get().soundsEnabled) {
            return;
        }
        minecraft.getSoundManager().play(new SimpleSoundInstance(
                sound.getLocation(),
                SoundSource.PLAYERS,
                volume,
                1.0f,
                RandomSource.create(),
                false,
                0,
                SoundInstance.Attenuation.LINEAR,
                player.getX(),
                player.getY(),
                player.getZ(),
                false
        ));
    }

    /** Horizontal input direction, or the way the player faces when no keys are held. */
    private static Vec3 dashDirection(LocalPlayer player) {
        Vec3 input = movementInput(player);
        return input.lengthSqr() > 1.0E-4 ? input : facing(player);
    }

    private static Vec3 movementInput(LocalPlayer player) {
        float forward = player.input.forwardImpulse;
        float sideways = player.input.leftImpulse;
        if (Math.abs(forward) < 1.0E-4f && Math.abs(sideways) < 1.0E-4f) {
            return Vec3.ZERO;
        }
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double x = sideways * cos - forward * sin;
        double z = forward * cos + sideways * sin;
        return new Vec3(x, 0.0, z).normalize();
    }

    private static Vec3 facing(LocalPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw)).normalize();
    }

    private static boolean pressingIntoWall(LocalPlayer player, Direction wall) {
        Vec3 input = movementInput(player);
        if (input.lengthSqr() < 1.0E-4) {
            return false;
        }
        return input.dot(Vec3.atLowerCornerOf(wall.getNormal())) > 0.25;
    }

    private static Direction findWall(LocalPlayer player) {
        AABB box = player.getBoundingBox();
        AABB probe = new AABB(
                box.minX + 0.02,
                box.minY + 0.25,
                box.minZ + 0.02,
                box.maxX - 0.02,
                box.maxY - 0.35,
                box.maxZ - 0.02
        );
        if (probe.maxY <= probe.minY) {
            return null;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            AABB check = probe.move(dir.getStepX() * 0.08, 0.0, dir.getStepZ() * 0.08);
            if (player.level().getBlockCollisions(player, check).iterator().hasNext()) {
                return dir;
            }
        }
        return null;
    }

    private static void stopLoops(Minecraft minecraft) {
        if (slideLoop != null) {
            slideLoop.stop(minecraft);
        }
        if (wallSlideLoop != null) {
            wallSlideLoop.stop(minecraft);
        }
        if (slamLoop != null) {
            slamLoop.stop(minecraft);
        }
    }

    private static void reset(Minecraft minecraft) {
        dashTicks = 0;
        dashCharges = -1;
        fallSinceAirborne = 0.0;
        rechargeTimer = 0;
        dashDir = Vec3.ZERO;
        dashMomentumTicks = 0;
        sliding = false;
        wasSliding = false;
        slideDir = Vec3.ZERO;
        slideSpeed = 0.0;
        slideJumpBufferTicks = 0;
        slideJumpedThisTick = false;
        jumpWasDown = false;
        UltraMovementClient.clearJumpPress();
        sentSliding = false;
        wallJumps = 0;
        wallJumpCooldown = 0;
        slamming = false;
        slamCharge = 0;
        slamWindow = 0;
        slamStorageStacks = 0;
        slamCarriedMultiplier = 0.0;
        slamStorageCapMultiplier = 0.0;
        slamCarriedDamageMultiplier = 0.0;
        slamDamageStorageCapMultiplier = 0.0;
        slideSlamTicks = 0;
        slideSlamHeight = 0.0;
        wallPushTicks = 0;
        wallPushDir = Vec3.ZERO;
        gravityHeld = false;
        wasOnGround = false;
        outOfDashCued = false;
        sneakWasDown = false;
        waterJumpCooldown = 0;
        windBurstTicks = 0;
        slamJumpBufferTicks = 0;
        slamMobBounceTicks = 0;
        powerSlamTicks = 0;
        powerSlamCharge = 0;
        powerSlamDamageMultiplier = 0.0f;
        slamPowerEligible = false;
        ticksSinceAir = 0;
        slideReleaseTicks = 0;
        slideReleaseDir = Vec3.ZERO;
        slideReleaseSpeed = 0.0;
        stopLoops(minecraft);
    }
}
