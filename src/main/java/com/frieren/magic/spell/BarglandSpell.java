package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class BarglandSpell implements Spell {
    @Override
    public String getId() {
        return "bargland";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.bargland");
    }

    @Override
    public float getManaCost() {
        return 34.0f;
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

        Vec3 eyePos = player.getEyePosition();
        Vec3 reach = eyePos.add(player.getLookAngle().scale(32.0));
        BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

        Vec3 targetPos = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;
        BlockPos centerBlock = BlockPos.containing(targetPos);

        // 1. Área de impacto tectónico de Bargland
        float radius = 5.0f;
        AABB impactArea = new AABB(centerBlock).inflate(radius);

        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, impactArea, e -> e != player);
        for (LivingEntity target : targets) {
            // Empalar y lanzar hacia arriba con violencia de roca
            target.setDeltaMovement(new Vec3(0, 1.25, 0));
            MagicPractice.hit(player, target, serverLevel.damageSources().fallingBlock(player), 24.0f);
            target.hasImpulse = true;
        }

        // 2. Partículas tectónicas de ruptura de roca
        BlockParticleOption stoneParticle = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
        BlockParticleOption dirtParticle = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());

        for (int i = 0; i < 50; i++) {
            double rx = targetPos.x + (serverLevel.random.nextDouble() - 0.5) * (radius * 1.5);
            double rz = targetPos.z + (serverLevel.random.nextDouble() - 0.5) * (radius * 1.5);
            double ry = targetPos.y + serverLevel.random.nextDouble() * 2.0;

            serverLevel.sendParticles(stoneParticle, rx, ry, rz, 2, 0.2, 0.4, 0.2, 0.15);
            serverLevel.sendParticles(dirtParticle, rx, ry, rz, 2, 0.2, 0.3, 0.2, 0.1);
        }
        serverLevel.sendParticles(ParticleTypes.EXPLOSION, targetPos.x, targetPos.y + 0.5, targetPos.z, 2, 1.0, 0.5, 1.0, 0);

        // 3. Estruendo telúrico de Richter y VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(serverLevel, "bargland", targetPos, targetPos, radius, 24);
        serverLevel.playSound(null, centerBlock, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 2.5f, 0.6f);
        serverLevel.playSound(null, centerBlock, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 2.0f, 0.8f);
    }
}
