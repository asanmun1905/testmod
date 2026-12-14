package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.entity.ZoltraakProjectileEntity;
import com.frieren.magic.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class BeamTests {
    @GameTest(template = "archive_test")
    public static void projectileStopsAtConfiguredRange(GameTestHelper helper) {
        for (boolean rapid : new boolean[]{true, false}) {
            double range = rapid ? ModConfig.ZOLTRAAK_RAPID_RANGE.get() : ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
            var bolt = new ZoltraakProjectileEntity(ModEntities.ZOLTRAAK_PROJECTILE.get(), helper.getLevel());
            var tag = new CompoundTag();
            bolt.setRapid(rapid);
            bolt.addAdditionalSaveData(tag);
            tag.putDouble("Travelled", range - 0.4);
            bolt.setRapid(!rapid);
            bolt.readAdditionalSaveData(tag);
            helper.assertTrue(bolt.isRapid() == rapid, "Variant lost on reload");
            var origin = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
            bolt.setPos(origin);
            bolt.setDeltaMovement(3, 0, 0);
            bolt.tick();
            helper.assertTrue(bolt.isRemoved(), "Projectile exceeded range");
            helper.assertTrue(Math.abs(bolt.position().distanceTo(origin) - 0.4) < 1e-5, "Incorrect last step");
        }
        helper.succeed();
    }
}
