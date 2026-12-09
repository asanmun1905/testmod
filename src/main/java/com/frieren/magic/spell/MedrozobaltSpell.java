package com.frieren.magic.spell;

import com.frieren.magic.network.ModNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Medrozobalt (Magia demoníaca que convierte ataques en torbellinos oscuros con núcleos cian).
 */
public class MedrozobaltSpell implements Spell {

    @Override
    public String getId() {
        return "medrozobalt";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.medrozobalt");
    }

    @Override
    public float getManaCost() {
        return 52.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 6;
    }

    @Override
    public int getMaxChargeTicks() {
        return 35;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 reach = eyePos.add(look.scale(16.0));
        BlockHitResult hit = serverLevel.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 center = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation().subtract(look.scale(1.0)) : eyePos.add(look.scale(10.0));

        MedrozobaltManager.spawnVortex(player, serverLevel, center, look);
        ModNetworking.sendSpellVfx(serverLevel, "medrozobalt", center, center.add(look.scale(10.0)), 5.4f, 32);

        serverLevel.playSound(null, center.x, center.y, center.z,
                SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.8f, 0.68f);
        serverLevel.playSound(null, center.x, center.y, center.z,
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 2.0f, 0.78f);
    }
}
