package com.nethermaysquake.client;

import java.util.HashMap;
import java.util.Map;

import com.nethermaysquake.net.EthanMusicPayload;
import com.offhandparry.OffhandParry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Plays and stops the bosses' custom intro and fight songs without distance falloff. */
public final class EthanMusicClient {
    private static final Map<String, SoundInstance> PLAYING = new HashMap<>();

    private EthanMusicClient() {
    }

    public static void handle(EthanMusicPayload payload) {
        boolean pheely = payload.pheely();
        boolean intro = payload.intro();
        String key = (pheely ? "pheely" : "ethan") + (intro ? "-intro" : "-fight");
        if (!payload.play()) {
            stop(key);
            return;
        }
        stop(key);
        SoundEvent sound = pheely
                ? (intro ? OffhandParry.PHEELY_PRIME_INTRO.get() : OffhandParry.PHEELY_PRIME_FIGHT.get())
                : (intro ? OffhandParry.ETHAN_PRIME_INTRO.get() : OffhandParry.ETHAN_PRIME_FIGHT.get());
        SimpleSoundInstance instance = new SimpleSoundInstance(sound.getLocation(),
                SoundSource.AMBIENT, 0.85F, 1.0F, RandomSource.create(), false, 0,
                SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
        Minecraft.getInstance().getSoundManager().play(instance);
        PLAYING.put(key, instance);
        if (intro) {
            // The spoken intro track is mixed to the song's length, so both start together.
            SoundEvent vocals = pheely ? OffhandParry.PHEELY_PRIME_INTRO_VOCALS.get()
                    : OffhandParry.ETHAN_PRIME_INTRO_VOCALS.get();
            SimpleSoundInstance vocalInstance = new SimpleSoundInstance(vocals.getLocation(),
                    SoundSource.AMBIENT, 0.85F, 1.0F, RandomSource.create(), false, 0,
                    SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
            Minecraft.getInstance().getSoundManager().play(vocalInstance);
            PLAYING.put(key + "-vocals", vocalInstance);
        }
    }

    private static void stop(String key) {
        SoundInstance instance = PLAYING.remove(key);
        if (instance != null) {
            Minecraft.getInstance().getSoundManager().stop(instance);
        }
        SoundInstance vocals = PLAYING.remove(key + "-vocals");
        if (vocals != null) {
            Minecraft.getInstance().getSoundManager().stop(vocals);
        }
    }
}
