package com.frieren.magic.registry;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.item.AonGrimoireItem;
import com.frieren.magic.item.ClothesDissolvingPotionItem;
import com.frieren.magic.item.FernStaffItem;
import com.frieren.magic.item.GrimoireItem;
import com.frieren.magic.item.StaffItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FrierenMagic.MOD_ID);

    // Báculos
    public static final DeferredItem<StaffItem> APPRENTICE_STAFF = ITEMS.register("apprentice_staff",
            () -> new StaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.COMMON), 1.15f, 0.90f));

    public static final DeferredItem<StaffItem> ELVEN_STAFF = ITEMS.register("elven_staff",
            () -> new StaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), 1.45f, 0.70f));

    public static final DeferredItem<FernStaffItem> FERN_STAFF = ITEMS.register("fern_staff",
            () -> new FernStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    // Spawn Egg del Mímico (oscuro madera + rojo sangre)
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MIMIC_SPAWN_EGG =
            ITEMS.register("mimic_spawn_egg",
                    () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                            ModEntities.MIMIC,
                            0x4A2F1A, // color base: madera oscura
                            0x8B0000, // color punto: rojo sangre
                            new Item.Properties()));

    // Spawn Eggs de Mobs de Demostración (Zoltraak Single/Rapid/Large y Vollzanbel)
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ZOLTRAAK_SINGLE_CASTER_SPAWN_EGG =
            ITEMS.register("zoltraak_single_caster_spawn_egg",
                    () -> new com.frieren.magic.item.CasterEgg(
                            ModEntities.ZOLTRAAK_SINGLE_CASTER, 0xE0F7FA, 0x00B4D8, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ZOLTRAAK_RAPID_CASTER_SPAWN_EGG =
            ITEMS.register("zoltraak_rapid_caster_spawn_egg",
                    () -> new com.frieren.magic.item.CasterEgg(
                            ModEntities.ZOLTRAAK_RAPID_CASTER, 0x0284C7, 0xE0F2FE, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ZOLTRAAK_LARGE_CASTER_SPAWN_EGG =
            ITEMS.register("zoltraak_large_caster_spawn_egg",
                    () -> new com.frieren.magic.item.CasterEgg(
                            ModEntities.ZOLTRAAK_LARGE_CASTER, 0x09090B, 0xE8F6FF, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> VOLLZANBEL_CASTER_SPAWN_EGG =
            ITEMS.register("vollzanbel_caster_spawn_egg",
                    () -> new com.frieren.magic.item.CasterEgg(
                            ModEntities.VOLLZANBEL_CASTER, 0x990014, 0x5A2D9C, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> DEFENSIVE_BARRIER_CASTER_SPAWN_EGG =
            ITEMS.register("defensive_barrier_caster_spawn_egg",
                    () -> new com.frieren.magic.item.CasterEgg(
                            ModEntities.DEFENSIVE_BARRIER_CASTER, 0x164E63, 0x67E8F9, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PERMANENT_BARRIER_CASTER_SPAWN_EGG =
            ITEMS.register("permanent_barrier_caster_spawn_egg",
                    () -> new com.frieren.magic.item.CasterEgg(
                            ModEntities.PERMANENT_BARRIER_CASTER, 0x087F91, 0xFFE380, new Item.Properties()));

    // Pociones y Objetos Folclóricos de Frieren
    public static final DeferredItem<ClothesDissolvingPotionItem> CLOTHES_DISSOLVING_POTION = ITEMS.register("clothes_dissolving_potion",
            () -> new ClothesDissolvingPotionItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ARCHIVE_MIMIC_SPAWN_EGG =
            ITEMS.register("archive_mimic_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.ARCHIVE_MIMIC, 0x263552, 0xE2B565, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MANA_WREN_SPAWN_EGG =
            ITEMS.register("mana_wren_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MANA_WREN, 0x537F78, 0xF7D88A, new Item.Properties()));

    public static final DeferredItem<com.frieren.magic.item.LunarBookmarkItem> LUNAR_BOOKMARK =
            ITEMS.register("lunar_bookmark", () -> new com.frieren.magic.item.LunarBookmarkItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    // Materiales
    public static final DeferredItem<Item> MANA_CRYSTAL = ITEMS.register("mana_crystal",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    // Bloques
    public static final DeferredItem<BlockItem> ARCHIVE_CHEST =
            ITEMS.registerSimpleBlockItem(ModBlocks.ARCHIVE_CHEST);

    public static final DeferredItem<BlockItem> MANA_CRYSTAL_ORE = ITEMS.register("mana_crystal_ore",
            () -> new BlockItem(ModBlocks.MANA_CRYSTAL_ORE.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> DEEPSLATE_MANA_CRYSTAL_ORE = ITEMS.register("deepslate_mana_crystal_ore",
            () -> new BlockItem(ModBlocks.DEEPSLATE_MANA_CRYSTAL_ORE.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> MANA_CRYSTAL_BLOCK = ITEMS.register("mana_crystal_block",
            () -> new BlockItem(ModBlocks.MANA_CRYSTAL_BLOCK.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<BlockItem> BLUE_MOON_WEED = ITEMS.register("blue_moon_weed",
            () -> new BlockItem(ModBlocks.BLUE_MOON_WEED.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));

    // Grimorios de Combate Canónicos (Zoltraak es magia ordinaria básica aprendida de nacimiento sin grimorio)
    public static final DeferredItem<GrimoireItem> GRIMOIRE_JUDRADJIM = ITEMS.register("grimoire_judradjim",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "judradjim", 500));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_VOLLZANBEL = ITEMS.register("grimoire_vollzanbel",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "vollzanbel", 350));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_REELSEIDEN = ITEMS.register("grimoire_reelseiden",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "reelseiden", 400));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_DEFENSIVE_BARRIER = ITEMS.register("grimoire_defensive_barrier",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "defensive_barrier", 250));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_JILWER = ITEMS.register("grimoire_jilwer",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "jilwer", 150));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_WALDGOSE = ITEMS.register("grimoire_waldgose",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "waldgose", 300));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_BARGLAND = ITEMS.register("grimoire_bargland",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "bargland", 350));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_SORGANEIL = ITEMS.register("grimoire_sorganeil",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "sorganeil", 400));

    // Grimorios de Magia Folclórica de Frieren
    public static final DeferredItem<GrimoireItem> GRIMOIRE_FLOWER_BED = ITEMS.register("grimoire_flower_bed",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "flower_bed", 100));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_RUST_CLEAN = ITEMS.register("grimoire_rust_clean",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.COMMON), "rust_clean", 60));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_SEE_THROUGH = ITEMS.register("grimoire_see_through",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "see_through", 150));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_LOST_ACCESSORIES = ITEMS.register("grimoire_lost_accessories",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), ModSpells.LOST_ACCESSORIES.getId(), 120));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_STAFF_REPAIR = ITEMS.register("grimoire_staff_repair",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), ModSpells.STAFF_REPAIR.getId(), 140));

    // === Nuevos Grimorios Canónicos ===
    public static final DeferredItem<GrimoireItem> GRIMOIRE_BRONZE_CLEANSING = ITEMS.register("grimoire_bronze_cleansing",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.COMMON), "bronze_cleansing", 80));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_MIMIC_DETECTION = ITEMS.register("grimoire_mimic_detection",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "mimic_detection", 120));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_HIMMELSNACHT = ITEMS.register("grimoire_himmelsnacht",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "himmelsnacht", 300));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_GOLDENHERZ = ITEMS.register("grimoire_goldenherz",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "goldenherz", 250));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_BLACK_HOLE = ITEMS.register("grimoire_black_hole",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "black_hole", 600));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_CATASTRAVIA = ITEMS.register("grimoire_catastravia",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "catastravia", 900));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_DAOSDORG = ITEMS.register("grimoire_daosdorg",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "daosdorg", 320));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_NEPHTEAR = ITEMS.register("grimoire_nephtear",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "nephtear", 240));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_MEDROZOBALT = ITEMS.register("grimoire_medrozobalt",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "medrozobalt", 500));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_DOOM = ITEMS.register("grimoire_doom",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), "doom", 1200));

    public static final DeferredItem<GrimoireItem> GRIMOIRE_TEXTILE_CLEANSING = ITEMS.register("grimoire_textile_cleansing",
            () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "textile_cleansing", 100));

    public static final DeferredItem<AonGrimoireItem> AON_GRIMOIRE = ITEMS.register("aon_grimoire",
            () -> new AonGrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
}
