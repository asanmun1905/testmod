package com.frieren.magic.client;

import java.util.ArrayList;
import java.util.List;

public class ClientWizardData {
    private static String race = "HUMAN";
    private static int totalXp = 0;
    private static String rank = "Mago Aprendiz";
    private static final List<String> unlockedSpells = new ArrayList<>();
    private static final List<String> equippedSpells = new ArrayList<>();
    private static String selectedSpell = "zoltraak";
    private static int maxSlots = 5;

    static {
        unlockedSpells.add("zoltraak");
        equippedSpells.add("zoltraak");
    }

    public static void update(String r, int xp, String rk, List<String> unlocked, List<String> equipped, String selected, int slots) {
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
