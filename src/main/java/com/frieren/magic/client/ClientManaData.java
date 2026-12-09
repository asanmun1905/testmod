package com.frieren.magic.client;

public class ClientManaData {
    private static float currentMana = 100.0f;
    private static float maxMana = 100.0f;
    private static boolean suppressing = false;

    public static void update(float current, float max, boolean isSuppressing) {
        currentMana = current;
        maxMana = max;
        suppressing = isSuppressing;
    }

    public static float getCurrentMana() {
        return currentMana;
    }

    public static float getMaxMana() {
        return maxMana;
    }

    public static boolean isSuppressing() {
        return suppressing;
    }
}
