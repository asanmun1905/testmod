package com.frieren.magic.client.renderer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Client ticks stop during pause. Repeated server updates refresh the same cast. */
final class CastTimeline {
    private record Cast(long start, long refreshed) {}
    private final Map<UUID, Cast> casts = new HashMap<>();
    private long tick;

    void refresh(UUID id, boolean changed) {
        Cast previous = casts.get(id);
        casts.put(id, new Cast(changed || previous == null ? tick : previous.start, tick));
    }

    void advance() { tick++; }
    void remove(UUID id) { casts.remove(id); }
    void clear() { casts.clear(); }

    boolean expired(UUID id) {
        Cast cast = casts.get(id);
        // Server refreshes every eight ticks. Allow three missed updates.
        return cast == null || tick - cast.refreshed > 32;
    }

    int age(UUID id) {
        Cast cast = casts.get(id);
        return cast == null ? 0 : (int) (tick - cast.start);
    }
}
