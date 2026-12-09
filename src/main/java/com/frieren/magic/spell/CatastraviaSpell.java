package com.frieren.magic.spell;

import com.frieren.magic.ModConfig;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.mana.WizardProfileData;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CatastraviaSpell implements Spell {

    @Override
    public String getId() {
        return "catastravia";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.catastravia");
    }

    @Override
    public float getManaCost() {
        return 0.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 4;
    }

    @Override
    public int getMaxChargeTicks() {
        return Math.max(20, (int) Math.round(ModConfig.CATASTRAVIA_CHARGE_SEC.get() * 20.0));
    }

    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        // Coste alto repartido por tick (~180 MP durante los 3s de carga y 60 MP/s en ráfaga)
        return Math.max(1.5f, ModConfig.CATASTRAVIA_MANA_COST.get().floatValue() / 60.0f);
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        // Si se soltó antes de entrar en sostenido, no hace nada
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        if (activeTicks == 0) {
            WizardProfileData profile = player.getData(ModAttachments.PROFILE);
            if (profile.getRank() != WizardProfileData.MageRank.GREAT_MAGE) {
                player.stopUsingItem();
                ModNetworking.syncSustainedCast(player, getId(), false);
                player.displayClientMessage(Component.literal("§c[Catastravia] Requiere el rango Gran Mago de la Era Mítica."), true);
                return;
            }

            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.6f, 1.35f);
            CatastraviaManager.startOrTickSustained(player, serverLevel, activeTicks);
        } else {
            CatastraviaManager.startOrTickSustained(player, serverLevel, activeTicks);
        }
    }

    @Override
    public void onReleaseSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        CatastraviaManager.stopForCaster(player);
    }
}
