package com.frieren.magic.spell;

import com.frieren.magic.ModConfig;
import com.frieren.magic.mana.WizardProfileData;
import com.frieren.magic.registry.ModAttachments;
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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DoomSpell implements Spell {

    private static final Map<UUID, Long> COOLDOWN_UNTIL_MS = new ConcurrentHashMap<>();

    @Override
    public String getId() {
        return "doom";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.doom");
    }

    @Override
    public float getManaCost() {
        return ModConfig.DOOM_MANA_COST.get().floatValue();
    }

    @Override
    public int getMinChargeTicks() {
        return 0;
    }

    @Override
    public int getMaxChargeTicks() {
        return 0;
    }

    @Override
    public boolean isSustained() {
        return false;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        WizardProfileData profile = player.getData(ModAttachments.PROFILE);
        if (profile.getRank() != WizardProfileData.MageRank.GREAT_MAGE) {
            player.displayClientMessage(Component.literal("§c[Doom] Requiere el rango Gran Mago de la Era Mítica."), true);
            return;
        }

        if (DoomManager.hasActiveFor(player.getUUID())) {
            player.displayClientMessage(Component.literal("§c[Doom] Ya tienes un Doom activo."), true);
            return;
        }

        double cdSec = ModConfig.DOOM_COOLDOWN_SEC.get();
        if (cdSec > 0.01) {
            long now = System.currentTimeMillis();
            long until = COOLDOWN_UNTIL_MS.getOrDefault(player.getUUID(), 0L);
            if (now < until) {
                long rem = Math.max(1L, (until - now) / 1000L);
                player.displayClientMessage(Component.literal("§c[Doom] Enfriamiento restante: " + rem + "s"), true);
                return;
            }
            COOLDOWN_UNTIL_MS.put(player.getUUID(), now + Math.round(cdSec * 1000.0));
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();
        double handSign = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;

        // Nace muy pequeño en la mano del lanzador y sube alto hacia el cielo
        Vec3 handPos = eye.add(look.scale(0.85)).add(right.scale(handSign * 0.34)).add(up.scale(-0.18));
        Vec3 skyTarget = eye.add(look.scale(28.0)).add(0.0, 48.0, 0.0);

        DoomManager.spawn(player, serverLevel, handPos, skyTarget);
        serverLevel.playSound(null, handPos.x, handPos.y, handPos.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.5f, 0.35f);
    }
}
