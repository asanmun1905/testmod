package com.frieren.magic.client;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LargeCameraTest {
    @Test void lateralShotKeepsFeetAndSealInsideViewport() {
        for (double aspect : new double[]{16./9, 4./3}) for (double fov : new double[]{50,70,95}) {
            Vec3 axis = new Vec3(1,0,0);
            var shot = LargeCamera.frame(axis,-90,7.58,fov,aspect);
            Vec3 view = shot.focus().subtract(shot.offset()).normalize();
            Vec3 right = view.cross(new Vec3(0,1,0)).normalize();
            Vec3 up = right.cross(view);
            for (int i = -1; i < 72; i++) {
                double a = Math.toRadians(5*i);
                Vec3 p = i < 0 ? new Vec3(0,-1.62,0) : new Vec3(2.44,7.58*Math.sin(a),7.58*Math.cos(a));
                Vec3 relative = p.subtract(shot.offset());
                double h = relative.dot(view)*Math.tan(Math.toRadians(fov/2));
                assertTrue(Math.abs(relative.dot(right)) < h*aspect);
                assertTrue(Math.abs(relative.dot(up)) < h);
            }
        }
    }

    @Test void supportsVerticalAimAndCloseWalls() {
        for (double pitch : new double[]{-90,0,90}) {
            Vec3 axis = Vec3.directionFromRotation((float)pitch,0);
            var frame = LargeCamera.frame(axis,0,7.58,70,16./9);
            assertTrue(frame.offset().cross(axis).length() > 15);
        }
        assertEquals(0, LargeCamera.clearance(.35));
        assertEquals(1, LargeCamera.clearance(10));
        assertEquals(.5, LargeCamera.ease(.5));
    }
}
