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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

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
    /** Upward speed of every skip a slide takes off the water surface. */
    private static final double WATER_BOUNCE = 0.32;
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
    /** Fastest a slam-fed slide may go, in blocks per tick. */
    private static final double SLAM_SLIDE_MAX = 4.0;
    /** A fall shorter than this is a step, not a landing worth a sound. */
    private static final double LANDING_SOUND_FALL = 0.35;
    /** How fast the strafe keys nudge a slide sideways, in blocks per tick. */
    private static final double SLIDE_STRAFE_SPEED = 0.12;
    /** How fast the player can drift while slamming, in blocks per tick. */
    private static final double SLAM_AIR_SPEED = 0.10;
    /** A slide starts when the ground is this close below the feet (half a block). */
    private static final double SLIDE_GROUND_REACH = 0.5;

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
    private static Vec3 slideDir = Vec3.ZERO;
    private static double slideSpeed;
    private static boolean sentSliding;

    private static int wallJumps;
    private static int wallJumpCooldown;

    private static boolean slamming;
    private static int slamCharge;
    private static int slamWindow;
    /** A slam landed with crouch still held; sliding again needs a fresh press. */
    private static boolean slideNeedsRepress;
    /** True while the dash is holding gravity off, so nothing else can leave it off. */
    private static boolean gravityHeld;
    /** Wall jumps taken during the current slam, each one worth a storage multiplier. */
    private static int slamStorageStacks;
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
        recharge(config);

        if (wallJumpCooldown > 0) {
            wallJumpCooldown--;
        }
        if (slamWindow > 0) {
            slamWindow--;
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
        if (wallPushTicks > 0) {
            wallPushTicks--;
        }
        if (windBurstTicks > 0) {
            windBurstTicks--;
        }
        wallJumpedThisTick = false;

        boolean onGround = player.onGround();
        boolean sneaking = player.input.shiftKeyDown;
        boolean slamPressed = sneaking && !sneakWasDown;
        boolean jumpPressed = minecraft.options.keyJump.consumeClick();
        boolean canMove = !player.getAbilities().flying && !player.isSpectator() && !player.isDeadOrDying();

        if (onGround) {
            wallJumps = 0;
        }

        // Landing
        if (onGround && !wasOnGround) {
            if (!slamming && slamCharge > 0) {
                slamWindow = config.slamJumpWindowTicks;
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
        // Only drop stored slam height once it is really spent: a slam that lands in this
        // very tick still has to bank its charge and hit for it.
        if (onGround && !slamming && !slamJumpReady() && slamCharge > 0) {
            slamCharge = 0;
        }
        // Landing a slam with crouch still held must not roll into a slide on the held key:
        // the slide needs a fresh press, which can be the very next one after touching down.
        if (!sneaking) {
            slideNeedsRepress = false;
        }

        if (!canMove) {
            sliding = false;
            dashTicks = 0;
            holdGravity(player, false);
            syncSlide(minecraft, player);
            stopLoops(minecraft);
            wasOnGround = onGround;
            sneakWasDown = sneaking;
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
        } else {
            Direction wall = findWall(player);

            // Slam: pressing crouch in the air starts it and it stays on until you land.
            // The downward force is applied once, on that press. Nothing keeps pushing you
            // down afterwards, so a wall jump during a slam keeps the height it gives you
            // while the slam state carries on and keeps banking charge.
            if (config.slamEnabled && !onGround && slamPressed && !sliding && !slamming) {
                slamming = true;
                slamStorageStacks = 0;
                // A slam drops all horizontal speed at once; only the slow air drift below remains.
                player.setDeltaMovement(0.0, -config.slamSpeed, 0.0);
                player.fallDistance = 0.0f;
            }
            if (slamming) {
                boolean landedOnMob = !onGround && slamHitEntity(player);
                if (onGround || landedOnMob) {
                    // The slam ends the instant it hits the ground or lands on a mob: the
                    // dive is dropped, no downward force is left over, and the impact hits
                    // what is around it.
                    slamming = false;
                    slamWindow = config.slamJumpWindowTicks;
                    slideNeedsRepress = sneaking;
                    player.setDeltaMovement(player.getDeltaMovement().x, 0.0, player.getDeltaMovement().z);
                    player.fallDistance = 0.0f;
                    slamLoop.stop(minecraft);
                    play(minecraft, player, ModSounds.SLAM_LAND.get(), 1.0f);
                    sendSlamImpact(minecraft, player);
                } else {
                    player.fallDistance = 0.0f;
                    if (slamCharge < config.slamChargeMaxTicks) {
                        slamCharge++;
                    }
                }
            }

            // Water is air with less gravity now, so the plain jump has to work in it too.
            // Vanilla cannot do it here: its ground jump and its swim are both inside the
            // isAffectedByFluids branch, which water turns off. This applies in the air and on
            // the bottom alike, otherwise a deep pool would be a trap.
            if (config.removeWaterPhysics && jumpPressed && !sliding && !slamming
                    && player.isInWater() && waterJumpCooldown <= 0) {
                player.setDeltaMovement(player.getDeltaMovement().x,
                        Math.max(player.getDeltaMovement().y, VANILLA_JUMP) * config.jumpBoost,
                        player.getDeltaMovement().z);
                player.fallDistance = 0.0f;
                waterJumpCooldown = WATER_JUMP_COOLDOWN_TICKS;
                playJump(minecraft, player, config);
            }

            // Slide
            if (sliding) {
                if (!sneaking || player.horizontalCollision || !config.slideEnabled) {
                    sliding = false;
                } else if (jumpPressed && (onGround || player.getDeltaMovement().y > 0.02)) {
                    double upward = Math.max(player.getDeltaMovement().y, VANILLA_JUMP);
                    player.setDeltaMovement(slideDir.x * slideSpeed * config.slideJumpBoost, upward,
                            slideDir.z * slideSpeed * config.slideJumpBoost);
                    player.fallDistance = 0.0f;
                    sliding = false;
                    // The slide is over for good: crouch has to come back up before another slide.
                    slideNeedsRepress = true;
                } else {
                    // A slide is not tied to the ground: off a ledge it keeps its speed and
                    // carries on through the air. Over water it skips off the surface instead
                    // of sinking, one bounce per dip.
                    double vertical = player.getDeltaMovement().y;
                    boolean bounce = config.slideBouncesOnWater && player.isInWater() && vertical < 0.02;
                    Vec3 lateral = slideStrafe(player);
                    player.setDeltaMovement(slideDir.x * slideSpeed + lateral.x,
                            bounce ? WATER_BOUNCE : vertical,
                            slideDir.z * slideSpeed + lateral.z);
                    if (onGround || bounce) {
                        player.fallDistance = 0.0f;
                    }
                }
            } else if (withinSlideGroundReach(player) && sneaking && !slideNeedsRepress && !slamming
                    && config.slideEnabled) {
                // Slides start from a standstill too: with no movement keys held you slide
                // the way you are facing. A slide straight after a slam needs a fresh press,
                // never the crouch that slammed, but it may be pressed the moment you land and
                // that is what keeps the slam's speed.
                Vec3 input = movementInput(player);
                slideDir = input.lengthSqr() > 1.0E-4 ? input : facing(player);
                slideSpeed = Math.max(player.getDeltaMovement().horizontalDistance(), config.slideSpeed);
                // A slam that feeds a slide spends its multiplier on the slide's speed instead
                // of the next jump's height. Both live out the rest of the slam window, so a jump
                // pressed after the slide still takes the height, and 0.9 seconds after landing
                // the multiplier is gone either way.
                if (slamJumpReady()) {
                    double multiplier = slamMultiplier(config);
                    double slammed = config.slideSpeed * (1.0 + (multiplier - 1.0) * SLAM_SLIDE_SCALE);
                    slideSpeed = Math.max(slideSpeed, Math.min(slammed, SLAM_SLIDE_MAX));
                    slideSlamHeight = config.slamJumpHeight * multiplier;
                    slideSlamTicks = slamWindow;
                    slamCharge = 0;
                    slamWindow = 0;
                    slamStorageStacks = 0;
                }
                sliding = true;
                player.setDeltaMovement(slideDir.x * slideSpeed, player.getDeltaMovement().y, slideDir.z * slideSpeed);
                player.fallDistance = 0.0f;
            }

            // A jump that has just left the floor is a ground jump, even with a wall at your
            // shoulder; turning it into a wall jump would replace the jump you asked for.
            boolean jumpedFromGround = wasOnGround && !onGround && player.getDeltaMovement().y > 0.02;

            // Wall jump
            if (wall != null && !onGround && jumpPressed && !jumpedFromGround
                    && config.wallJumpEnabled && wallJumpCooldown <= 0) {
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
        if (!wallJumpedThisTick && wasOnGround && player.getDeltaMovement().y > 0.02) {
            applyJump(minecraft, player, config);
        }

        if (!dashingThisTick) {
            // Gravity is only ever off for a dash, so it can never be left off by anything else.
            holdGravity(player, false);
            applyMovementControl(player, config, onGround);
        }

        // Off by default; when it is on it is the last word on your own horizontal speed.
        if (config.speedCapEnabled) {
            clampSpeed(player, config);
        }

        // The slide hitbox has to be shared with the server, otherwise it pushes the player
        // back out of the gap the client just slid into.
        syncSlide(minecraft, player);

        wasOnGround = onGround;
        sneakWasDown = sneaking;
    }

    private static void applyJump(Minecraft minecraft, LocalPlayer player, MovementConfig config) {
        double vx = player.getDeltaMovement().x;
        double vz = player.getDeltaMovement().z;
        double vy = Math.max(player.getDeltaMovement().y, VANILLA_JUMP) * config.jumpBoost;

        if (slamJumpReady()) {
            vy = Math.max(vy, velocityForHeight(config.slamJumpHeight * slamMultiplier(config)));
            slamCharge = 0;
            slamWindow = 0;
            slamStorageStacks = 0;
        }

        // Jumping right after a slam-fed slide still takes the height the slide was carrying.
        if (slideSlamTicks > 0) {
            vy = Math.max(vy, velocityForHeight(slideSlamHeight));
            slideSlamTicks = 0;
            slideSlamHeight = 0.0;
        }

        Vec3 momentum = new Vec3(vx, 0.0, vz);
        // Jumping a moment after the dash ended is still a long jump, on the same terms: a
        // second charge spent, or no boost when the dash had already emptied the meter.
        if (dashMomentumTicks > 0 && momentum.lengthSqr() > 1.0E-4
                && momentum.normalize().dot(dashDir) > 0.5) {
            if (spendLongJump()) {
                // Still carrying the dash: keep it going instead of letting ground friction eat it.
                vx = dashDir.x * config.dashSpeed * config.dashLongJumpBoost;
                vz = dashDir.z * config.dashSpeed * config.dashLongJumpBoost;
                dashTicks = 0;
                holdGravity(player, false);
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
        BlockPos pos = player.getBlockPosBelowThatAffectsMyMovement();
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
        player.setDeltaMovement(velocity);
        player.hasImpulse = true;
        player.fallDistance = 0.0f;
        windBurstTicks = 4;
    }

    private static void sendSlamImpact(Minecraft minecraft, LocalPlayer player) {
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null || !connection.hasChannel(SlamImpactPayload.TYPE)) {
            return;
        }
        PacketDistributor.sendToServer(new SlamImpactPayload(slamCharge));
    }

    /**
     * The slam jump's multiplier: its base, plus everything the slam charged, with every wall jump
     * taken during the slam stacking the storage multiplier on top.
     */
    private static double slamMultiplier(MovementConfig config) {
        double multiplier = Math.min(config.slamJumpMaxMultiplier,
                config.slamJumpBaseMultiplier + slamCharge * config.slamJumpPerTick);
        return multiplier * Math.pow(config.slamWallJumpMultiplier, slamStorageStacks);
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
        slamming = false;
        play(minecraft, player, ModSounds.DASH.get(), 1.0f);
        // Only send when the server actually knows the channel (singleplayer or a server
        // running this mod); otherwise the dash stays purely client side.
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null && connection.hasChannel(DashPayload.TYPE)) {
            PacketDistributor.sendToServer(new DashPayload(config.dashInvulnerabilityTicks));
        }
    }

    private static void syncSlide(Minecraft minecraft, LocalPlayer player) {
        SlidePose.setSliding(player, sliding);
        if (sliding == sentSliding) {
            return;
        }
        sentSliding = sliding;
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null && connection.hasChannel(SlidePayload.TYPE)) {
            PacketDistributor.sendToServer(new SlidePayload(sliding));
        }
    }

    private static void recharge(MovementConfig config) {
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
        }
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
        slideDir = Vec3.ZERO;
        slideSpeed = 0.0;
        sentSliding = false;
        wallJumps = 0;
        wallJumpCooldown = 0;
        slamming = false;
        slamCharge = 0;
        slamWindow = 0;
        slamStorageStacks = 0;
        slideNeedsRepress = false;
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
        stopLoops(minecraft);
    }
}
