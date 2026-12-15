package com.frieren.magic.client.renderer;

/** Cross sections in the caster's local plane. No camera dependence. */
final class SpellContours {
    private SpellContours() {}

    static double smooth(double t) {
        double x = Math.clamp(t, 0, 1);
        return x*x*(3-2*x);
    }

    static double bell(double distance, double radius, double cylinderRatio) {
        double throat = smooth(distance / Math.max(1, radius * 1.65));
        return 1 - (1 - cylinderRatio) * throat;
    }

    static double contact(double radius, double remaining, double bellRadius) {
        double t = smooth(remaining / Math.max(1, bellRadius * 1.18));
        return Math.min(radius, 1.82) * (1 - t) + radius * t;
    }

    record Strip(double x, double y, double dx, double dy, double length) {}
    static final int PLUMES = 11;
    static final int STEPS = 44;

    static Strip flame(int i, double u, double length, double focus, double slope,
                       double time, double hz, double pulse) {
        double phase = i * 2.399963;
        double clock = time * hz * Math.PI * 2;
        double d = u * length * (i == 0 ? 1 : .83 + .16 * Math.sin(phase + clock * .23));
        double r = focus + slope * d;
        double flow = d * .92 - clock * .61 + phase;
        double curl = Math.sin(flow + .62 * Math.sin(flow * .54 + phase));
        double angle = phase + .44 * curl + .16 * Math.sin(flow * 1.8);
        double offset = r * (i < 3 ? .17 : .74) * (1 + pulse * curl);
        double width = r * (i < 3 ? .65 : .41) * (1 + .32 * Math.cos(flow * 1.4))
                * (1 - smooth((u - .64) / .36));
        double roll = angle + .65 * Math.cos(flow * .71);
        return new Strip(Math.cos(angle)*offset, Math.sin(angle)*offset + r * .19 * u,
                -Math.sin(roll)*width, Math.cos(roll)*width, d);
    }
}
