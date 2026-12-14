package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.spell.LostAccessoriesSpell;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class FolkMagicTests {
    @GameTest(template = "archive_test")
    public static void repairsWoodenEquipmentInHotbarAndOffhand(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "wood-repair"),
                ClientInformation.createDefault()) {
            @Override
            public void displayClientMessage(Component component, boolean actionBar) {
                // This test player has no network connection.
            }
        };

        ItemStack axe = worn(Items.WOODEN_AXE, 6);
        ItemStack bow = worn(Items.BOW, 50);
        ItemStack shield = worn(Items.SHIELD, 40);
        ItemStack iron = worn(Items.IRON_PICKAXE, 50);
        ItemStack storedBow = worn(Items.BOW, 50);
        player.getInventory().setItem(0, axe);
        player.getInventory().setItem(7, iron);
        player.getInventory().setItem(8, bow);
        player.getInventory().setItem(9, storedBow);
        player.setItemInHand(InteractionHand.OFF_HAND, shield);

        var spell = ModSpells.STAFF_REPAIR;
        spell.cast(player, level, spell.getMinChargeTicks());
        helper.assertTrue(axe.getDamageValue() == 0, "Repair should cap at zero damage");
        helper.assertTrue(bow.getDamageValue() == 38, "Repair should include the last hotbar slot");
        helper.assertTrue(shield.getDamageValue() == 28, "Repair should include the offhand");
        helper.assertTrue(iron.getDamageValue() == 50, "Repair should skip metal tools");
        helper.assertTrue(storedBow.getDamageValue() == 50, "Repair should skip the backpack");

        spell.cast(player, level, spell.getMaxChargeTicks());
        helper.assertTrue(bow.getDamageValue() == 8, "A full charge should restore 30 durability at base mastery");
        helper.succeed();
    }

    @GameTest(template = "archive_test")
    public static void searchRespectsRangeSampleAndOwner(GameTestHelper helper) {
        var world = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var origin = helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        player.setPos(origin.getX() + .5, origin.getY() + .5, origin.getZ() + .5);
        var hidden = new ItemEntity(world, player.getX(), player.getY(), player.getZ(), new ItemStack(Items.EMERALD));
        hidden.setTarget(UUID.randomUUID());
        var near = new ItemEntity(world, player.getX() + .5, player.getY(), player.getZ(), new ItemStack(Items.STICK));
        var match = new ItemEntity(world, player.getX() + 1.5, player.getY(), player.getZ(), new ItemStack(Items.EMERALD));
        match.setTarget(player.getUUID());
        world.addFreshEntity(hidden);
        world.addFreshEntity(near);
        world.addFreshEntity(match);
        var sample = new ItemStack(Items.EMERALD);
        helper.assertTrue(LostAccessoriesSpell.nearest(world, player, 2, ItemStack.EMPTY) == near, "Wrong nearest drop");
        helper.assertTrue(LostAccessoriesSpell.nearest(world, player, 2, sample) == match, "Ignored sample or owner");
        helper.assertTrue(LostAccessoriesSpell.nearest(world, player, 1, sample) == null, "Out-of-range or private item");
        helper.succeed();
    }

    private static ItemStack worn(Item item, int damage) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }
}
