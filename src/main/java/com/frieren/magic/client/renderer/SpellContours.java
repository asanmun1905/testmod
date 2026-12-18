package com.frieren.magic.client.renderer;

/** Cross sections in the caster's local plane. No camera dependence. */
final class SpellContours {
    private SpellContours() {}

    static double smooth(double t) {
        double x = Math.clamp(t, 0, 1);
        return x*x*(3-2*x);
    }

    static boolean inside(net.minecraft.world.phys.Vec3 offset, net.minecraft.world.phys.Vec3 axis,
                          double length, double radius, double shieldClearance) {
        double d = offset.dot(axis);
        return d >= 0 && d <= length && shieldClearance > .025 && offset.cross(axis).lengthSqr() < radius*radius;
    }

    static double bell(double distance, double radius, double cylinderRatio) {
        double throat = smooth(distance / Math.max(1, radius * 1.65));
        return 1 - (1 - cylinderRatio) * throat;
    }

    static double contact(double radius, double remaining, double hitRadius) {
        double t = smooth(remaining / Math.max(1, hitRadius * 1.6));
        return hitRadius * (1 - t) + radius * t;
    }

    record Strip(double x, double y, double dx, double dy, double length) {}
    static final int PLUMES = 15;
    static final int STEPS = 44;

    static Strip flame(int i, double u, double length, double focus, double slope,
                       double time, double hz, double pulse) {
        double phase = i * 2.399963;
        double clock = time * hz * Math.PI * 2;
        double d = u * length * (i < 5 ? 1 : .84 + .15 * Math.sin(phase + clock * .096));
        double r = focus + slope * d;
        double flow = d * .66 - clock * .37 + phase;
        double curl = Math.sin(flow + .62 * Math.sin(flow * .54 + phase));
        double angle = phase + .44 * curl + .16 * Math.sin(flow * 1.8);
        double offset = r * (i < 5 ? .055 : .69) * (1 + pulse * curl + (i < 5 ? 0 : .27 * Math.sin(phase + flow * .44)));
        double width = r * (i < 5 ? .98 : .50) * (1 + (i < 5 ? .09 : .33) * Math.cos(flow * 1.4))
                * (1 - smooth((u - .64) / .36));
        double roll = i < 5 ? i * Math.PI / 5 + .09 * curl : angle + .65 * Math.cos(flow * .71);
        return new Strip(Math.cos(angle)*offset, Math.sin(angle)*offset + r * (i < 5 ? .04 : .27) * u,
                -Math.sin(roll)*width, Math.cos(roll)*width, d);
    }
}
