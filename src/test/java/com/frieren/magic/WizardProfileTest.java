package com.frieren.magic;

import com.frieren.magic.mana.WizardProfileData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class WizardProfileTest {

    private WizardProfileData profile;

    @BeforeEach
    void setUp() {
        profile = new WizardProfileData();
    }

    @Test
    @DisplayName("El perfil inicial debe conocer y tener equipado Zoltraak por defecto")
    void testInitialProfile() {
        assertEquals(WizardProfileData.Race.HUMAN, profile.getRace());
        assertEquals(WizardProfileData.MageRank.APPRENTICE, profile.getRank());
        assertEquals(5, profile.getMaxSpellSlots());
        assertTrue(profile.hasUnlockedSpell("zoltraak"));
        assertTrue(profile.getEquippedSpells().contains("zoltraak"));
        assertEquals("zoltraak", profile.getSelectedSpell());
    }

    @Test
    @DisplayName("Desbloquear un hechizo debe equiparlo automáticamente si hay ranuras libres")
    void testUnlockSpellEquipsAutomatically() {
        profile.unlockSpell("judradjim");
        assertTrue(profile.hasUnlockedSpell("judradjim"));
        assertTrue(profile.getEquippedSpells().contains("judradjim"));
        assertEquals(2, profile.getEquippedSpells().size());
    }

    @Test
    @DisplayName("Un grimorio otorga su bonificación una sola vez")
    void testGrimoireStudyRewardsFirstUnlockOnly() {
        assertFalse(profile.completeGrimoireStudy("zoltraak"));
        assertTrue(profile.completeGrimoireStudy("judradjim"));
        assertFalse(profile.completeGrimoireStudy("judradjim"));
        assertTrue(profile.hasUnlockedSpell("judradjim"));
        assertTrue(profile.getEquippedSpells().contains("judradjim"));
        assertEquals(50, profile.getTotalMagicXp());
    }

    @Test
    @DisplayName("La magia defensiva debe ser innata y NO ocupar ranura ordinaria")
    void testDefensiveBarrierNotInSlots() {
        profile.unlockSpell("defensive_barrier");
        assertTrue(profile.hasUnlockedSpell("defensive_barrier"));
        assertFalse(profile.getEquippedSpells().contains("defensive_barrier"),
                "La magia defensiva debe estar reservada exclusivamente para la tecla [G] y no ocupar ranura");
    }

    @Test
    @DisplayName("El rango del mago debe aumentar según la XP acumulada y otorgar más ranuras, maná máximo y regeneración")
    void testRankProgressionAndSlots() {
        assertEquals(5, profile.getMaxSpellSlots());
        assertEquals(100.0f, profile.calculateMaxMana()); // Humano Base
        assertEquals(1.0f, profile.getEffectiveManaRegenMultiplier());

        // Sumar XP para Tercer Rango (500 XP)
        profile.addSpellXp("zoltraak", 600);
        assertEquals(WizardProfileData.MageRank.THIRD_CLASS, profile.getRank());
        assertEquals(6, profile.getMaxSpellSlots());
        assertEquals(150.0f, profile.calculateMaxMana()); // +50 MP
        assertEquals(1.5f, profile.getEffectiveManaRegenMultiplier());

        // Sumar XP para Segundo Rango (2000 XP)
        profile.addSpellXp("zoltraak", 1500);
        assertEquals(WizardProfileData.MageRank.SECOND_CLASS, profile.getRank());
        assertEquals(7, profile.getMaxSpellSlots());
        assertEquals(250.0f, profile.calculateMaxMana()); // +150 MP
        assertEquals(2.2f, profile.getEffectiveManaRegenMultiplier());

        // Gran Mago (25000 XP)
        profile.addSpellXp("zoltraak", 23000);
        assertEquals(WizardProfileData.MageRank.GREAT_MAGE, profile.getRank());
        assertEquals(10, profile.getMaxSpellSlots());
        assertEquals(900.0f, profile.calculateMaxMana()); // +800 MP
        assertEquals(5.0f, profile.getEffectiveManaRegenMultiplier());
    }

    @Test
    @DisplayName("No se puede desequipar el último hechizo restante")
    void testCannotUnequipLastSpell() {
        assertEquals(1, profile.getEquippedSpells().size());
        boolean removed = profile.unequipSpell("zoltraak");
        assertFalse(removed, "El jugador debe mantener al menos 1 hechizo equipado");
        assertEquals(1, profile.getEquippedSpells().size());
    }

    @Test
    @DisplayName("Equipar y desequipar hechizos respeta el límite de ranuras")
    void testEquipUnequipSlots() {
        profile.unlockSpell("spell_1");
        profile.unlockSpell("spell_2");
        profile.unlockSpell("spell_3");
        profile.unlockSpell("spell_4");
        // Ahora hay 5 equipados: zoltraak, spell_1, spell_2, spell_3, spell_4 (máximo 5 para Aprendiz)
        assertEquals(5, profile.getEquippedSpells().size());

        profile.unlockSpell("spell_5");
        assertTrue(profile.hasUnlockedSpell("spell_5"));
        // spell_5 no cabe en las ranuras automáticamente
        assertFalse(profile.getEquippedSpells().contains("spell_5"));

        // Desequipar spell_1
        boolean unequipped = profile.unequipSpell("spell_1");
        assertTrue(unequipped);
        assertEquals(4, profile.getEquippedSpells().size());

        // Equipar spell_5 ahora sí cabe
        boolean equipped = profile.equipSpell("spell_5");
        assertTrue(equipped);
        assertEquals(5, profile.getEquippedSpells().size());
        assertTrue(profile.getEquippedSpells().contains("spell_5"));
    }

    @Test
    void swapsKeepSlotOrderAcrossSave() {
        profile.unlockSpell("jilwer");
        profile.unlockSpell("doom");
        assertTrue(profile.swapSelected("zoltraak", "doom"));
        assertEquals(java.util.List.of("doom", "jilwer", "zoltraak"), profile.getEquippedSpells());
        assertFalse(profile.swapSelected("zoltraak", "jilwer"));
        profile.unlockSpell("flight");
        assertFalse(profile.swapSelected("doom", "flight"));
        assertFalse(profile.swapSelected("doom", "unknown"));
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var saved = WizardProfileData.CODEC.encodeStart(ops, profile).getOrThrow();
        var copy = WizardProfileData.CODEC.parse(ops, saved).getOrThrow();
        assertEquals(profile.getEquippedSpells(), copy.getEquippedSpells());
        assertEquals("doom", copy.getSelectedSpell());
    }

    @Test
    void rankDowngradePreservesKnowledgeAndAllowsReplacement() {
        profile.setTotalMagicXp(25000);
        for (int i = 1; i <= 9; i++) profile.unlockSpell("spell_" + i);
        profile.setSelectedSpell("spell_9");
        profile.setTotalMagicXp(0);
        assertEquals(5, profile.getEquippedSpells().size());
        assertEquals("zoltraak", profile.getSelectedSpell());
        assertTrue(profile.swapSelected("zoltraak", "spell_9"));
        assertTrue(profile.hasUnlockedSpell("zoltraak"));
        assertEquals("spell_9", profile.getEquippedSpells().getFirst());
        assertEquals(5, profile.getEquippedSpells().size());
    }

    @Test
    void repairsLegacySlots() {
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var saved = WizardProfileData.CODEC.encodeStart(ops, profile).getOrThrow().getAsJsonObject();
        saved.getAsJsonArray("unlocked_spells").remove(0);
        saved.add("equipped_spells", com.google.gson.JsonParser.parseString(
                "[\"doom\",\"flight\",\"defensive_barrier\"]"));
        saved.addProperty("selected_spell", "doom");
        var copy = WizardProfileData.CODEC.parse(ops, saved).getOrThrow();
        assertEquals(java.util.List.of("zoltraak"), copy.getEquippedSpells());
        assertTrue(copy.hasUnlockedSpell(copy.getSelectedSpell()));
        assertFalse(copy.hasUnlockedSpell("doom"));
    }

    @Test
    void masteryThresholdsAndXpCeiling() {
        assertEquals(1, WizardProfileData.masteryLevel(299));
        assertEquals(2, WizardProfileData.masteryLevel(300));
        assertEquals(2, WizardProfileData.masteryLevel(999));
        assertEquals(3, WizardProfileData.masteryLevel(1000));
        profile.addSpellXp("zoltraak", Integer.MAX_VALUE);
        profile.addSpellXp("zoltraak", 20);
        assertEquals(Integer.MAX_VALUE, profile.getTotalMagicXp());
        assertEquals(Integer.MAX_VALUE, profile.getSpellXp("zoltraak"));
    }
}
