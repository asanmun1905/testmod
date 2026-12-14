package com.frieren.magic.client;

import com.frieren.magic.mana.WizardProfileData;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

public class ClientWizardData {
    private static String race = "HUMAN";
    private static int totalXp = 0;
    private static String rank = "Mago Aprendiz";
    private static final List<String> unlockedSpells = new ArrayList<>();
    private static final List<String> equippedSpells = new ArrayList<>();
    private static String selectedSpell = "zoltraak";
    private static List<Integer> mastery = List.of(0);
    private static int maxSlots = 5;

    static {
        unlockedSpells.add("zoltraak");
        equippedSpells.add("zoltraak");
    }

    public static void update(String r, int xp, String rk, List<String> unlocked, List<String> equipped, String selected, int slots, List<Integer> xpBySpell) {
        mastery = List.copyOf(xpBySpell);
        race = r;
        totalXp = xp;
        rank = rk;
        unlockedSpells.clear();
        unlockedSpells.addAll(unlocked);
        equippedSpells.clear();
        equippedSpells.addAll(equipped);
        selectedSpell = (selected != null && equippedSpells.contains(selected)) ? selected : (equippedSpells.isEmpty() ? "zoltraak" : equippedSpells.get(0));
        maxSlots = slots;
    }

    public static Component masteryText(String id) {
        int index = unlockedSpells.indexOf(id);
        int xp = index < 0 ? 0 : mastery.get(index);
        int level = WizardProfileData.masteryLevel(xp);
        String progress = level == 3 ? Integer.toString(xp)
                : xp + "/" + (level == 1 ? WizardProfileData.ADEPT_XP : WizardProfileData.MASTER_XP);
        return Component.translatable("tooltip.frieren_magic.mastery." + level, progress);
    }

    public static String getRace() { return race; }
    public static int getTotalXp() { return totalXp; }
    public static String getRank() { return rank; }
    public static List<String> getUnlockedSpells() { return unlockedSpells; }
    public static List<String> getEquippedSpells() { return equippedSpells; }
    public static List<String> getSpells() { return equippedSpells; }
    public static String getSelectedSpell() { return selectedSpell; }
    public static void setSelectedSpell(String spell) { selectedSpell = spell; }
    public static int getMaxSlots() { return maxSlots; }
}
