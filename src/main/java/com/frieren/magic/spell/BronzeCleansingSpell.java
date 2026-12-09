package com.frieren.magic.spell;

import com.frieren.magic.mana.WizardProfileData;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Zanbel (el hechizo de Cleanser de óxido / limpieza de cobre de Himmel).
 * También conocido como "Hechizo de Limpieza de Bronce".
 * Elimina la oxidación de todos los bloques de cobre en un radio de 6 bloques.
 * Canónico: Himmel usaba este hechizo para limpiar su estatua y objetos de cobre.
 * En el mod: referenciado como "Rust Clean" (ya implementado), aquí añadimos la
 * versión mejorada "Gran Hechizo de Limpieza" (área mayor, también limpia musgo).
 */
public class BronzeCleansingSpell implements Spell {

    @Override
    public String getId() {
        return "bronze_cleansing";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.bronze_cleansing");
    }

    @Override
    public float getManaCost() {
        return 15.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 10;
    }

    @Override
    public int getMaxChargeTicks() {
        return 40;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        // Radio basado en maestría
        var profile = player.getData(ModAttachments.PROFILE);
        int masteryLevel = profile.getSpellMasteryLevel("bronze_cleansing");
        int radius = 4 + masteryLevel * 2; // 6, 8, o 10 según maestría

        int cleaned = 0;
        BlockPos center = player.blockPosition();

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x*x + y*y + z*z > radius*radius) continue;

                    BlockPos pos = center.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);

                    // Limpiar oxidación del cobre
                    BlockState cleaned_state = tryCleanCopperBlock(state);
                    if (cleaned_state != null) {
                        level.setBlock(pos, cleaned_state, 3);
                        // Partícula de limpieza mágica
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.WAX_ON,
                                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                                3, 0.3, 0.3, 0.3, 0.05
                        );
                        cleaned++;
                    }

                    // Limpiar musgo (Moss → Stone, Mossy Cobble → Cobble)
                    if (state.is(Blocks.MOSS_BLOCK)) {
                        level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                        cleaned++;
                    } else if (state.is(Blocks.MOSSY_COBBLESTONE)) {
                        level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                        cleaned++;
                    } else if (state.is(Blocks.MOSSY_STONE_BRICKS)) {
                        level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), 3);
                        cleaned++;
                    }
                }
            }
        }

        // Sonido de limpieza mágica y VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "bronze_cleansing", player.position(), player.position(), (float) radius, 16
        );
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.0f, 1.5f);

        // Partículas mágicas en el jugador
        serverLevel.sendParticles(
                net.minecraft.core.particles.ParticleTypes.GLOW,
                player.getX(), player.getY() + 1.0, player.getZ(),
                20, 0.5, 0.5, 0.5, 0.1
        );

        if (cleaned > 0) {
            player.displayClientMessage(
                    Component.literal("§b[Hechizo de Limpieza: §f" + cleaned + " bloques restaurados§b]"), true);
            profile.addSpellXp("bronze_cleansing", 15 + cleaned / 2);
            player.setData(ModAttachments.PROFILE, profile);
        } else {
            player.displayClientMessage(
                    Component.literal("§7[No hay bloques oxidados en el área]"), true);
        }
    }

    private BlockState tryCleanCopperBlock(BlockState state) {
        // Mapeo de oxidación a su versión limpia
        if (state.is(Blocks.OXIDIZED_COPPER)) return Blocks.COPPER_BLOCK.defaultBlockState();
        if (state.is(Blocks.WEATHERED_COPPER)) return Blocks.COPPER_BLOCK.defaultBlockState();
        if (state.is(Blocks.EXPOSED_COPPER)) return Blocks.COPPER_BLOCK.defaultBlockState();
        if (state.is(Blocks.OXIDIZED_CUT_COPPER)) return Blocks.CUT_COPPER.defaultBlockState();
        if (state.is(Blocks.WEATHERED_CUT_COPPER)) return Blocks.CUT_COPPER.defaultBlockState();
        if (state.is(Blocks.EXPOSED_CUT_COPPER)) return Blocks.CUT_COPPER.defaultBlockState();
        if (state.is(Blocks.OXIDIZED_CUT_COPPER_STAIRS)) return Blocks.CUT_COPPER_STAIRS.defaultBlockState();
        if (state.is(Blocks.WEATHERED_CUT_COPPER_STAIRS)) return Blocks.CUT_COPPER_STAIRS.defaultBlockState();
        if (state.is(Blocks.EXPOSED_CUT_COPPER_STAIRS)) return Blocks.CUT_COPPER_STAIRS.defaultBlockState();
        if (state.is(Blocks.OXIDIZED_CUT_COPPER_SLAB)) return Blocks.CUT_COPPER_SLAB.defaultBlockState();
        if (state.is(Blocks.WEATHERED_CUT_COPPER_SLAB)) return Blocks.CUT_COPPER_SLAB.defaultBlockState();
        if (state.is(Blocks.EXPOSED_CUT_COPPER_SLAB)) return Blocks.CUT_COPPER_SLAB.defaultBlockState();
        return null;
    }
}
