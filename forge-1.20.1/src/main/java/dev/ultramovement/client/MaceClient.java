package dev.ultramovement.client;

import com.nethermaysquake.compat.SoundCompat;

import com.offhandparry.client.OffhandParryClient;
import dev.ultramovement.movement.ClientMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * Client side of the mace wind burst: a short hit-stop when the mace connects, then a wind burst
 * that throws the player the way the camera is aimed. Mouse look keeps working while the client
 * ticks are frozen, so the turn during the freeze decides where the burst goes.
 */
public final class MaceClient {
    /** Hit-stop length in milliseconds. */
    private static final long FREEZE_MILLIS = 500L;
    /** Base launch speed of the wind burst, in blocks per tick. */
    private static final double WIND_BURST_SPEED = 1.35D;
    /** Extra launch speed for every block per tick the player was moving when the mace hit. */
    private static final double WIND_BURST_SPEED_BONUS = 1.0D;
    /** Minimum upward speed, so a level or downward aim still launches the player off the ground. */
    private static final double MIN_UPWARD_SPEED = 0.5D;

    private static long freezeUntil;
    private static boolean burstPending;
    private static Vec3 burstPoint = Vec3.ZERO;
    /** Player speed at the moment of the mace hit, so faster hits launch harder after the freeze. */
    private static double burstPlayerSpeed;

    private MaceClient() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(MaceClient::onClientTick);
    }

    /** True while the mace hit-stop is holding the client ticks. */
    public static boolean isFreezeFrameActive() {
        return System.currentTimeMillis() < freezeUntil;
    }

    public static void onMaceHit(double x, double y, double z) {
        long now = System.currentTimeMillis();
        freezeUntil = now + FREEZE_MILLIS;
        burstPending = true;
        burstPoint = new Vec3(x, y, z);
        LocalPlayer player = Minecraft.getInstance().player;
        burstPlayerSpeed = player == null ? 0.0D : player.getDeltaMovement().length();
        OffhandParryClient.onMaceHitFlash();
        ClientMovement.onMaceHit();
    }

    private static void onClientTick(ClientTickEvent event) {
		if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
			return;
		}
        if (!burstPending || System.currentTimeMillis() < freezeUntil) {
            return;
        }

        burstPending = false;

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;

        if (player == null) {
            return;
        }

        // The camera is read now, after the freeze, so a turn during the freeze aims the burst.
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6D) {
            look = player.getViewVector(1.0F);
        }
        // Launch backward, away from where the player is facing. Moving faster at the hit
        // makes the burst stronger.
        double launchSpeed = WIND_BURST_SPEED + burstPlayerSpeed * WIND_BURST_SPEED_BONUS;
        Vec3 burst = look.normalize().scale(-launchSpeed);
        if (burst.y < MIN_UPWARD_SPEED) {
            burst = new Vec3(burst.x, MIN_UPWARD_SPEED, burst.z);
        }
        ClientMovement.startWindBurst(player, burst);

        if (minecraft.level != null) {
            Vec3 at = burstPoint;
            for (int i = 0; i < 18; i++) {
                double spread = 0.7D;
                minecraft.level.addParticle(ParticleTypes.CLOUD,
                        at.x + (player.getRandom().nextDouble() - 0.5D) * spread,
                        at.y + (player.getRandom().nextDouble() - 0.5D) * spread,
                        at.z + (player.getRandom().nextDouble() - 0.5D) * spread,
                        0.0D, 0.0D, 0.0D);
            }
            minecraft.level.addParticle(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 0.0D, 0.0D, 0.0D);
            minecraft.level.playLocalSound(player.getX(), player.getY(), player.getZ(),
                    SoundCompat.WIND_CHARGE_BURST, SoundSource.PLAYERS, 1.0F, 1.0F, false);
            minecraft.level.playLocalSound(at.x, at.y, at.z,
                    SoundCompat.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.9F, 1.1F, false);
        }
    }

    public static void reset() {
        freezeUntil = 0L;
        burstPending = false;
        burstPoint = Vec3.ZERO;
        burstPlayerSpeed = 0.0D;
    }
}
