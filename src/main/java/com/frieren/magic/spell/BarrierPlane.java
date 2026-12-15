package com.frieren.magic.spell;

import com.frieren.magic.entity.SpellCasterDummyEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Flat topped, odd-column honeycomb shared by collision, particles and rendering. */
public record BarrierPlane(Vec3 center, Vec3 normal, Vec3 right, Vec3 up, float integrity, long broken) {
    public BarrierPlane(Vec3 center, Vec3 normal, Vec3 right, Vec3 up, float integrity) {
        this(center, normal, right, up, integrity, 0);
    }

    public float presence(Cell cell) {
        return (broken & cell.bit()) == 0 ? cell.presence(integrity) : 0;
    }

    public Cell at(Vec3 point) {
        Vec3 local = point.subtract(center);
        double x = local.dot(right), y = local.dot(up);
        for (Cell cell : CELLS) if (presence(cell) > .08f && cell.contains(x, y)) return cell;
        return null;
    }

    public static final double DISTANCE = 2.1;
    public static final float RADIUS = .32f;
    public static final float HEIGHT = (float) Math.sqrt(3) * RADIUS;
    public static final List<Cell> CELLS = cells();

    public record Cell(float x, float y, int index, float loss) {
        public long bit() { return 1L << index; }
        public float presence(float integrity) {
            return Math.clamp((integrity - loss) / .12f, 0f, 1f);
        }

        public boolean contains(double u, double v) {
            double dy = Math.abs(v - y);
            return dy <= HEIGHT / 2 + 1e-6 && Math.abs(u - x) + dy / Math.sqrt(3) <= RADIUS + 1e-6;
        }
    }

    private static List<Cell> cells() {
        var result = new ArrayList<Cell>();
        for (int c = -5; c <= 5; c++) {
            for (int r = -5; r <= 5; r++) {
                float x = 1.5f * RADIUS * c;
                float y = HEIGHT * (r + (c & 1) * .5f);
                double distance = Math.hypot(x / 2.52, y / 2.05);
                if (distance > 1) continue;
                float noise = ((c * 73856093 ^ r * 19349663) & 255) / 255f;
                result.add(new Cell(x, y, result.size(), (float) (distance * distance * (.35 + .5 * noise))));
            }
        }
        if (result.size() > Long.SIZE) throw new IllegalStateException("Exceeded shield mask");
        return List.copyOf(result);
    }

    public static boolean active(LivingEntity e) {
        return e.isAlive() && (e instanceof SpellCasterDummyEntity d && d.isDefensiveBarrierActive()
                || e instanceof Player && (e.level().isClientSide ? DefensiveBarrierSpell.clientActive(e.getUUID())
                : DefensiveBarrierSpell.isBarrierActive(e.getUUID())));
    }

    public static BarrierPlane of(LivingEntity e, float tick) {
        Vec3 n = e.getViewVector(tick).normalize();
        Vec3 x = Vec3.directionFromRotation(0, e.getViewYRot(tick) + 90).normalize();
        return new BarrierPlane(e.getEyePosition(tick).add(n.scale(DISTANCE)), n, x, x.cross(n).normalize(),
                DefensiveBarrierSpell.integrity(e), DefensiveBarrierSpell.broken(e));
    }

    public Vec3 intersect(Vec3 start, Vec3 end) {
        Intersection hit = intersection(start, end, 0);
        return hit == null ? null : hit.point();
    }

    private record Intersection(Vec3 point, Vec3 axisPoint, Cell cell) {}

    private Intersection intersection(Vec3 start, Vec3 end, double radius) {
        double a = start.subtract(center).dot(normal);
        double b = end.subtract(center).dot(normal);
        if (a < 0 || b > 0 || a - b < 1e-8) return null;
        Vec3 point = start.lerp(end, a / (a - b));
        Vec3 local = point.subtract(center);
        double x = local.dot(right), y = local.dot(up);
        for (Cell cell : CELLS) {
            if (cell.contains(x, y)) {
                if (presence(cell) > .08f) return new Intersection(point, point, cell);
            }
        }
        // Large has a finite footprint. Project hexagon edges perpendicular to the
        // beam, then find the closest point on an intact edge in that projection.
        if (radius <= 0) return null;
        Vec3 axis = end.subtract(start).normalize();
        Intersection best = null;
        double bestSq = radius * radius;
        if (local.cross(axis).lengthSqr() > (radius + 3) * (radius + 3)) return null;
        for (Cell cell : CELLS) {
            if (presence(cell) <= .08f) continue;
            Vec3 candidate = closestInFootprint(cell, point, axis);
            double sq = point.subtract(candidate).cross(axis).lengthSqr();
            double along = candidate.subtract(start).dot(axis);
            if (sq <= bestSq && along >= 0 && candidate.subtract(end).dot(axis) <= 0) {
                bestSq = sq;
                best = new Intersection(candidate, point, cell);
            }
        }
        return best;
    }

    Vec3 closestInFootprint(Cell cell, Vec3 point, Vec3 axis) {
        Vec3 local = point.subtract(center);
        if (cell.contains(local.dot(right), local.dot(up))) return point;
        Vec3 origin = center.add(right.scale(cell.x)).add(up.scale(cell.y));
        Vec3 prev = origin.add(right.scale(RADIUS));
        Vec3 best = prev;
        double bestSq = Double.MAX_VALUE;
        for (int i = 1; i <= 6; i++) {
            double angle = i * Math.PI / 3;
            Vec3 next = origin.add(right.scale(RADIUS * Math.cos(angle))).add(up.scale(RADIUS * Math.sin(angle)));
            Vec3 edge = next.subtract(prev).cross(axis);
            Vec3 offset = point.subtract(prev).cross(axis);
            double t = Math.clamp(offset.dot(edge) / Math.max(1e-12, edge.lengthSqr()), 0, 1);
            double sq = offset.subtract(edge.scale(t)).lengthSqr();
            if (sq < bestSq) {
                bestSq = sq;
                best = prev.lerp(next, t);
            }
            prev = next;
        }
        return best;
    }

    public record Contact(LivingEntity owner, Vec3 point, Vec3 normal, Vec3 axisPoint, Cell cell, Vec3 direction) {
        public boolean inFront(Vec3 p) {
            return p.subtract(point).dot(normal) > 0;
        }
    }

    static Contact firstFromMuzzle(LivingEntity caster, Vec3 eye, Vec3 muzzle, Vec3 end, Vec3 look,
            float tick, double radius) {
        boolean beyondMuzzle = end.subtract(muzzle).dot(look) > 0;
        Contact near = first(caster.level(), caster, eye, beyondMuzzle ? muzzle : end, tick);
        if (near != null || !beyondMuzzle) return near;
        return first(caster.level(), caster, muzzle, end, tick, radius);
    }

    public static Contact first(Level level, Entity caster, Vec3 start, Vec3 end, float tick) {
        return first(level, caster, start, end, tick, 0);
    }

    public static Contact first(Level level, Entity caster, Vec3 start, Vec3 end, float tick, double radius) {
        return firstCone(level, caster, start, end, tick, radius, 0);
    }

    /** Radius is evaluated at each shield's plane, not at the far end of the cone. */
    public static Contact firstCone(Level level, Entity caster, Vec3 start, Vec3 end, float tick,
                                    double focus, double slope) {
        double radius = focus + slope * start.distanceTo(end);
        Contact best = null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(5 + radius),
                e -> e != caster && active(e))) {
            var plane = of(e, tick);
            double localRadius = focus;
            if (slope > 0) {
                double approach = start.subtract(end).dot(plane.normal);
                if (approach <= 1e-8) continue;
                double t = start.subtract(plane.center).dot(plane.normal) / approach;
                if (t < 0 || t > 1) continue;
                localRadius += (radius - focus) * t;
            }
            Intersection hit = plane.intersection(start, end, localRadius);
            if (hit == null) continue;
            if (best == null || start.distanceToSqr(hit.axisPoint()) < start.distanceToSqr(best.axisPoint())) {
                best = new Contact(e, hit.point(), plane.normal(), hit.axisPoint(), hit.cell(), end.subtract(start).normalize());
            }
        }
        return best;
    }

    /** Nine parallel lanes for a beam, diverging lanes for a cone. Sample before
     * applying wear so the pulse which opens a hole is still stopped there. */
    static float exposure(LivingEntity caster, LivingEntity target, Vec3 start, Vec3 axis,
                          double focus, double slope) {
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 right = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 up = right.cross(axis);
        double width = target.getBbWidth() * .4;
        double height = width + (target.getBbHeight() * .4 - width) * Math.abs(up.y);
        int clear = 0, samples = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
            Vec3 point = center.add(right.scale(x * width)).add(up.scale(y * height));
            Vec3 delta = point.subtract(start);
            double distance = delta.dot(axis);
            double radius = focus + slope * distance;
            Vec3 offset = delta.subtract(axis.scale(distance));
            if (distance <= 0 || offset.lengthSqr() > radius * radius) continue;
            samples++;
            Vec3 origin = start.add(offset.scale(focus / radius));
            if (first(caster.level(), caster, origin, point, 1) == null) clear++;
        }
        return samples == 0 ? 0 : (float) clear / samples;
    }
}
