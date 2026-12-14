package com.frieren.magic.block;

import com.frieren.magic.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** The archive disguise is always a single chest, even in a row of shelves. */
public final class ArchiveChest extends ChestBlock {
    public ArchiveChest(Properties properties) {
        super(properties, () -> ModBlocks.ARCHIVE_STORAGE.get());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(TYPE, ChestType.SINGLE)
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public Storage newBlockEntity(BlockPos pos, BlockState state) {
        return new Storage(pos, state);
    }

    public static final class Storage extends ChestBlockEntity {
        public Storage(BlockPos pos, BlockState state) {
            super(ModBlocks.ARCHIVE_STORAGE.get(), pos, state);
        }

        @Override
        protected Component getDefaultName() {
            return Component.translatable("block.frieren_magic.archive_chest");
        }
    }
}
