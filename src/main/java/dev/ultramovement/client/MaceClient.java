package dev.ultramovement.client;

import dev.ultramovement.movement.ClientMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client side of the mace wind burst: a short hit-stop when the mace connects, then a wind burst
 * that throws the player the way the camera is aimed. Mouse look keeps working while the client
 * ticks are frozen, so the turn during the freeze decides where the burst goes.
 */
public final class MaceClient {
    /** Hit-stop length in milliseconds. */
    private static final long FREEZE_MILLIS = 500L;
    /** Launch speed of the wind burst, in blocks per tick. */
    private static final double WIND_BURST_SPEED = 1.35D;

    private static long freezeUntil;
    private static boolean burstPending;
    private static Vec3 burstPoint = Vec3.ZERO;

    private MaceClient() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(MaceClient::onClientTick);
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
        ClientMovement.onMaceHit();
    }

    private static void onClientTick(ClientTickEvent.Post event) {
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
        ClientMovement.startWindBurst(player, look.normalize().scale(WIND_BURST_SPEED));

        if (minecraft.level != null) {
            Vec3 at = burstPoint;
            for (int i = 0; i < 18; i++) {
                double spread = 0.7D;
                minecraft.level.addParticle(ParticleTypes.GUST,
                        at.x + (player.getRandom().nextDouble() - 0.5D) * spread,
                        at.y + (player.getRandom().nextDouble() - 0.5D) * spread,
                        at.z + (player.getRandom().nextDouble() - 0.5D) * spread,
                        0.0D, 0.0D, 0.0D);
            }
            minecraft.level.addParticle(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 0.0D, 0.0D, 0.0D);
            minecraft.level.playLocalSound(player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 1.0F, false);
            minecraft.level.playLocalSound(at.x, at.y, at.z,
                    SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9F, 1.1F, false);
        }
    }

    public static void reset() {
        freezeUntil = 0L;
        burstPending = false;
        burstPoint = Vec3.ZERO;
    }
}
