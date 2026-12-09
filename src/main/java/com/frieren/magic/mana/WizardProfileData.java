package com.frieren.magic.mana;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.*;

public class WizardProfileData {
    public enum Race {
        HUMAN("Humano", 100.0f, 1.0f, 1.2f, 1.0f, 1.5f, 1.0f, 0.0f),
        ELF("Elfo", 250.0f, 1.5f, 0.8f, 0.85f, 1.0f, 1.05f, 0.0f),
        DWARF("Enano", 80.0f, 0.8f, 1.5f, 1.0f, 1.0f, 0.75f, 6.0f),
        DEMON("Demonio", 300.0f, 1.8f, 0.5f, 0.90f, 1.1f, 1.25f, 0.0f);

        private final String displayName;
        private final float baseMaxMana;
        private final float manaRegenMultiplier;
        private final float physicalResistanceMultiplier;
        private final float manaCostMultiplier;
        private final float xpGainMultiplier;
        private final float physicalDamageTakenMultiplier;
        private final float bonusMaxHealth;

        Race(String displayName, float baseMaxMana, float manaRegenMultiplier, float physicalResistanceMultiplier,
             float manaCostMultiplier, float xpGainMultiplier, float physicalDamageTakenMultiplier, float bonusMaxHealth) {
            this.displayName = displayName;
            this.baseMaxMana = baseMaxMana;
            this.manaRegenMultiplier = manaRegenMultiplier;
            this.physicalResistanceMultiplier = physicalResistanceMultiplier;
            this.manaCostMultiplier = manaCostMultiplier;
            this.xpGainMultiplier = xpGainMultiplier;
            this.physicalDamageTakenMultiplier = physicalDamageTakenMultiplier;
            this.bonusMaxHealth = bonusMaxHealth;
        }

        public String getDisplayName() { return displayName; }
        public float getBaseMaxMana() { return baseMaxMana; }
        public float getManaRegenMultiplier() { return manaRegenMultiplier; }
        public float getPhysicalResistanceMultiplier() { return physicalResistanceMultiplier; }
        public float getManaCostMultiplier() { return manaCostMultiplier; }
        public float getXpGainMultiplier() { return xpGainMultiplier; }
        public float getPhysicalDamageTakenMultiplier() { return physicalDamageTakenMultiplier; }
        public float getBonusMaxHealth() { return bonusMaxHealth; }
    }

    public enum MageRank {
        APPRENTICE("Mago Aprendiz", 0, 5, 0.0f, 1.0f),
        THIRD_CLASS("Mago de Tercer Rango", 500, 6, 50.0f, 1.5f),
        SECOND_CLASS("Mago de Segundo Rango", 2000, 7, 150.0f, 2.2f),
        FIRST_CLASS("Mago de Primer Rango", 8000, 8, 350.0f, 3.2f),
        GREAT_MAGE("Gran Mago de la Era Mítica", 25000, 10, 800.0f, 5.0f);

        private final String title;
        private final int requiredTotalXp;
        private final int maxSlots;
        private final float bonusMaxMana;
        private final float regenMultiplier;

        MageRank(String title, int requiredTotalXp, int maxSlots, float bonusMaxMana, float regenMultiplier) {
            this.title = title;
            this.requiredTotalXp = requiredTotalXp;
            this.maxSlots = maxSlots;
            this.bonusMaxMana = bonusMaxMana;
            this.regenMultiplier = regenMultiplier;
        }

        public String getTitle() { return title; }
        public int getRequiredTotalXp() { return requiredTotalXp; }
        public int getMaxSlots() { return maxSlots; }
        public float getBonusMaxMana() { return bonusMaxMana; }
        public float getRegenMultiplier() { return regenMultiplier; }
    }

    private Race race;
    private boolean hasChosenRace;
    private int totalMagicXp;
    private final Set<String> unlockedSpells = new HashSet<>();
    private final List<String> equippedSpells = new ArrayList<>();
    private final Map<String, Integer> spellMasteryXp = new HashMap<>();
    private final Map<String, Integer> spellActiveVariant = new HashMap<>();
    private String selectedSpell = "zoltraak";

    public static final Codec<WizardProfileData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.fieldOf("race").forGetter(data -> data.race.name()),
                    Codec.BOOL.optionalFieldOf("has_chosen_race", false).forGetter(WizardProfileData::hasChosenRace),
                    Codec.INT.fieldOf("total_xp").forGetter(WizardProfileData::getTotalMagicXp),
                    Codec.STRING.listOf().fieldOf("unlocked_spells").forGetter(WizardProfileData::getUnlockedSpellsList),
                    Codec.STRING.listOf().fieldOf("equipped_spells").forGetter(WizardProfileData::getEquippedSpells),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("mastery_xp").forGetter(data -> data.spellMasteryXp),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("variants").forGetter(data -> data.spellActiveVariant),
                    Codec.STRING.fieldOf("selected_spell").forGetter(WizardProfileData::getSelectedSpell)
            ).apply(instance, WizardProfileData::deserialize)
    );

    public WizardProfileData() {
        this.race = Race.HUMAN;
        this.hasChosenRace = false;
        this.totalMagicXp = 0;
        // Zoltraak es magia ordinaria innata
        this.unlockedSpells.add("zoltraak");
        this.equippedSpells.add("zoltraak");
        this.spellMasteryXp.put("zoltraak", 0);
        this.spellActiveVariant.put("zoltraak", 0);
    }

    private static WizardProfileData deserialize(String raceName, boolean hasChosenRace, int totalXp, List<String> spells,
                                                 List<String> equipped,
                                                 Map<String, Integer> mastery, Map<String, Integer> variants, String selected) {
        WizardProfileData data = new WizardProfileData();
        try {
            data.race = Race.valueOf(raceName);
        } catch (Exception e) {
            data.race = Race.HUMAN;
        }
        data.hasChosenRace = hasChosenRace;
        data.totalMagicXp = totalXp;
        data.unlockedSpells.clear();
        data.unlockedSpells.addAll(spells);
        data.equippedSpells.clear();
        for (String eq : equipped) {
            // Filtrar habilidades innatas de ranuras ordinarias
            if (!"defensive_barrier".equals(eq) && !"flight".equals(eq) && !data.equippedSpells.contains(eq)) {
                data.equippedSpells.add(eq);
            }
        }
        if (data.equippedSpells.isEmpty()) {
            data.equippedSpells.add("zoltraak");
        }
        data.spellMasteryXp.clear();
        data.spellMasteryXp.putAll(mastery);
        data.spellActiveVariant.clear();
        data.spellActiveVariant.putAll(variants);
        data.selectedSpell = (selected != null && data.equippedSpells.contains(selected)) ? selected : data.equippedSpells.get(0);
        data.checkRankUnlocks();
        return data;
    }

    public Race getRace() { return race; }
    public void setRace(Race race) { this.race = race; }

    public boolean hasChosenRace() { return hasChosenRace; }
    public void setHasChosenRace(boolean hasChosenRace) { this.hasChosenRace = hasChosenRace; }

    public int getTotalMagicXp() { return totalMagicXp; }
    public void setTotalMagicXp(int totalMagicXp) {
        this.totalMagicXp = Math.max(0, totalMagicXp);
        checkRankUnlocks();
    }

    /**
     * Desbloquea automáticamente habilidades vinculadas a rango (p. ej. Vuelo en Mago de Primer Rango).
     */
    public boolean checkRankUnlocks() {
        if (getRank().ordinal() >= MageRank.FIRST_CLASS.ordinal() && !unlockedSpells.contains("flight")) {
            unlockSpell("flight");
            return true;
        }
        return false;
    }

    public void resetSpellsToDefault() {
        this.unlockedSpells.clear();
        this.equippedSpells.clear();
        this.spellMasteryXp.clear();
        this.spellActiveVariant.clear();
        this.unlockedSpells.add("zoltraak");
        this.equippedSpells.add("zoltraak");
        this.spellMasteryXp.put("zoltraak", 0);
        this.spellActiveVariant.put("zoltraak", 0);
        this.selectedSpell = "zoltraak";
    }

    public MageRank getRank() {
        if (totalMagicXp >= MageRank.GREAT_MAGE.getRequiredTotalXp()) return MageRank.GREAT_MAGE;
        if (totalMagicXp >= MageRank.FIRST_CLASS.getRequiredTotalXp()) return MageRank.FIRST_CLASS;
        if (totalMagicXp >= MageRank.SECOND_CLASS.getRequiredTotalXp()) return MageRank.SECOND_CLASS;
        if (totalMagicXp >= MageRank.THIRD_CLASS.getRequiredTotalXp()) return MageRank.THIRD_CLASS;
        return MageRank.APPRENTICE;
    }

    public int getMaxSpellSlots() {
        return getRank().getMaxSlots();
    }

    public float calculateMaxMana() {
        return race.getBaseMaxMana() + getRank().getBonusMaxMana();
    }

    public float getEffectiveManaRegenMultiplier() {
        return race.getManaRegenMultiplier() * getRank().getRegenMultiplier();
    }

    public boolean hasUnlockedSpell(String spellId) {
        return unlockedSpells.contains(spellId);
    }

    public void unlockSpell(String spellId) {
        unlockedSpells.add(spellId);
        spellMasteryXp.putIfAbsent(spellId, 0);
        spellActiveVariant.putIfAbsent(spellId, 0);
        // La magia defensiva y el vuelo son habilidades innatas que no ocupan ranura de hechizo
        if (!"defensive_barrier".equals(spellId) && !"flight".equals(spellId)) {
            if (equippedSpells.size() < getMaxSpellSlots() && !equippedSpells.contains(spellId)) {
                equippedSpells.add(spellId);
            }
        }
    }

    public boolean completeGrimoireStudy(String spellId) {
        if (hasUnlockedSpell(spellId)) return false;
        unlockSpell(spellId);
        addSpellXp(spellId, 50);
        return true;
    }

    public boolean equipSpell(String spellId) {
        if (!unlockedSpells.contains(spellId) || "defensive_barrier".equals(spellId) || "flight".equals(spellId)) return false;
        if (equippedSpells.contains(spellId)) return true;
        if (equippedSpells.size() >= getMaxSpellSlots()) return false;
        equippedSpells.add(spellId);
        return true;
    }

    public boolean unequipSpell(String spellId) {
        if (equippedSpells.size() <= 1) return false; // Mantener al menos un hechizo equipado
        boolean removed = equippedSpells.remove(spellId);
        if (removed && selectedSpell.equals(spellId)) {
            selectedSpell = equippedSpells.get(0);
        }
        return removed;
    }

    public List<String> getUnlockedSpellsList() {
        return new ArrayList<>(unlockedSpells);
    }

    public List<String> getEquippedSpells() {
        return new ArrayList<>(equippedSpells);
    }

    public int getSpellXp(String spellId) {
        return spellMasteryXp.getOrDefault(spellId, 0);
    }

    public int getSpellMasteryLevel(String spellId) {
        int xp = getSpellXp(spellId);
        if (xp >= 1000) return 3; // Nivel Maestro (ej. Zoltraak Gigante / Domo 360°)
        if (xp >= 300) return 2;  // Nivel Adepto (ej. Ráfaga Rápida de Fern)
        return 1;                // Nivel Básico
    }

    public void addSpellXp(String spellId, int xpGained) {
        int current = spellMasteryXp.getOrDefault(spellId, 0);
        spellMasteryXp.put(spellId, current + xpGained);
        this.totalMagicXp += xpGained;
        checkRankUnlocks();
    }

    public int getSpellVariant(String spellId) {
        return spellActiveVariant.getOrDefault(spellId, 0);
    }

    public void setSpellVariant(String spellId, int variant) {
        spellActiveVariant.put(spellId, variant);
    }

    public String getSelectedSpell() {
        return selectedSpell;
    }

    public void setSelectedSpell(String spellId) {
        if (equippedSpells.contains(spellId)) {
            this.selectedSpell = spellId;
        }
    }
}
