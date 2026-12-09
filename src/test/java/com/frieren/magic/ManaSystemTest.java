package com.frieren.magic;

import com.frieren.magic.mana.ManaData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ManaSystemTest {

    private ManaData manaData;

    @BeforeEach
    void setUp() {
        manaData = new ManaData();
    }

    @Test
    @DisplayName("El maná inicial debe ser igual al maná máximo por defecto")
    void testInitialMana() {
        assertEquals(100.0f, manaData.getCurrentMana());
        assertEquals(100.0f, manaData.getMaxMana());
        assertFalse(manaData.isSuppressing());
    }

    @Test
    @DisplayName("El consumo de maná debe decrementar correctamente y no permitir saldo negativo")
    void testConsumeMana() {
        boolean success = manaData.consumeMana(30.0f);
        assertTrue(success);
        assertEquals(70.0f, manaData.getCurrentMana());

        boolean overspend = manaData.consumeMana(80.0f);
        assertFalse(overspend);
        assertEquals(70.0f, manaData.getCurrentMana());
    }

    @Test
    @DisplayName("La meditación (estar quieto) debe regenerar maná más rápido que en movimiento")
    void testManaRegenMeditation() {
        manaData.consumeMana(50.0f); // Baja a 50
        float manaBefore = manaData.getCurrentMana();

        // 20 ticks quieto (1 segundo de meditación)
        for (int i = 0; i < 20; i++) {
            manaData.tickRegen(false); // isMoving = false
        }
        float stillRegen = manaData.getCurrentMana() - manaBefore;

        // Reset a 50
        manaData = new ManaData(50.0f, 100.0f, false, 0);
        for (int i = 0; i < 20; i++) {
            manaData.tickRegen(true); // isMoving = true
        }
        float movingRegen = manaData.getCurrentMana() - 50.0f;

        assertTrue(stillRegen > movingRegen, "Estar quieto meditando debe regenerar significativamente más maná");
    }

    @Test
    @DisplayName("La supresión de maná debe alternar de estado y reducir la regeneración")
    void testManaSuppression() {
        assertFalse(manaData.isSuppressing());
        manaData.toggleSuppressing();
        assertTrue(manaData.isSuppressing());

        manaData = new ManaData(50.0f, 100.0f, true, 0);
        for (int i = 0; i < 20; i++) {
            manaData.tickRegen(false);
        }
        float suppressedRegen = manaData.getCurrentMana() - 50.0f;

        ManaData normalData = new ManaData(50.0f, 100.0f, false, 0);
        for (int i = 0; i < 20; i++) {
            normalData.tickRegen(false);
        }
        float normalRegen = normalData.getCurrentMana() - 50.0f;

        // La regeneración bajo supresión debe ser menor al 30% de la regeneración normal
        assertTrue(suppressedRegen < normalRegen * 0.3f, "Ocultar el maná debe restringir el flujo de regeneración");
    }

    @Test
    @DisplayName("El multiplicador de regeneración por rango debe aumentar la tasa de recuperación")
    void testMultiplierRegen() {
        ManaData baseData = new ManaData(50.0f, 1000.0f, false, 0);
        ManaData rankData = new ManaData(50.0f, 1000.0f, false, 0);

        for (int i = 0; i < 20; i++) {
            baseData.tickRegen(false, 1.0f);
            rankData.tickRegen(false, 3.2f); // Multiplicador de Primer Rango
        }

        float baseRegen = baseData.getCurrentMana() - 50.0f;
        float rankRegen = rankData.getCurrentMana() - 50.0f;

        assertTrue(rankRegen > baseRegen * 3.0f, "Un rango mayor debe regenerar maná sustancialmente más rápido");
    }
}
