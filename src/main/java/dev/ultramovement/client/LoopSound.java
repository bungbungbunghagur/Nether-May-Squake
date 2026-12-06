package dev.ultramovement.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** A looping sound attached to the local player, started and stopped on demand. */
public final class LoopSound {
    private final SoundEvent sound;
    private final float volume;
    private final float pitch;
    private SoundInstance instance;

    public LoopSound(SoundEvent sound, float volume) {
        this(sound, volume, 1.0f);
    }

    public LoopSound(SoundEvent sound, float volume, float pitch) {
        this.sound = sound;
        this.volume = volume;
        this.pitch = pitch;
    }

    public void update(Minecraft minecraft, boolean active) {
        if (active) {
            if (instance == null) {
                instance = new SimpleSoundInstance(
                        sound.getLocation(),
                        SoundSource.PLAYERS,
                        volume,
                        pitch,
                        RandomSource.create(),
                        true,
                        0,
                        SoundInstance.Attenuation.NONE,
                        0.0,
                        0.0,
                        0.0,
                        true
                );
                minecraft.getSoundManager().play(instance);
            }
        } else {
            stop(minecraft);
        }
    }

    public void stop(Minecraft minecraft) {
        if (instance != null) {
            minecraft.getSoundManager().stop(instance);
            instance = null;
        }
        // A looping instance can outlive the reference it was stopped through: stopping by
        // location and source as well makes sure a loop cannot keep playing after its state
        // has ended.
        minecraft.getSoundManager().stop(sound.getLocation(), SoundSource.PLAYERS);
    }
}
