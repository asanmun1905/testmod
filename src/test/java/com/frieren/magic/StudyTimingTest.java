package com.frieren.magic;

import com.frieren.magic.mana.StudyTiming;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StudyTimingTest {
    @Test void noBookmarkPreservesBaseTime() {
        assertEquals(1200, StudyTiming.duration(1200, false));
    }
    @Test void discountRoundsUpAndNeverSkipsStudy() {
        assertEquals(900, StudyTiming.duration(1200, true));
        assertEquals(113, StudyTiming.duration(150, true));
        assertEquals(1, StudyTiming.duration(0, true));
    }
    @Test void remainingTimeRoundsUpUntilCompletion() {
        assertEquals(45, StudyTiming.remainingSeconds(900, 0));
        assertEquals(1, StudyTiming.remainingSeconds(900, 99));
        assertEquals(0, StudyTiming.remainingSeconds(900, 100));
    }
}
