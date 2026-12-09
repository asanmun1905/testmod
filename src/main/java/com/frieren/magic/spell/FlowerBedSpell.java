package com.frieren.magic.spell;

import com.frieren.magic.network.ModNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FlowerBedSpell implements Spell {
    private static final List<Block> FLOWERS = List.of(
            Blocks.POPPY, Blocks.DANDELION, Blocks.ALLIUM, Blocks.AZURE_BLUET,
            Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.BLUE_ORCHID
    );

    @Override public String getId() { return "flower_bed"; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.flower_bed");
    }

    @Override public float getManaCost() { return 15.0f; }
    @Override public int getMinChargeTicks() { return 5; }
    @Override public int getMaxChargeTicks() { return 25; }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel world)) return;

        int charge = Math.clamp(chargeTicks, 0, getMaxChargeTicks());
        int radius = 3 + charge / 8;
        Vec3 eye = player.getEyePosition();
        Vec3 reach = eye.add(player.getLookAngle().scale(16));
        var hit = world.clip(new ClipContext(eye, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        BlockPos center = hit.getType() == HitResult.Type.BLOCK
                ? hit.getBlockPos().relative(hit.getDirection()) : player.blockPosition();

        ItemStack pattern = player.getOffhandItem();
        BlockState patternState = pattern.getItem() instanceof BlockItem item ? item.getBlock().defaultBlockState() : null;
        if (patternState != null && !patternState.is(BlockTags.SMALL_FLOWERS)) patternState = null;

        var candidates = new ArrayList<BlockPos>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                BlockPos column = center.offset(dx, 0, dz);
                if (!world.hasChunkAt(column)) continue;
                for (int dy = 1; dy >= -2; dy--) {
                    BlockPos spot = column.offset(0, dy, 0);
                    if (world.isOutsideBuildHeight(spot) || !world.getWorldBorder().isWithinBounds(spot)
                            || !world.mayInteract(player, spot) || !world.isEmptyBlock(spot)) continue;
                    if (world.getBlockState(spot.below()).is(BlockTags.DIRT)) {
                        candidates.add(spot);
                        break;
                    }
                }
            }
        }

        int placed = 0;
        int budget = 10 + charge;
        for (int n = candidates.size(); n > 0 && placed < budget; n--) {
            if (patternState != null && pattern.isEmpty()) break;
            Collections.swap(candidates, n - 1, world.getRandom().nextInt(n));
            BlockPos pos = candidates.get(n - 1);
            BlockState flower = patternState != null ? patternState : FLOWERS.get(world.getRandom().nextInt(FLOWERS.size())).defaultBlockState();
            if (flower.canSurvive(world, pos) && plant(world, player, pos, flower)) {
                if (patternState != null && !player.isCreative()) pattern.shrink(1);
                placed++;
            }
        }

        if (placed == 0) {
            player.displayClientMessage(Component.translatable("message.frieren_magic.flower.no_ground"), true);
            return;
        }

        Vec3 effect = Vec3.atBottomCenterOf(center);
        ModNetworking.sendSpellVfx(world, getId(), effect, effect, radius, 20);
        world.sendParticles(ParticleTypes.CHERRY_LEAVES, effect.x, effect.y + 0.8, effect.z,
                32, radius * 0.55, 0.35, radius * 0.55, 0.02);
        world.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
        player.displayClientMessage(Component.translatable("message.frieren_magic.flower.planted", placed), true);
    }

    private static boolean plant(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState flower) {
        if (!level.isEmptyBlock(pos)) return false;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        // Notify protection listeners before publishing this placement to neighboring blocks and clients.
        if (!level.setBlock(pos, flower, Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE)) return false;
        if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
            before.restore(Block.UPDATE_ALL);
            return false;
        }
        level.sendBlockUpdated(pos, before.getState(), flower, Block.UPDATE_CLIENTS);
        level.updateNeighborsAt(pos, flower.getBlock());
        return true;
    }
}
