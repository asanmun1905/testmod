package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.network.CastDefensiveBarrierPacket;
import com.frieren.magic.network.CastSpellPacket;
import com.frieren.magic.network.SelectSpellPacket;
import com.frieren.magic.network.ToggleFlightPacket;
import com.frieren.magic.network.ToggleSuppressionPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class ModKeyBindings {
    public static final String KEY_CATEGORY_FRIEREN = "key.categories.frieren_magic";

    // Estado de la tecla de barrera para detectar pulsación Y suelta
    private static boolean wasBarrierKeyDown = false;

    // Magia Defensiva independiente para cualquier mago (por defecto en tecla G)
    public static final KeyMapping CAST_DEFENSIVE_BARRIER = new KeyMapping(
            "key.frieren_magic.cast_defensive_barrier",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            KEY_CATEGORY_FRIEREN
    );

    // Ciclado de hechizos activo en la rueda/lista (tecla R)
    public static final KeyMapping CYCLE_SPELL = new KeyMapping(
            "key.frieren_magic.cycle_spell",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            KEY_CATEGORY_FRIEREN
    );

    // Hechizos bindeados rápidos a teclas dedicadas (Z, X, C)
    public static final KeyMapping QUICK_SPELL_1 = new KeyMapping(
            "key.frieren_magic.quick_spell_1",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            KEY_CATEGORY_FRIEREN
    );

    public static final KeyMapping QUICK_SPELL_2 = new KeyMapping(
            "key.frieren_magic.quick_spell_2",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            KEY_CATEGORY_FRIEREN
    );

    public static final KeyMapping QUICK_SPELL_3 = new KeyMapping(
            "key.frieren_magic.quick_spell_3",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            KEY_CATEGORY_FRIEREN
    );

    // Ocultación de Maná (tecla B)
    public static final KeyMapping TOGGLE_CONCEALMENT = new KeyMapping(
            "key.frieren_magic.toggle_concealment",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            KEY_CATEGORY_FRIEREN
    );

    // Menú del Mago
    public static final KeyMapping OPEN_WIZARD_MENU = new KeyMapping(
            "key.frieren_magic.open_wizard_menu",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            KEY_CATEGORY_FRIEREN
    );

    // Magia de Vuelo (tecla V, innata desde Mago de Primer Rango)
    public static final KeyMapping TOGGLE_FLIGHT = new KeyMapping(
            "key.frieren_magic.toggle_flight",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            KEY_CATEGORY_FRIEREN
    );

    // Modo dibujo de AonDor (tecla K)
    public static final KeyMapping AON_DRAW_MODE = new KeyMapping(
            "key.frieren_magic.aon_draw_mode",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            KEY_CATEGORY_FRIEREN
    );

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // 1. Magia Defensiva — detectar pulsación Y suelta de tecla
        boolean barrierKeyDown = CAST_DEFENSIVE_BARRIER.isDown();
        if (barrierKeyDown != wasBarrierKeyDown) {
            wasBarrierKeyDown = barrierKeyDown;
            PacketDistributor.sendToServer(new CastDefensiveBarrierPacket(barrierKeyDown));
        }

        // 2. Ciclar Hechizos con 'R'
        while (CYCLE_SPELL.consumeClick()) {
            List<String> spells = ClientWizardData.getSpells();
            if (spells.isEmpty()) return;

            String current = ClientWizardData.getSelectedSpell();
            if ("zoltraak".equals(current) && net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
                PacketDistributor.sendToServer(new com.frieren.magic.network.CycleZoltraakPacket());
                continue;
            }
            int idx = spells.indexOf(current);
            int nextIdx = (idx + 1) % spells.size();
            String nextSpell = spells.get(nextIdx);

            ClientWizardData.setSelectedSpell(nextSpell);
            PacketDistributor.sendToServer(new SelectSpellPacket(nextSpell));

            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 1.4f);
            mc.player.displayClientMessage(Component.literal("§7[Hechizo Equipado: §e" + nextSpell.toUpperCase() + "§7]"), true);
        }

        // 3. Hechizos rápidos bindeados (Z, X, C)
        while (QUICK_SPELL_1.consumeClick()) {
            castQuickSpellIndex(0, mc);
        }
        while (QUICK_SPELL_2.consumeClick()) {
            castQuickSpellIndex(1, mc);
        }
        while (QUICK_SPELL_3.consumeClick()) {
            castQuickSpellIndex(2, mc);
        }

        // 4. Ocultación de maná
        while (TOGGLE_CONCEALMENT.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleSuppressionPacket());
        }

        // 5. Menú del Mago
        while (OPEN_WIZARD_MENU.consumeClick()) {
            ClientAccess.openWizardMenuScreen();
        }

        // 6. Magia de Vuelo (V)
        while (TOGGLE_FLIGHT.consumeClick()) {
            PacketDistributor.sendToServer(new ToggleFlightPacket());
        }

        // 7. Modo dibujo de AonDor (K)
        while (AON_DRAW_MODE.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new com.frieren.magic.client.aondor.AonDrawScreen());
            }
        }
    }

    private static void castQuickSpellIndex(int index, Minecraft mc) {
        if (mc.screen == null && index < ClientWizardData.getSpells().size()) {
            PacketDistributor.sendToServer(new CastSpellPacket(index));
        }
    }
}
