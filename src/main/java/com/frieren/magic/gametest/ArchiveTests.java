package com.frieren.magic.gametest;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.network.EquipSpellPacket;
import com.frieren.magic.network.SyncProfilePacket;
import io.netty.buffer.Unpooled;
import java.util.List;
import com.frieren.magic.item.GrimoireItem;
import com.frieren.magic.registry.ModEntities;
import com.frieren.magic.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FrierenMagic.MOD_ID)
@PrefixGameTestTemplate(false)
public class ArchiveTests {
    @GameTest(template = "archive_test")
    public static void archiveStorage(GameTestHelper helper) {
        var id = ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "archive_chest");
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isPresent(), "Missing chest recipe");
        var pos = new net.minecraft.core.BlockPos(1, 1, 1);
        helper.setBlock(pos, com.frieren.magic.registry.ModBlocks.ARCHIVE_CHEST.get());
        var chest = (com.frieren.magic.block.ArchiveChest.Storage) helper.getBlockEntity(pos);
        helper.assertTrue(chest.getContainerSize() == 27, "Wrong capacity");
        chest.setItem(26, ModItems.LUNAR_BOOKMARK.get().getDefaultInstance());
        var registry = helper.getLevel().registryAccess();
        var copy = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(chest.getBlockPos(),
                chest.getBlockState(), chest.saveWithFullMetadata(registry), registry);
        helper.assertTrue(copy instanceof com.frieren.magic.block.ArchiveChest.Storage restored
                && restored.getItem(26).is(ModItems.LUNAR_BOOKMARK.get()), "Archive lost contents");
        helper.succeed();
    }

    @GameTest(template = "archive_test")
    public static void archiveRewards(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipe = ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "lunar_bookmark");
        helper.assertTrue(level.getRecipeManager().byKey(recipe).isPresent(), "Missing lunar bookmark recipe");
        var mimic = helper.spawnWithNoFreeWill(ModEntities.ARCHIVE_MIMIC.get(), 1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var table = level.getServer().reloadableRegistries().getLootTable(mimic.getType().getDefaultLootTable());
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mimic)
                .withParameter(LootContextParams.ORIGIN, mimic.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(player))
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .create(LootContextParamSets.ENTITY);
        var drops = table.getRandomItems(params);
        helper.assertTrue(drops.stream().filter(s -> s.getItem() instanceof GrimoireItem).count() == 1,
                "A player kill should yield one grimoire");
        for (var hand : InteractionHand.values()) {
            var other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, ModItems.GRIMOIRE_JILWER.get().getDefaultInstance());
            player.setItemInHand(other, ModItems.LUNAR_BOOKMARK.get().getDefaultInstance());
            helper.assertTrue(GrimoireItem.hasBookmark(player, hand), "Bookmark not detected");
            player.setItemInHand(other, net.minecraft.world.item.ItemStack.EMPTY);
            helper.assertTrue(!GrimoireItem.hasBookmark(player, hand), "Missing bookmark gave a bonus");
        }
        helper.succeed();
    }

    @GameTest(template = "archive_test")
    public static void spellPackets(GameTestHelper helper) {
        var profile = new SyncProfilePacket("Humano", 1200, "Mago", List.of("doom", "zoltraak"),
                List.of("zoltraak", "doom"), "zoltraak", 6, List.of(200, 1000));
        var swap = new EquipSpellPacket("doom", true, "zoltraak");
        var shield = new com.frieren.magic.network.SyncBarrierPacket(java.util.UUID.randomUUID(), true, .8f, 1L << 62);
        var buffer = Unpooled.buffer();
        try {
            SyncProfilePacket.STREAM_CODEC.encode(buffer, profile);
            EquipSpellPacket.STREAM_CODEC.encode(buffer, swap);
            helper.assertTrue(profile.equals(SyncProfilePacket.STREAM_CODEC.decode(buffer)), "Lost mastery data");
            helper.assertTrue(swap.equals(EquipSpellPacket.STREAM_CODEC.decode(buffer)), "Lost slot selection");
            com.frieren.magic.network.SyncBarrierPacket.STREAM_CODEC.encode(buffer, shield);
            helper.assertTrue(shield.equals(com.frieren.magic.network.SyncBarrierPacket.STREAM_CODEC.decode(buffer)), "Lost broken cells");
            helper.assertTrue(!buffer.isReadable(), "Trailing packet bytes");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }
}
