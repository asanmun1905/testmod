package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.entity.SpellCasterDummyEntity;
import com.frieren.magic.registry.ModEntities;
import com.frieren.magic.registry.ModItems;
import com.frieren.magic.spell.BarrierPlane;
import com.frieren.magic.spell.DefensiveBarrierSpell;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class PermanentBarrierTests {
    @GameTest(template = "archive_test")
    public static void permanentShieldSurvivesOverloadAndReload(GameTestHelper h) {
        var egg = ModItems.PERMANENT_BARRIER_CASTER_SPAWN_EGG.get();
        var type = ModEntities.PERMANENT_BARRIER_CASTER.get();
        h.assertTrue(egg.getType(egg.getDefaultInstance()) == type, "Wrong permanent egg type");
        var shield = h.spawnWithNoFreeWill(type, 1, 1, 1);
        var plane = BarrierPlane.of(shield, 1);
        var point = plane.center();
        var hit = new BarrierPlane.Contact(shield, point, plane.normal(), point, plane.at(point), plane.normal().scale(-1));
        for (String spell : new String[]{"zoltraak_large", "vollzanbel", "zoltraak_single"}) {
            DefensiveBarrierSpell.absorb(h.getLevel(), hit, spell, 10000);
        }
        shield.shatterBarrierFor(80);
        shield.hurt(h.getLevel().damageSources().magic(), 10000);
        h.assertTrue(shield.isDefensiveBarrierActive() && shield.getBarrierIntegrity() == 1
                && shield.holes() == 0, "Permanent shield broke or lost facets");
        var tag = new CompoundTag();
        h.assertTrue(shield.save(tag), "Permanent dummy did not save");
        var loaded = EntityType.create(tag, h.getLevel()).orElseThrow();
        h.assertTrue(loaded instanceof SpellCasterDummyEntity dummy && dummy.hasPermanentBarrier()
                && dummy.isDefensiveBarrierActive(), "Permanent shield lost on reload");
        h.succeed();
    }
}
