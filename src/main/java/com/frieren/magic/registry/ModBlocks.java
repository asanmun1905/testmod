package com.frieren.magic.registry;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.block.ArchiveChest;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.function.Supplier;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(FrierenMagic.MOD_ID);

    public static final DeferredRegister<BlockEntityType<?>> STORAGE =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, FrierenMagic.MOD_ID);
    public static final DeferredBlock<ArchiveChest> ARCHIVE_CHEST = BLOCKS.register("archive_chest",
            () -> new ArchiveChest(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.CHEST)));
    public static final Supplier<BlockEntityType<ArchiveChest.Storage>> ARCHIVE_STORAGE =
            STORAGE.register("archive_chest", () -> BlockEntityType.Builder.of(
                    ArchiveChest.Storage::new, ARCHIVE_CHEST.get()).build(null));

    public static final DeferredBlock<DropExperienceBlock> MANA_CRYSTAL_ORE = BLOCKS.register("mana_crystal_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(2, 5),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.STONE)
                            .instrument(NoteBlockInstrument.BASEDRUM)
                            .requiresCorrectToolForDrops()
                            .strength(3.0F, 3.0F)
                            .sound(SoundType.STONE)
            ));

    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_MANA_CRYSTAL_ORE = BLOCKS.register("deepslate_mana_crystal_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(2, 5),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.DEEPSLATE)
                            .instrument(NoteBlockInstrument.BASEDRUM)
                            .requiresCorrectToolForDrops()
                            .strength(4.5F, 3.0F)
                            .sound(SoundType.DEEPSLATE)
            ));

    public static final DeferredBlock<Block> MANA_CRYSTAL_BLOCK = BLOCKS.register("mana_crystal_block",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_LIGHT_BLUE)
                            .requiresCorrectToolForDrops()
                            .strength(5.0F, 6.0F)
                            .sound(SoundType.AMETHYST)
                            .lightLevel(state -> 10)
            ));

    public static final DeferredBlock<FlowerBlock> BLUE_MOON_WEED = BLOCKS.register("blue_moon_weed",
            () -> new FlowerBlock(
                    MobEffects.REGENERATION,
                    8.0F,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.PLANT)
                            .noCollission()
                            .instabreak()
                            .sound(SoundType.GRASS)
                            .offsetType(BlockBehaviour.OffsetType.XZ)
                            .pushReaction(PushReaction.DESTROY)
                            .lightLevel(state -> 3)
            ));
}
