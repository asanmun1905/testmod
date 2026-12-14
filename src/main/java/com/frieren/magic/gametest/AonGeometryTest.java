package com.frieren.magic.gametest;

import com.frieren.magic.aondor.AonTemplateRegistry;
import com.frieren.magic.FrierenMagic;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class AonGeometryTest {
    @GameTest(template = "archive_test")
    public static void visiblePathsOnly(GameTestHelper helper) {
        var templates = AonTemplateRegistry.getAll();
        helper.assertTrue(templates.size() == 53, "Missing Aon templates");
        for (var t : templates) {
            helper.assertTrue(!t.strokes().isEmpty() && t.strokes().size() < 600, t.id());
            for (var path : t.strokes()) {
                for (var p : path) helper.assertTrue(Math.abs(p.u()) <= 1 && Math.abs(p.v()) <= 1, t.id());
            }
        }
        var aon = AonTemplateRegistry.get("aon");
        helper.assertTrue(aon.strokes().size() == 2, "SVG clipping rectangle was imported");
        var dot = aon.strokes().get(1);
        helper.assertTrue(dot.stream().allMatch(p -> Math.abs(p.u()) < .1 && Math.abs(p.v()) < .1),
                "Aon dot outside center");
        helper.assertTrue(AonTemplateRegistry.get("aan").strokes().size() < 50, "Duplicate layers");
        helper.succeed();
    }
}
