package com.frieren.magic.client.renderer;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CastTimelineTest {
    @Test
    void refreshKeepsAgeAndVariantChangeOnlyRestartsOneCaster() {
        var clock = new CastTimeline();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        clock.refresh(a, true);
        clock.refresh(b, true);
        for (int i = 0; i < 8; i++) clock.advance();
        clock.refresh(a, true);
        clock.refresh(b, false);
        assertEquals(0, clock.age(a));
        assertEquals(8, clock.age(b));
        clock.remove(a);
        assertFalse(clock.expired(b));
        assertTrue(clock.expired(a));
    }

    @Test
    void expiresMissingStopAndClearsOnUnload() {
        var clock = new CastTimeline();
        var id = UUID.randomUUID();
        clock.refresh(id, true);
        for (int i = 0; i < 32; i++) clock.advance();
        assertFalse(clock.expired(id));
        clock.advance();
        assertTrue(clock.expired(id));
        clock.refresh(id, true);
        assertEquals(0, clock.age(id));
        clock.clear();
        assertTrue(clock.expired(id));
    }
}
