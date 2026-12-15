package com.frieren.magic.gametest;

import com.frieren.magic.spell.CatastraviaManager;
import net.minecraft.world.phys.Vec3;
import com.frieren.magic.FrierenMagic;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class CatastraviaTest {
    @GameTest(template = "archive_test")
    public static void needlesConverge(GameTestHelper helper) {
        for (int seed = 0; seed < 100; seed++) {
            for (double range : new double[]{1, 8, 24, 48, 128}) {
                Vec3 end = new Vec3(0, 0, range);
                Vec3 ctrl = CatastraviaManager.computeNeedleMidCtrl(Vec3.ZERO, end,
                        new Vec3(.11, 0, 1).normalize(), seed);
                helper.assertTrue(end.equals(CatastraviaManager.evalQuadBezier(Vec3.ZERO, ctrl, end, 1)), "Missed target");
                Vec3 mid = CatastraviaManager.evalQuadBezier(Vec3.ZERO, ctrl, end, .5f);
                helper.assertTrue(mid.distanceTo(end.scale(.5)) < Math.min(.66, range * .05), "Excessive lateral drift");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "archive_test")
    public static void needleTiming(GameTestHelper helper) {
        helper.assertTrue(CatastraviaManager.flightLife(.32f, 48, 70) > 14 / 20f, "Expired before impact");
        helper.assertTrue(CatastraviaManager.flightLife(.32f, 8, 70) == .32f, "Short range lifetime changed");
        double remaining = 1 - CatastraviaManager.trackingWeight(1.0 / 60);
        helper.assertTrue(Math.abs(1 - CatastraviaManager.trackingWeight(.05)
                - remaining * remaining * remaining) < 1e-8, "Tracking drift between 20 and 60 FPS");
        helper.succeed();
    }
}
