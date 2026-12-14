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
    void noInstantBeamOrOvershoot() {
        for (double speed : new double[]{BeamTiming.SINGLE, BeamTiming.LIGHTNING, BeamTiming.FIRE}) {
            assertEquals(0, BeamTiming.front(64, 0, speed));
            assertEquals(speed * .5, BeamTiming.front(64, .5, speed));
            assertEquals(.5, BeamTiming.front(1.5, 1, speed));
            assertEquals(1.5, BeamTiming.front(1.5, 3, speed));
            assertEquals(64, BeamTiming.front(64, 100, speed));
        }
    }

    @Test
    void wallLimitsGrowthEvenInTheFirstFrame() {
        assertEquals(0, BeamTiming.length(0, 1, 0, 100));
        assertEquals(0.1, BeamTiming.length(0.1, 0, 0, 100));
        assertEquals(3.2, BeamTiming.length(3.2, 1, 0, 100));
    }
}
