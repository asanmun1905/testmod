package com.frieren.magic.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Random;

public class FlowerBedSpell implements Spell {
    private static final BlockState[] FLOWERS = new BlockState[]{
            Blocks.BLUE_ORCHID.defaultBlockState(), // Orquídea azul (la flor de la luna azul de Himmel)
            Blocks.POPPY.defaultBlockState(),
            Blocks.DANDELION.defaultBlockState(),
            Blocks.ALLIUM.defaultBlockState(),
            Blocks.AZURE_BLUET.defaultBlockState(),
            Blocks.CORNFLOWER.defaultBlockState(),
            Blocks.LILY_OF_THE_VALLEY.defaultBlockState(),
            Blocks.SHORT_GRASS.defaultBlockState()
    };

    @Override
    public String getId() {
        return "flower_bed";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.flower_bed");
    }

    @Override
    public float getManaCost() {
        return 15.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 5;
    }

    @Override
    public int getMaxChargeTicks() {
        return 25;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        BlockPos center = player.blockPosition();
        int radius = 6;
        Random random = new Random();
        int flowersSpawned = 0;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    BlockPos groundPos = center.offset(dx, 0, dz);

                    // Buscar el bloque de superficie adecuado
                    for (int dy = 2; dy >= -2; dy--) {
                        BlockPos checkPos = groundPos.offset(0, dy, 0);
                        BlockPos below = checkPos.below();

                        if (serverLevel.isEmptyBlock(checkPos) &&
                                (serverLevel.getBlockState(below).is(Blocks.GRASS_BLOCK) || serverLevel.getBlockState(below).is(Blocks.DIRT))) {

                            BlockState flowerState = FLOWERS[random.nextInt(FLOWERS.length)];
                            serverLevel.setBlockAndUpdate(checkPos, flowerState);
                            flowersSpawned++;
                            break;
                        }
                    }
                }
            }
        }

        // Curar levemente y bendecir a seres pacíficos y aliados cercanos
        AABB area = new AABB(center).inflate(radius);
        List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(LivingEntity.class, area);
        for (LivingEntity e : nearby) {
            e.heal(4.0f); // 2 corazones
        }

        // Partículas mágicas de pétalos y alegría + VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "flower_bed", player.position(), player.position(), (float) radius, 20
        );
        for (int i = 0; i < 40; i++) {
            double px = center.getX() + (random.nextDouble() - 0.5) * (radius * 2);
            double py = center.getY() + random.nextDouble() * 2.0;
            double pz = center.getZ() + (random.nextDouble() - 0.5) * (radius * 2);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, px, py, pz, 1, 0.1, 0.1, 0.1, 0.05);
            serverLevel.sendParticles(ParticleTypes.CHERRY_LEAVES, px, py, pz, 1, 0.2, 0.2, 0.2, 0.02);
        }

        // Sonido de carillón de Frieren y Himmel
        serverLevel.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.4f);
        serverLevel.playSound(null, center, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0f, 1.6f);

        player.displayClientMessage(Component.literal("§a❀ 'La magia para crear un campo de flores... la favorita de Himmel.'"), true);
    }
}
