package com.frieren.magic.spell;

/** Shared by the continuous beam renderer and server simulation. Distances start at the seal. */
public final class BeamTiming {
    private BeamTiming() {}

    public static double length(double limit, double elapsedSeconds, double chargeSeconds, double speed) {
        if (limit <= 0 || elapsedSeconds < chargeSeconds) return 0;
        return Math.min(limit, Math.max(0.5, (elapsedSeconds - chargeSeconds) * speed));
    }
}
