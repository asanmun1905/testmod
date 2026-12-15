package com.frieren.magic.registry;

import com.frieren.magic.FrierenMagic;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FrierenMagic.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FRIEREN_MAGIC_TAB =
            CREATIVE_MODE_TABS.register("frieren_magic_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.frieren_magic"))
                    .icon(() -> new ItemStack(ModItems.ELVEN_STAFF.get()))
                    .displayItems((parameters, output) -> {
                        // Báculos y Materiales
                        output.accept(ModItems.APPRENTICE_STAFF.get());
                        output.accept(ModItems.FERN_STAFF.get());
                        output.accept(ModItems.ELVEN_STAFF.get());
                        output.accept(ModItems.MANA_CRYSTAL.get());
                        output.accept(ModItems.CLOTHES_DISSOLVING_POTION.get());
                        output.accept(ModItems.LUNAR_BOOKMARK.get());
                        output.accept(ModItems.MIMIC_SPAWN_EGG.get());
                        output.accept(ModItems.ARCHIVE_MIMIC_SPAWN_EGG.get());
                        output.accept(ModItems.MANA_WREN_SPAWN_EGG.get());
                        output.accept(ModItems.ARCHIVE_CHEST.get());
                        output.accept(ModItems.ZOLTRAAK_SINGLE_CASTER_SPAWN_EGG.get());
                        output.accept(ModItems.ZOLTRAAK_RAPID_CASTER_SPAWN_EGG.get());
                        output.accept(ModItems.ZOLTRAAK_LARGE_CASTER_SPAWN_EGG.get());
                        output.accept(ModItems.VOLLZANBEL_CASTER_SPAWN_EGG.get());
                        output.accept(ModItems.DEFENSIVE_BARRIER_CASTER_SPAWN_EGG.get());
                        output.accept(ModItems.PERMANENT_BARRIER_CASTER_SPAWN_EGG.get());

                        // Bloques y Flora
                        output.accept(ModItems.MANA_CRYSTAL_ORE.get());
                        output.accept(ModItems.DEEPSLATE_MANA_CRYSTAL_ORE.get());
                        output.accept(ModItems.MANA_CRYSTAL_BLOCK.get());
                        output.accept(ModItems.BLUE_MOON_WEED.get());

                        // Grimorios de Combate
                        output.accept(ModItems.GRIMOIRE_JUDRADJIM.get());
                        output.accept(ModItems.GRIMOIRE_VOLLZANBEL.get());
                        output.accept(ModItems.GRIMOIRE_REELSEIDEN.get());
                        output.accept(ModItems.GRIMOIRE_WALDGOSE.get());
                        output.accept(ModItems.GRIMOIRE_BARGLAND.get());
                        output.accept(ModItems.GRIMOIRE_SORGANEIL.get());
                        output.accept(ModItems.GRIMOIRE_DEFENSIVE_BARRIER.get());
                        output.accept(ModItems.GRIMOIRE_JILWER.get());

                        // Grimorios de Magia Folclórica de Frieren
                        output.accept(ModItems.GRIMOIRE_FLOWER_BED.get());
                        output.accept(ModItems.GRIMOIRE_TEXTILE_CLEANSING.get());
                        output.accept(ModItems.GRIMOIRE_RUST_CLEAN.get());
                        output.accept(ModItems.GRIMOIRE_SEE_THROUGH.get());
                        output.accept(ModItems.GRIMOIRE_LOST_ACCESSORIES.get());
                        output.accept(ModItems.GRIMOIRE_STAFF_REPAIR.get());
                        // Nuevos grimorios canónicos
                        output.accept(ModItems.GRIMOIRE_BRONZE_CLEANSING.get());
                        output.accept(ModItems.GRIMOIRE_MIMIC_DETECTION.get());
                        output.accept(ModItems.GRIMOIRE_HIMMELSNACHT.get());
                        output.accept(ModItems.GRIMOIRE_GOLDENHERZ.get());
                        output.accept(ModItems.GRIMOIRE_BLACK_HOLE.get());
                        output.accept(ModItems.GRIMOIRE_CATASTRAVIA.get());
                        output.accept(ModItems.GRIMOIRE_DAOSDORG.get());
                        output.accept(ModItems.GRIMOIRE_NEPHTEAR.get());
                        output.accept(ModItems.GRIMOIRE_MEDROZOBALT.get());
                        output.accept(ModItems.GRIMOIRE_DOOM.get());
                        output.accept(ModItems.AON_GRIMOIRE.get());
                    }).build());
}
