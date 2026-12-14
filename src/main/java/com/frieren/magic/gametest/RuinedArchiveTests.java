package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.item.GrimoireItem;
import com.frieren.magic.registry.ModItems;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class RuinedArchiveTests {
    @GameTest(template = "ruined_archive")
    public static void ruinedArchiveGeneratesAndRewardsExploration(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var archive = id("ruined_archive");
        var structureKey = ResourceKey.create(Registries.STRUCTURE, archive);
        var structure = registries.registryOrThrow(Registries.STRUCTURE).get(archive);
        helper.assertTrue(structure instanceof JigsawStructure, "Missing archive structure");
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(archive);
        helper.assertTrue(set != null && set.structures().stream().anyMatch(entry -> entry.structure().is(structureKey)),
                "Archive structure is missing from natural generation");

        // The template begins one block above the GameTest structure block.
        for (int z = 4; z <= 8; z++) {
            int y = 10 - z;
            helper.assertBlockPresent(Blocks.STONE_BRICK_STAIRS, 6, y, z);
            helper.assertBlockPresent(Blocks.AIR, 6, y + 1, z);
            helper.assertBlockPresent(Blocks.AIR, 6, y + 2, z);
        }
        var chestPosition = new BlockPos(9, 2, 12);
        ChestBlockEntity chest = helper.getBlockEntity(chestPosition);
        var expectedTable = ResourceKey.create(Registries.LOOT_TABLE, id("chests/ruined_archive"));
        helper.assertTrue(expectedTable.equals(chest.getLootTable()), "The archive chest has the wrong loot table");

        var table = level.getServer().reloadableRegistries().getLootTable(expectedTable);
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(chestPosition)))
                .create(LootContextParamSets.CHEST);
        var observedGrimoires = new HashSet<ResourceLocation>();
        for (long seed = 1; seed <= 32; seed++) {
            var rewards = table.getRandomItems(params, seed);
            helper.assertTrue(rewards.stream().filter(stack -> stack.is(ModItems.LUNAR_BOOKMARK.get())).count() == 1,
                    "The archive should always award one lunar bookmark");
            var grimoires = rewards.stream().filter(stack -> stack.getItem() instanceof GrimoireItem).toList();
            helper.assertTrue(grimoires.size() == 1, "The archive should always award one grimoire");
            observedGrimoires.add(BuiltInRegistries.ITEM.getKey(grimoires.getFirst().getItem()));
        }
        helper.assertTrue(observedGrimoires.contains(id("grimoire_lost_accessories"))
                && observedGrimoires.contains(id("grimoire_staff_repair")), "Missing new archive grimoires");
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, path);
    }
}
