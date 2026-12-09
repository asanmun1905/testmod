package com.frieren.magic.mana;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class ManaData {
    public static final float DEFAULT_MAX_MANA = 100.0f;
    // Tasa base de regeneración rápida: 3.5 MP por segundo (0.175f por tick)
    public static final float BASE_REGEN_RATE = 3.5f;

    private float currentMana;
    private float maxMana;
    private boolean suppressing;
    private int castTicks;

    public static final Codec<ManaData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.FLOAT.fieldOf("current_mana").forGetter(ManaData::getCurrentMana),
                    Codec.FLOAT.fieldOf("max_mana").forGetter(ManaData::getMaxMana),
                    Codec.BOOL.fieldOf("suppressing").forGetter(ManaData::isSuppressing),
                    Codec.INT.fieldOf("cast_ticks").forGetter(ManaData::getCastTicks)
            ).apply(instance, ManaData::new)
    );

    public ManaData() {
        this(DEFAULT_MAX_MANA, DEFAULT_MAX_MANA, false, 0);
    }

    public ManaData(float currentMana, float maxMana, boolean suppressing, int castTicks) {
        this.currentMana = Math.max(0, Math.min(currentMana, maxMana));
        this.maxMana = maxMana;
        this.suppressing = suppressing;
        this.castTicks = castTicks;
    }

    public float getCurrentMana() {
        return currentMana;
    }

    public float getMaxMana() {
        return maxMana;
    }

    public void setMaxMana(float maxMana) {
        this.maxMana = Math.max(10.0f, maxMana);
        if (this.currentMana > this.maxMana) {
            this.currentMana = this.maxMana;
        }
    }

    public boolean isSuppressing() {
        return suppressing;
    }

    public int getCastTicks() {
        return castTicks;
    }

    public void setCastTicks(int castTicks) {
        this.castTicks = castTicks;
    }

    public void toggleSuppressing() {
        this.suppressing = !this.suppressing;
    }

    public void setSuppressing(boolean suppressing) {
        this.suppressing = suppressing;
    }

    public boolean consumeMana(float amount) {
        if (this.currentMana >= amount) {
            this.currentMana -= amount;
            return true;
        }
        return false;
    }

    public void addMana(float amount) {
        this.currentMana = Math.min(this.maxMana, this.currentMana + amount);
    }

    public void increaseMaxMana(float amount) {
        this.maxMana += amount;
    }

    public void tickRegen(boolean isMoving) {
        tickRegen(isMoving, 1.0f);
    }

    /**
     * Ticking de regeneración de maná dinámico.
     * Escala con multiplicador de raza y rango.
     * Si está quieto (meditando), regenera al doble (+100%).
     * Si suprime maná, la recuperación se reduce para contener el flujo mágico.
     */
    public void tickRegen(boolean isMoving, float multiplier) {
        float effectiveRegen = (BASE_REGEN_RATE * Math.max(0.1f, multiplier)) / 20.0f; // Por tick

        if (suppressing) {
            effectiveRegen *= 0.2f; // Reducción al contener el maná
        } else if (!isMoving) {
            effectiveRegen *= 2.0f; // Bonificación de concentración en reposo (meditación)
        }

        addMana(effectiveRegen);
    }

    public ManaData copy() {
        return new ManaData(this.currentMana, this.maxMana, this.suppressing, this.castTicks);
    }
}
