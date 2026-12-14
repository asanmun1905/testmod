package com.frieren.magic;

import com.frieren.magic.spell.BeamTiming;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BeamTimingTest {
    @Test
    void chargeAndTravelFollowTheSameClock() {
        assertEquals(0, BeamTiming.length(60, 0.25, 0.30, 60));
        assertEquals(0.5, BeamTiming.length(60, 0.30, 0.30, 60));
        assertEquals(5.7, BeamTiming.length(60, 0.35, 0.30, 60), 1e-6);
        assertEquals(12, BeamTiming.length(60, 0.50, 0.30, 60), 1e-6);
        assertEquals(60, BeamTiming.length(60, 2, 0.30, 60));
    }

    @Test
    void wallLimitsGrowthEvenInTheFirstFrame() {
        assertEquals(0, BeamTiming.length(0, 1, 0, 100));
        assertEquals(0.1, BeamTiming.length(0.1, 0, 0, 100));
        assertEquals(3.2, BeamTiming.length(3.2, 1, 0, 100));
    }
}
