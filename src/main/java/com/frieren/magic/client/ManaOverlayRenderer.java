package com.frieren.magic.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

public class ManaOverlayRenderer {

    public static void renderManaOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        float currentMana = ClientManaData.getCurrentMana();
        float maxMana = ClientManaData.getMaxMana();
        boolean isSuppressing = ClientManaData.isSuppressing();

        float manaRatio = Math.max(0.0f, Math.min(1.0f, currentMana / maxMana));

        int x = 14;
        int y = screenHeight - 34;
        int barWidth = 120;
        int barHeight = 8;

        // Marco exterior ornamentado y fondo oscuro zafiro
        guiGraphics.fill(x - 2, y - 2, x + barWidth + 2, y + barHeight + 2, 0xFF0F172A); // Borde oscuro
        guiGraphics.fill(x - 1, y - 1, x + barWidth + 1, y + barHeight + 1, isSuppressing ? 0xFF64748B : 0xFF38BDF8); // Borde neón
        guiGraphics.fill(x, y, x + barWidth, y + barHeight, 0xEE0A0F1D);                 // Fondo

        int filledWidth = (int) (barWidth * manaRatio);
        if (filledWidth > 0) {
            // Gradiente y brillo interior de maná
            int manaColor = isSuppressing ? 0xFF818CF8 : 0xFF38BDF8;
            int highlightColor = isSuppressing ? 0xFFA5B4FC : 0xFFBAE6FD;

            guiGraphics.fill(x, y, x + filledWidth, y + (barHeight / 2), highlightColor);
            guiGraphics.fill(x, y + (barHeight / 2), x + filledWidth, y + barHeight, manaColor);
        }

        // Icono de cristal y texto numérico
        String manaText = String.format("§b◆ §f%.0f§7/§b%.0f MP", currentMana, maxMana);
        if (isSuppressing) {
            manaText += " §8[Oculto (B)]";
        }
        if (ClientFlightHandler.isFlying(mc.player.getUUID())) {
            manaText += " §b[Vuelo]";
        }
        guiGraphics.drawString(mc.font, manaText, x, y - 11, 0xFFFFFF, true);

        // Hechizo activo equipado y ranura
        String currentSpell = ClientWizardData.getSelectedSpell();
        List<String> equipped = ClientWizardData.getEquippedSpells();
        int currentSlot = equipped.indexOf(currentSpell) + 1;
        int totalSlots = ClientWizardData.getMaxSlots();
        String slotInfo = currentSlot > 0 ? "§8[" + currentSlot + "/" + totalSlots + "]" : "";

        String spellLabel = "§7Hechizo: §6▶ §e" + capitalize(currentSpell) + " " + slotInfo;
        guiGraphics.drawString(mc.font, spellLabel, x, y + barHeight + 3, 0xFFFFFF, true);

        // Indicador de teclas
        boolean hasFlight = ClientWizardData.getUnlockedSpells().contains("flight");
        String barrierHint = hasFlight
                ? "§8[R] Ciclar  [G] Barrera  [V] Vuelo  [M] Menú"
                : "§8[R] Ciclar  [G] Barrera  [M] Menú";
        guiGraphics.drawString(mc.font, barrierHint, x, y + barHeight + 14, 0x888888, false);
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

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "Zoltraak";
        return str.substring(0, 1).toUpperCase() + str.substring(1).replace("_", " ");
    }
}
