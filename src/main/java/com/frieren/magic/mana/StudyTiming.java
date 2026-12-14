package com.frieren.magic.mana;

public final class StudyTiming {
    private StudyTiming() {}

    public static int duration(int ticks, boolean bookmark) {
        int base = Math.max(1, ticks);
        return bookmark ? base - base / 4 : base;
    }

    public static int remainingSeconds(int ticks, int percent) {
        return (int) Math.ceil(ticks * (100.0 - Math.clamp(percent, 0, 100)) / 2000.0);
    }
}
