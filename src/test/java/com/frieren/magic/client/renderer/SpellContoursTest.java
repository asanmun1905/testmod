package com.frieren.magic.client.renderer;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpellContoursTest {
    @Test void voidStopsAtShieldAndFrontEvenAtAnAngle() {
        Vec3 axis = new Vec3(.6,0,.8);
        Vec3 p = axis.scale(5).add(0,3.1,0);
        assertTrue(SpellContours.inside(p,axis,6,3.2,1));
        assertFalse(SpellContours.inside(p,axis,6,3.2,-.01));
        assertFalse(SpellContours.inside(p,axis,4,3.2,1));
        assertFalse(SpellContours.inside(p.add(0,.2,0),axis,6,3.2,1));
        assertFalse(SpellContours.inside(axis.scale(-1),axis,6,3.2,1));
    }

    @Test void largeMatchesCollisionAtShield() {
        double bell = 6.426;
        assertEquals(1, SpellContours.bell(0, bell, .54));
        assertEquals(.54, SpellContours.bell(20, bell, .54), 1e-6);
        assertEquals(3.2, SpellContours.contact(bell, 0, 3.2), 1e-6);
        assertEquals(bell, SpellContours.contact(bell, 10, bell), 1e-6);
        assertEquals(1, SpellContours.contact(1, 0, 1), 1e-6);
    }

    @Test void plumesNeverOvertakeTheFrontAndTaperToSeparateTips() {
        for (double length : new double[]{.1, 4, 16, 32}) {
            for (int tick = 0; tick < 24; tick++) {
                double shortest = length;
                for (int i = 0; i < SpellContours.PLUMES; i++) {
                    double previous = 0;
                    for (int j = 0; j <= SpellContours.STEPS; j++) {
                        double u = (double)j / SpellContours.STEPS;
                        var s = SpellContours.flame(i, u, length, .15, .268, tick / 12., 2.5, .22);
                        assertTrue(s.length() >= previous && s.length() <= length);
                        assertTrue(Double.isFinite(s.x() + s.y()));
                        if (j == SpellContours.STEPS) {
                            assertEquals(0, Math.hypot(s.dx(),s.dy()), 1e-6);
                            shortest = Math.min(shortest, s.length());
                        }
                        previous = s.length();
                    }
                }
                assertTrue(shortest < .8 * length);
            }
        }
    }
}
