package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class ManaWrenTests {
    @GameTest(template = "archive_test")
    public static void pulseRequiresConcealmentAndPersistsCooldown(GameTestHelper helper) {
        var wren = helper.spawnWithNoFreeWill(ModEntities.MANA_WREN.get(), 1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var mana = player.getData(ModAttachments.MANA);
        mana.consumeMana(30.0F);

        helper.assertTrue(wren.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.PASS,
                "The bird should not restore visible mana");
        helper.assertTrue(mana.getCurrentMana() == 70.0F, "Visible mana was restored");

        mana.setSuppressing(true);
        helper.assertTrue(wren.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction(),
                "The bird should respond to a player concealing mana");
        helper.assertTrue(mana.getCurrentMana() == 85.0F, "The pulse should restore 15 MP");
        helper.assertTrue(wren.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.PASS,
                "The bird should rest after giving a pulse");

        var saved = new CompoundTag();
        wren.addAdditionalSaveData(saved);
        var restored = helper.spawnWithNoFreeWill(ModEntities.MANA_WREN.get(), 2, 1, 1);
        restored.readAdditionalSaveData(saved);
        helper.assertTrue(restored.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.PASS,
                "Saving and loading should preserve the pulse cooldown");
        helper.assertTrue(mana.getCurrentMana() == 85.0F, "The cooldown should prevent repeated restoration");

        var otherWren = helper.spawnWithNoFreeWill(ModEntities.MANA_WREN.get(), 2, 1, 2);
        mana.addMana(10.0F);
        helper.assertTrue(otherWren.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction(),
                "A second bird should have its own cooldown");
        helper.assertTrue(mana.getCurrentMana() == mana.getMaxMana(), "The pulse must respect the maximum mana");
        helper.succeed();
    }
}
