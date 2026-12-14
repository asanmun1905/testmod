package com.frieren.magic.event;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.registry.ModItems;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Injects Grimoires and Mana Crystals into vanilla structure and village chest loot tables.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class LootInjectionEvents {

    public record WeightedEntry(Supplier<? extends ItemLike> item, int weight) {
    }

    public record GrimoirePoolConfig(float chance, List<WeightedEntry> entries) {
    }

    public record CrystalPoolConfig(float chance, int minCount, int maxCount) {
    }

    public record TableLootProfile(String poolPrefix, GrimoirePoolConfig grimoires, CrystalPoolConfig crystals) {
    }

    private static final List<WeightedEntry> RARE_EPIC_COMBAT_GRIMOIRES = List.of(
            new WeightedEntry(ModItems.GRIMOIRE_VOLLZANBEL, 15),
            new WeightedEntry(ModItems.GRIMOIRE_DEFENSIVE_BARRIER, 15),
            new WeightedEntry(ModItems.GRIMOIRE_WALDGOSE, 15),
            new WeightedEntry(ModItems.GRIMOIRE_BARGLAND, 15),
            new WeightedEntry(ModItems.GRIMOIRE_HIMMELSNACHT, 12),
            new WeightedEntry(ModItems.GRIMOIRE_GOLDENHERZ, 12),
            new WeightedEntry(ModItems.GRIMOIRE_JUDRADJIM, 8),
            new WeightedEntry(ModItems.GRIMOIRE_REELSEIDEN, 8),
            new WeightedEntry(ModItems.GRIMOIRE_SORGANEIL, 8),
            new WeightedEntry(ModItems.GRIMOIRE_DAOSDORG, 12),
            new WeightedEntry(ModItems.GRIMOIRE_NEPHTEAR, 12),
            new WeightedEntry(ModItems.GRIMOIRE_MEDROZOBALT, 6),
            new WeightedEntry(ModItems.GRIMOIRE_TEXTILE_CLEANSING, 6)
    );

    private static final List<WeightedEntry> ANCIENT_EPIC_GRIMOIRES = List.of(
            new WeightedEntry(ModItems.GRIMOIRE_JUDRADJIM, 10),
            new WeightedEntry(ModItems.GRIMOIRE_SORGANEIL, 10),
            new WeightedEntry(ModItems.GRIMOIRE_REELSEIDEN, 10),
            new WeightedEntry(ModItems.GRIMOIRE_HIMMELSNACHT, 6),
            new WeightedEntry(ModItems.GRIMOIRE_BLACK_HOLE, 5),
            new WeightedEntry(ModItems.GRIMOIRE_CATASTRAVIA, 3),
            new WeightedEntry(ModItems.GRIMOIRE_MEDROZOBALT, 6),
            new WeightedEntry(ModItems.GRIMOIRE_DOOM, 2)
    );

    private static final List<WeightedEntry> FOLK_AND_COMBAT_GRIMOIRES = List.of(
            // Folk magic & utility
            new WeightedEntry(ModItems.GRIMOIRE_FLOWER_BED, 12),
            new WeightedEntry(ModItems.GRIMOIRE_RUST_CLEAN, 12),
            new WeightedEntry(ModItems.GRIMOIRE_BRONZE_CLEANSING, 12),
            new WeightedEntry(ModItems.GRIMOIRE_SEE_THROUGH, 10),
            new WeightedEntry(ModItems.GRIMOIRE_MIMIC_DETECTION, 12),
            // Combat & sacred magic
            new WeightedEntry(ModItems.GRIMOIRE_JILWER, 12),
            new WeightedEntry(ModItems.GRIMOIRE_DEFENSIVE_BARRIER, 8),
            new WeightedEntry(ModItems.GRIMOIRE_WALDGOSE, 7),
            new WeightedEntry(ModItems.GRIMOIRE_BARGLAND, 7),
            new WeightedEntry(ModItems.GRIMOIRE_HIMMELSNACHT, 6),
            new WeightedEntry(ModItems.GRIMOIRE_GOLDENHERZ, 6),
            new WeightedEntry(ModItems.GRIMOIRE_VOLLZANBEL, 6),
            new WeightedEntry(ModItems.GRIMOIRE_JUDRADJIM, 2),
            new WeightedEntry(ModItems.GRIMOIRE_REELSEIDEN, 2),
            new WeightedEntry(ModItems.GRIMOIRE_SORGANEIL, 2)
    );

    private static final List<WeightedEntry> FOLK_MAGIC_GRIMOIRES = List.of(
            new WeightedEntry(ModItems.GRIMOIRE_LOST_ACCESSORIES, 5),
            new WeightedEntry(ModItems.GRIMOIRE_STAFF_REPAIR, 5),
            new WeightedEntry(ModItems.GRIMOIRE_FLOWER_BED, 15),
            new WeightedEntry(ModItems.GRIMOIRE_RUST_CLEAN, 15),
            new WeightedEntry(ModItems.GRIMOIRE_BRONZE_CLEANSING, 15),
            new WeightedEntry(ModItems.GRIMOIRE_SEE_THROUGH, 10),
            new WeightedEntry(ModItems.GRIMOIRE_MIMIC_DETECTION, 10),
            new WeightedEntry(ModItems.GRIMOIRE_GOLDENHERZ, 6)
    );

    private static final Map<ResourceKey<LootTable>, TableLootProfile> TARGET_LOOT_TABLES = Map.of(
            BuiltInLootTables.STRONGHOLD_LIBRARY, new TableLootProfile(
                    "stronghold_library",
                    new GrimoirePoolConfig(0.75f, RARE_EPIC_COMBAT_GRIMOIRES),
                    new CrystalPoolConfig(0.65f, 1, 3)
            ),
            BuiltInLootTables.ANCIENT_CITY, new TableLootProfile(
                    "ancient_city",
                    new GrimoirePoolConfig(0.85f, ANCIENT_EPIC_GRIMOIRES),
                    new CrystalPoolConfig(0.75f, 2, 4)
            ),
            BuiltInLootTables.DESERT_PYRAMID, new TableLootProfile(
                    "desert_pyramid",
                    new GrimoirePoolConfig(0.35f, FOLK_AND_COMBAT_GRIMOIRES),
                    new CrystalPoolConfig(0.45f, 1, 2)
            ),
            BuiltInLootTables.JUNGLE_TEMPLE, new TableLootProfile(
                    "jungle_temple",
                    new GrimoirePoolConfig(0.35f, FOLK_AND_COMBAT_GRIMOIRES),
                    new CrystalPoolConfig(0.45f, 1, 2)
            ),
            BuiltInLootTables.SIMPLE_DUNGEON, new TableLootProfile(
                    "simple_dungeon",
                    new GrimoirePoolConfig(0.30f, FOLK_AND_COMBAT_GRIMOIRES),
                    new CrystalPoolConfig(0.40f, 1, 2)
            ),
            BuiltInLootTables.VILLAGE_CARTOGRAPHER, new TableLootProfile(
                    "village_cartographer",
                    new GrimoirePoolConfig(0.35f, FOLK_MAGIC_GRIMOIRES),
                    new CrystalPoolConfig(0.20f, 1, 1)
            ),
            BuiltInLootTables.VILLAGE_TEMPLE, new TableLootProfile(
                    "village_temple",
                    new GrimoirePoolConfig(0.35f, FOLK_MAGIC_GRIMOIRES),
                    new CrystalPoolConfig(0.30f, 1, 2)
            )
    );

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        TableLootProfile profile = TARGET_LOOT_TABLES.get(event.getKey());
        if (profile == null) {
            return;
        }

        LootTable table = event.getTable();
        addPoolIfAbsent(table, buildGrimoirePool(profile));
        addPoolIfAbsent(table, buildCrystalPool(profile));
    }

    public static Map<ResourceKey<LootTable>, TableLootProfile> getTargetLootTables() {
        return TARGET_LOOT_TABLES;
    }

    private static void addPoolIfAbsent(LootTable table, LootPool pool) {
        if (pool.getName() != null && table.getPool(pool.getName()) != null) {
            return;
        }
        table.addPool(pool);
    }

    private static LootPool buildGrimoirePool(TableLootProfile profile) {
        GrimoirePoolConfig config = profile.grimoires();
        LootPool.Builder builder = LootPool.lootPool()
                .name(FrierenMagic.MOD_ID + "_" + profile.poolPrefix() + "_grimoires")
                .setRolls(ConstantValue.exactly(1.0f))
                .when(LootItemRandomChanceCondition.randomChance(config.chance()));

        for (WeightedEntry entry : config.entries()) {
            builder.add(LootItem.lootTableItem(entry.item().get()).setWeight(entry.weight()));
        }

        return builder.build();
    }

    private static LootPool buildCrystalPool(TableLootProfile profile) {
        CrystalPoolConfig config = profile.crystals();
        var itemEntry = LootItem.lootTableItem(ModItems.MANA_CRYSTAL.get());
        if (config.maxCount() > config.minCount()) {
            itemEntry.apply(SetItemCountFunction.setCount(
                    UniformGenerator.between(config.minCount(), config.maxCount())));
        } else if (config.minCount() > 1) {
            itemEntry.apply(SetItemCountFunction.setCount(
                    ConstantValue.exactly(config.minCount())));
        }

        return LootPool.lootPool()
                .name(FrierenMagic.MOD_ID + "_" + profile.poolPrefix() + "_mana_crystals")
                .setRolls(ConstantValue.exactly(1.0f))
                .when(LootItemRandomChanceCondition.randomChance(config.chance()))
                .add(itemEntry)
                .build();
    }
}
