package com.frieren.magic.client;

import net.minecraft.world.phys.Vec3;

/** All offsets are relative to the caster's eyes. Never change the player's aim. */
public final class LargeCamera {
    private LargeCamera() {}

    public record Shot(Vec3 offset, Vec3 focus) {}

    public static Shot frame(Vec3 forward, double yaw, double radius, double verticalFov, double aspect) {
        double angle = Math.toRadians(yaw);
        Vec3 right = new Vec3(-Math.cos(angle), 0, -Math.sin(angle));
        double scale = Math.max(1, radius / 7.58);
        double fit = Math.max(1, .70 / Math.tan(Math.toRadians(verticalFov * .5)))
                * Math.max(1, 1.6 / Math.max(.5, aspect));
        Vec3 offset = right.scale(16.5 * fit * scale).subtract(forward.scale(2.9 * scale))
                .add(0, 1.45 * scale, 0);
        return new Shot(offset, forward.scale(12 * scale));
    }

    public static double ease(double t) {
        t = Math.clamp(t, 0., 1.);
        return t*t*(3 - 2*t);
    }

    public static double clearance(double distance) {
        return ease((distance - 2) / 5);
    }
}
