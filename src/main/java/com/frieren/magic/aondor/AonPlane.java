package com.frieren.magic.aondor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Plano 3D donde se trazan Aones (flotando en el aire o anclado a la cara de un bloque).
 */
public record AonPlane(
        Vec3 origin,
        Vec3 normal,
        Vec3 uAxis,
        Vec3 vAxis,
        boolean onBlock,
        BlockPos blockPos,
        float maxHalfExtent
) {
    public Vec3 toWorld(float u, float v) {
        return origin.add(uAxis.scale(u)).add(vAxis.scale(v));
    }

    /**
     * Intersecta un rayo (rayOrigin, rayDir) con el plano y devuelve las coordenadas locales {u, v},
     * o null si el rayo es paralelo o apunta detrás del origen.
     */
    public float[] intersectRay(Vec3 rayOrigin, Vec3 rayDir) {
        double denom = rayDir.dot(normal);
        if (Math.abs(denom) < 1e-4) {
            return null;
        }
        double t = origin.subtract(rayOrigin).dot(normal) / denom;
        if (t <= 0.05 || t > 16.0) {
            return null;
        }
        Vec3 hit = rayOrigin.add(rayDir.scale(t));
        Vec3 delta = hit.subtract(origin);
        float u = (float) delta.dot(uAxis);
        float v = (float) delta.dot(vAxis);
        if (Math.abs(u) > maxHalfExtent || Math.abs(v) > maxHalfExtent) {
            u = Math.max(-maxHalfExtent, Math.min(maxHalfExtent, u));
            v = Math.max(-maxHalfExtent, Math.min(maxHalfExtent, v));
        }
        return new float[]{u, v};
    }

    public static AonPlane createAirPlane(Vec3 eyePos, Vec3 lookDir, double distance) {
        Vec3 fwd = lookDir.normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = fwd.cross(worldUp).normalize();
        Vec3 up = right.cross(fwd).normalize();
        Vec3 origin = eyePos.add(fwd.scale(distance));
        return new AonPlane(origin, fwd.scale(-1.0), right, up, false, BlockPos.ZERO, 1.85f);
    }

    public static AonPlane createBlockFacePlane(BlockPos blockPos, Vec3 hitLocation, Direction face, Vec3 playerLook) {
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal()).normalize();
        Vec3 origin = hitLocation.add(normal.scale(0.03));
        Vec3 uAxis;
        Vec3 vAxis;
        if (face == Direction.UP || face == Direction.DOWN) {
            Vec3 horiz = new Vec3(playerLook.x, 0.0, playerLook.z);
            if (horiz.lengthSqr() < 1e-4) horiz = new Vec3(0, 0, 1);
            horiz = horiz.normalize();
            // +v apunta hacia adelante respecto al jugador; +u hacia la derecha
            vAxis = (face == Direction.UP) ? horiz : horiz.scale(-1.0);
            uAxis = vAxis.cross(normal).normalize();
        } else {
            vAxis = new Vec3(0, 1, 0);
            uAxis = vAxis.cross(normal).normalize();
        }
        return new AonPlane(origin, normal, uAxis, vAxis, true, blockPos.immutable(), 2.5f);
    }
}
