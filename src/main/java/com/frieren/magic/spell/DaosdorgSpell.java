package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.network.ModNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Daosdorg (Magia que convierte el viento en fuego infernal - Denken).
 * Si hay un tornado de Waldgose activo cerca, lo enciende en una tormenta de fuego colosal.
 * Si se lanza sin Waldgose activo, desata un vórtice de fuego infernal en el punto apuntado.
 */
public class DaosdorgSpell implements Spell {

    @Override
    public String getId() {
        return "daosdorg";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.daosdorg");
    }

    @Override
    public float getManaCost() {
        return 48.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 6;
    }

    @Override
    public int getMaxChargeTicks() {
        return 40;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        int ignitedCount = WaldgoseTornadoManager.igniteNear(player, serverLevel, eyePos, look, 38.0);
        if (ignitedCount > 0) {
            player.displayClientMessage(Component.literal("§6[Daosdorg] §eEl viento de Waldgose arde en fuego infernal."), true);
        }

        // Además proyecta una oleada / vórtice ígneo sobre el punto apuntado del suelo
        Vec3 targetGround = WaldgoseTornadoManager.findAimGroundPos(serverLevel, player, eyePos, look, 26.0);
        double radius = ignitedCount > 0 ? 4.5 : 6.0;
        AABB fireArea = new AABB(
                targetGround.x - radius, targetGround.y - 1.5, targetGround.z - radius,
                targetGround.x + radius, targetGround.y + 10.0, targetGround.z + radius
        );

        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, fireArea,
                e -> e.isAlive() && e != player);
        float dmg = ignitedCount > 0 ? 16.0f : 24.0f;
        for (LivingEntity target : targets) {
            if (target.position().distanceTo(targetGround) <= radius + 3.0) {
                target.setRemainingFireTicks(120);
                MagicPractice.hit(player, target, serverLevel.damageSources().inFire(), dmg);
                Vec3 lift = target.position().subtract(targetGround);
                Vec3 horiz = new Vec3(lift.x, 0, lift.z);
                if (horiz.lengthSqr() > 1e-4) horiz = horiz.normalize();
                target.setDeltaMovement(horiz.x * 0.75, 0.75, horiz.z * 0.75);
                target.hasImpulse = true;
            }
        }

        serverLevel.sendParticles(ParticleTypes.FLAME, targetGround.x, targetGround.y + 1.5, targetGround.z,
                55, 2.4, 2.5, 2.4, 0.12);
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, targetGround.x, targetGround.y + 2.5, targetGround.z,
                25, 2.0, 2.8, 2.0, 0.05);

        ModNetworking.sendSpellVfx(serverLevel, "daosdorg", targetGround, targetGround.add(0, 12.0, 0), (float) radius, 36);
        serverLevel.playSound(null, targetGround.x, targetGround.y, targetGround.z,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.6f, 0.65f);
        serverLevel.playSound(null, targetGround.x, targetGround.y, targetGround.z,
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2.0f, 0.75f);
    }
}
