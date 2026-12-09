package com.frieren.magic.client;

import com.frieren.magic.client.gui.FrierenUi;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;

import java.util.List;

public class ManaOverlayRenderer {

    public static void renderManaOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen instanceof ChatScreen) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float currentMana = ClientManaData.getCurrentMana();
        float maxMana = ClientManaData.getMaxMana();
        boolean concealed = ClientManaData.isSuppressing();
        boolean flying = ClientFlightHandler.isFlying(mc.player.getUUID());
        boolean hasFlight = ClientWizardData.getUnlockedSpells().contains("flight");

        List<String> equipped = ClientWizardData.getEquippedSpells();
        String spellId = ClientWizardData.getSelectedSpell();
        String spellName = FrierenUi.spellName(spellId).getString();
        int currentSlot = equipped.indexOf(spellId) + 1;
        String slot = currentSlot > 0 ? currentSlot + "/" + ClientWizardData.getMaxSlots() : "";

        int x = 8;
        int panelWidth = Math.min(184, screenWidth - 16);
        int contentWidth = panelWidth - 12;
        String castingHints = FrierenUi.shortcut(ModKeyBindings.CYCLE_SPELL) + " Ciclar  "
                + FrierenUi.shortcut(ModKeyBindings.CAST_DEFENSIVE_BARRIER) + " Barrera";
        String menuHints = FrierenUi.shortcut(ModKeyBindings.OPEN_WIZARD_MENU) + " Menú";
        if (hasFlight) menuHints = FrierenUi.shortcut(ModKeyBindings.TOGGLE_FLIGHT) + " Vuelo  " + menuHints;
        String hints = castingHints + "  " + menuHints;
        boolean wrapHints = mc.font.width(hints) > contentWidth;
        int panelHeight = wrapHints ? 57 : 46;
        // Leave the central hotbar and its status rows clear on narrow GUI scales.
        int bottomMargin = x + panelWidth + 4 > screenWidth / 2 - 91 ? 52 : 8;
        int y = screenHeight - bottomMargin - panelHeight;
        FrierenUi.panel(guiGraphics, x, y, panelWidth, panelHeight, 0xDF172028, FrierenUi.EDGE);

        int left = x + 6;
        int manaColor = concealed ? 0xFFADA7D9 : FrierenUi.MANA;
        String mana = Math.round(currentMana) + "/" + Math.round(maxMana) + " MP";
        drawRight(guiGraphics, mc, mana, left + contentWidth, y + 5, manaColor);
        String state = concealed ? "Maná oculto " + FrierenUi.shortcut(ModKeyBindings.TOGGLE_CONCEALMENT) : "Maná";
        if (flying) state += " · Vuelo";
        FrierenUi.text(guiGraphics, mc.font, state, left, y + 5, FrierenUi.MUTED,
                contentWidth - mc.font.width(mana) - 6);
        FrierenUi.bar(guiGraphics, left, y + 16, contentWidth, 4,
                maxMana > 0.0f ? currentMana / maxMana : 0.0f, 0xFF303C46, manaColor);

        drawRight(guiGraphics, mc, slot, left + contentWidth, y + 24, FrierenUi.MUTED);
        FrierenUi.text(guiGraphics, mc.font, spellName, left, y + 24, FrierenUi.GOLD,
                contentWidth - mc.font.width(slot) - 6);
        FrierenUi.text(guiGraphics, mc.font, wrapHints ? castingHints : hints,
                left, y + 35, FrierenUi.MUTED, contentWidth);
        if (wrapHints) {
            FrierenUi.text(guiGraphics, mc.font, menuHints, left, y + 46, FrierenUi.MUTED, contentWidth);
        }
    }

    private static void drawRight(GuiGraphics g, Minecraft mc, String text, int right, int y, int color) {
        g.drawString(mc.font, text, right - mc.font.width(text), y, color, false);
    }

    private static void renderVollzanbelRedVignette(GuiGraphics guiGraphics, int w, int h, float opacity) {
        if (opacity <= 0.01f) return;
        int tintAlpha = (int) (Math.min(1.0f, opacity) * 95.0f);
        int tintColor = (tintAlpha << 24) | 0xA80014;
        guiGraphics.fill(0, 0, w, h, tintColor);

        // Viñeta oscura en los 4 bordes
        int bands = 8;
        int borderW = Math.max(12, w / 8);
        int borderH = Math.max(12, h / 8);
        for (int i = 0; i < bands; i++) {
            float frac = 1.0f - (i / (float) bands);
            int a = (int) (frac * frac * opacity * 145.0f);
            int dark = (a << 24) | 0x0A0005;
            int stepX = (int) ((i + 1) * (borderW / (float) bands));
            int prevX = (int) (i * (borderW / (float) bands));
            int stepY = (int) ((i + 1) * (borderH / (float) bands));
            int prevY = (int) (i * (borderH / (float) bands));

            guiGraphics.fill(0, prevY, w, stepY, dark);
            guiGraphics.fill(0, h - stepY, w, h - prevY, dark);
            guiGraphics.fill(prevX, stepY, stepX, h - stepY, dark);
            guiGraphics.fill(w - stepX, stepY, w - prevX, h - stepY, dark);
        }
    }

    private static void renderCatastraviaOverlay(GuiGraphics guiGraphics, Minecraft mc, int w, int h) {
        boolean burstActive = false;
        int burstTick = 0;
        for (var pkt : ClientAccess.getActiveCatastravia()) {
            if (pkt.casterId() == mc.player.getId() && pkt.phase() >= 1) {
                burstActive = true;
                burstTick = pkt.phaseTick();
                break;
            }
        }

        if (burstActive) {
            int stepped = (burstTick * 12) / 20;
            int lineCount = 18;
            int cx = w / 2;
            int cy = h / 2;
            double maxR = Math.hypot(cx, cy);
            for (int i = 0; i < lineCount; i++) {
                double ang = (Math.PI * 2.0 * i / lineCount) + (stepped % 5) * 0.13;
                double rStart = maxR * (0.58 + 0.14 * ((i + stepped) % 3) / 2.0);
                double rEnd = maxR * 0.98;
                int steps = 6;
                for (int s = 0; s < steps; s++) {
                    double t = (double) s / steps;
                    double r = rStart + (rEnd - rStart) * t;
                    int px = (int) (cx + Math.cos(ang) * r);
                    int py = (int) (cy + Math.sin(ang) * r);
                    int a = (int) (130 * t);
                    guiGraphics.fill(px - 1, py - 1, px + 2, py + 2, (a << 24) | 0xFFF3A0);
                }
            }
        }
    }

    private static void renderDoomCrimsonVignette(GuiGraphics guiGraphics, Minecraft mc, int w, int h) {
        if (!ClientAccess.hasActiveDoom()) return;
        float best = 0.0f;
        for (var ds : ClientAccess.getActiveDooms()) {
            var p = ds.pkt;
            if (p.phase() < com.frieren.magic.spell.DoomManager.PHASE_OPENING) continue;
            double d = mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(p.x(), p.y(), p.z()));
            if (d < 64.0) {
                float f = (float) (1.0 - d / 64.0);
                if (p.phase() == com.frieren.magic.spell.DoomManager.PHASE_COLLAPSE) {
                    f *= (1.0f - p.supernovaProgress());
                }
                if (f > best) best = f;
            }
        }
        if (best <= 0.02f) return;

        int tintAlpha = Math.min(80, (int) (best * 72.0f));
        guiGraphics.fill(0, 0, w, h, (tintAlpha << 24) | 0x7A1A3A);

        int bands = 8;
        int borderW = (int) (w * 0.16f);
        int borderH = (int) (h * 0.18f);
        for (int i = 0; i < bands; i++) {
            float frac = 1.0f - (i / (float) bands);
            int a = (int) (frac * frac * best * 135.0f);
            int col = (a << 24) | 0x240510;
            int stepX = (int) ((i + 1) * (borderW / (float) bands));
            int prevX = (int) (i * (borderW / (float) bands));
            int stepY = (int) ((i + 1) * (borderH / (float) bands));
            int prevY = (int) (i * (borderH / (float) bands));

            guiGraphics.fill(0, prevY, w, stepY, col);
            guiGraphics.fill(0, h - stepY, w, h - prevY, col);
            guiGraphics.fill(prevX, stepY, stepX, h - stepY, col);
            guiGraphics.fill(w - stepX, stepY, w - prevX, h - stepY, col);
        }
    }

}
