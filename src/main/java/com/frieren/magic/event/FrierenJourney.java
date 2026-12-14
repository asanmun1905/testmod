package com.frieren.magic.event;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.mana.WizardProfileData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class FrierenJourney {
    private static final ResourceLocation FIRST_CLASS = id("journey/first_class");
    private static final ResourceLocation STUDY = id("journey/first_study");

    private FrierenJourney() {}

    public static void onProfileSynced(ServerPlayer player, WizardProfileData profile) {
        if (profile.getRank().ordinal() >= WizardProfileData.MageRank.FIRST_CLASS.ordinal()) {
            award(player, FIRST_CLASS, "reach_first_class");
        }
    }

    public static void onWrenPulse(ServerPlayer player) {
        award(player, id("journey/wren"), "mana_pulse");
    }

    public static void onStudyCompleted(ServerPlayer player) {
        award(player, STUDY, "study_spell");
    }

    private static void award(ServerPlayer player, ResourceLocation id, String criterion) {
        var advancement = player.serverLevel().getServer().getAdvancements().get(id);
        if (advancement != null) player.getAdvancements().award(advancement, criterion);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, path);
    }
}
