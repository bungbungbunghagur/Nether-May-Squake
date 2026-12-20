package com.nethermaysquake.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.nethermaysquake.net.EthanAnimPayload;

/** Client-side short attack animation timers for Ethan Prime's humanoid model. */
public final class EthanAnimClient {
    private static final Map<Integer, Playing> PLAYING = new ConcurrentHashMap<>();

    private EthanAnimClient() {
    }

    public static void play(EthanAnimPayload payload) {
        long now = System.currentTimeMillis();
        if (payload.anim() <= 0) {
            PLAYING.remove(payload.entityId());
            return;
        }
        long duration = Math.max(1, payload.durationTicks()) * 50L;
        PLAYING.put(payload.entityId(), new Playing(payload.anim(), now, now + duration));
    }

    public static int animFor(int entityId) {
        Playing playing = current(entityId);
        return playing == null ? 0 : playing.anim();
    }

    public static float progressFor(int entityId) {
        Playing playing = current(entityId);
        if (playing == null) {
            return 0.0F;
        }
        long span = playing.end() - playing.start();
        if (span <= 0L) {
            return 1.0F;
        }
        float progress = (System.currentTimeMillis() - playing.start()) / (float) span;
        return Math.max(0.0F, Math.min(1.0F, progress));
    }

    private static Playing current(int entityId) {
        Playing playing = PLAYING.get(entityId);
        if (playing == null) {
            return null;
        }
        if (System.currentTimeMillis() >= playing.end()) {
            PLAYING.remove(entityId, playing);
            return null;
        }
        return playing;
    }

    private record Playing(int anim, long start, long end) {
    }
}
