package com.frieren.magic.spell;

/** Shared by the continuous beam renderer and server simulation. Distances start at the seal. */
public final class BeamTiming {
    private BeamTiming() {}

    public static double length(double limit, double elapsedSeconds, double chargeSeconds, double speed) {
        if (limit <= 0 || elapsedSeconds < chargeSeconds) return 0;
        // Accelerate the first four ticks, then rejoin the configured speed and distance.
        double t = elapsedSeconds - chargeSeconds;
        double pulse = Math.max(0, 1 - t / .2);
        return Math.min(limit, Math.max(.5, t * speed * (1 + 1.6 * pulse * pulse)));
    }
}
