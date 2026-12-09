package com.frieren.magic.client.gui;

import com.frieren.magic.client.ClientWizardData;
import com.frieren.magic.network.StudySpellPacket;
import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.spell.Spell;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ornate Frieren-themed Grimoire Study screen.
 * Displays spell metadata, visualization lore, animated arcane sigil, and study progress.
 */
public class GrimoireStudyScreen extends Screen {
    private final String spellId;
    private float studyProgress = 0.0f;
    private boolean isChanneling = false;
    private int animTicks = 0;
    private Button channelButton;

    public GrimoireStudyScreen(String spellId) {
        super(Component.literal("Grimorio Antiguo: " + spellId));
        this.spellId = spellId;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int bookW = 324;
        int bookH = 204;
        int top = centerY - bookH / 2;
        int rightPageX = centerX + 14;
        int rightPageW = (bookW / 2) - 28;

        boolean alreadyKnown = ClientWizardData.getUnlockedSpells().contains(spellId);

        this.channelButton = this.addRenderableWidget(Button.builder(
                Component.literal(alreadyKnown ? "§a✓ Hechizo Ya Dominado" : "§6✦ Canalizar Visualización"),
                btn -> {
                    if (!alreadyKnown && !this.isChanneling) {
                        this.isChanneling = true;
                        btn.setMessage(Component.literal("§d✦ Canalizando..."));
                        btn.active = false;
                    }
                }
        ).bounds(rightPageX, top + 142, rightPageW, 20).build());

        if (alreadyKnown) {
            this.channelButton.active = false;
            this.studyProgress = 100.0f;
        }

        this.addRenderableWidget(Button.builder(
                Component.literal("Cerrar"),
                btn -> this.onClose()
        ).bounds(rightPageX + rightPageW / 2 - 36, top + 168, 72, 18).build());
    }

    @Override
    public void tick() {
        super.tick();
        animTicks++;

        if (isChanneling) {
            studyProgress += 1.0f;
            if (this.minecraft != null && this.minecraft.player != null && this.minecraft.player.tickCount % 5 == 0) {
                this.minecraft.player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.55f, 1.15f + (studyProgress / 120.0f));
            }

            if (studyProgress >= 100.0f) {
                studyProgress = 100.0f;
                isChanneling = false;

                PacketDistributor.sendToServer(new StudySpellPacket(spellId));

                if (this.minecraft != null && this.minecraft.player != null) {
                    this.minecraft.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.0f);
                    this.minecraft.player.displayClientMessage(
                            Component.literal("§a§l¡Hechizo comprendido! §fHas dominado la visualización de §e" + spellId), false);
                }
                this.onClose();
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Sin desenfoque de fondo 1.21 para mantener el pergamino y texto nítidos
        g.fill(0, 0, this.width, this.height, 0xB0060810);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int bookW = 324;
        int bookH = 204;
        int left = centerX - bookW / 2;
        int top = centerY - bookH / 2;

        // Outer leather cover + gilded brass trim
        g.fill(left - 8, top - 8, left + bookW + 8, top + bookH + 8, 0xFF1F1209);
        g.fill(left - 6, top - 6, left + bookW + 6, top + bookH + 6, 0xFF5C3A1E);
        g.fill(left - 4, top - 4, left + bookW + 4, top + bookH + 4, 0xFFC89D4A); // gold trim
        g.fill(left - 2, top - 2, left + bookW + 2, top + bookH + 2, 0xFF3E2613);

        // Aged parchment pages + inner page edge
        g.fill(left, top, left + bookW, top + bookH, 0xFFF2E2C4);
        g.fill(left + 4, top + 4, left + bookW - 4, top + bookH - 4, 0xFFF7EBD2);
        g.fill(left + 4, top + 4, left + bookW - 4, top + 5, 0xFFD4BC8E);
        g.fill(left + 4, top + bookH - 5, left + bookW - 4, top + bookH - 4, 0xFFD4BC8E);

        // Center spine shadow
        g.fill(centerX - 4, top, centerX + 4, top + bookH, 0x336B4E2B);
        g.fill(centerX - 1, top + 2, centerX + 1, top + bookH - 2, 0xFF9C7A4C);

        // Gold corner clasps
        drawCornerClasp(g, left - 4, top - 4);
        drawCornerClasp(g, left + bookW - 4, top - 4);
        drawCornerClasp(g, left - 4, top + bookH - 4);
        drawCornerClasp(g, left + bookW - 4, top + bookH - 4);

        // ================= LEFT PAGE =================
        int lpX = left + 14;
        int lpW = (bookW / 2) - 24;

        g.drawString(this.font, "§4§lGRIMORIO ANTIGUO", lpX, top + 12, 0xFFFFFF, false);
        g.fill(lpX, top + 23, lpX + lpW, top + 24, 0xFFB89763);

        Spell spell = ModSpells.getSpell(spellId).orElse(null);
        String spellName = spell != null ? spell.getDisplayName().getString() : spellId.toUpperCase();
        var nameLines = this.font.split(Component.literal("§1§l" + spellName), lpW);
        int ny = top + 30;
        for (var line : nameLines) {
            g.drawString(this.font, line, lpX, ny, 0xFFFFFF, false);
            ny += 10;
        }

        // Spell stats card
        int statsY = Math.max(top + 54, ny + 4);
        g.fill(lpX, statsY, lpX + lpW, statsY + 34, 0xFFE6D1AB);
        g.fill(lpX, statsY, lpX + lpW, statsY + 1, 0xFFB89763);
        g.fill(lpX, statsY + 33, lpX + lpW, statsY + 34, 0xFFB89763);

        if (spell != null) {
            g.drawString(this.font, "§8Coste Maná: §3" + (int) spell.getManaCost() + " MP", lpX + 6, statsY + 6, 0xFFFFFF, false);
            String chargeInfo = spell.getMaxChargeTicks() > 0
                    ? (spell.getMinChargeTicks() + "-" + spell.getMaxChargeTicks() + " ticks")
                    : "Instantáneo";
            g.drawString(this.font, "§8Canalización: §5" + chargeInfo, lpX + 6, statsY + 19, 0xFFFFFF, false);
        }

        // Lore quote
        int quoteY = statsY + 42;
        var quoteLines = this.font.split(
                Component.literal("§8§o\"La magia es el mundo de la visualización. Si puedes imaginarlo con claridad, puedes darle forma.\""),
                lpW
        );
        for (var line : quoteLines) {
            g.drawString(this.font, line, lpX, quoteY, 0xFFFFFF, false);
            quoteY += 10;
        }

        // Animated arcane sigil dots on bottom left
        int sigilCx = lpX + lpW / 2;
        int sigilCy = top + bookH - 28;
        float t = (animTicks + partialTick) * 0.06f;
        for (int i = 0; i < 8; i++) {
            float ang = t + (float) (i * Math.PI / 4.0);
            int px = sigilCx + (int) (Mth.cos(ang) * 14);
            int py = sigilCy + (int) (Mth.sin(ang) * 14);
            int col = (i % 2 == 0) ? 0xFF7C3AED : 0xFF0284C7;
            g.fill(px - 1, py - 1, px + 2, py + 2, col);
        }
        g.drawCenteredString(this.font, "§5✦", sigilCx, sigilCy - 4, 0xFFFFFF);

        // ================= RIGHT PAGE =================
        int rpX = centerX + 14;
        int rpW = (bookW / 2) - 28;

        g.drawString(this.font, "§2§lDESCIFRADO ARCANO", rpX, top + 12, 0xFFFFFF, false);
        g.fill(rpX, top + 23, rpX + rpW, top + 24, 0xFFB89763);

        g.drawString(this.font, "§8Comprensión Mental:", rpX, top + 34, 0xFFFFFF, false);
        g.drawString(this.font, "§1§l" + (int) studyProgress + "%", rpX + rpW - 28, top + 34, 0xFFFFFF, false);

        // Ornate progress bar
        int barY = top + 48;
        int barH = 12;
        g.fill(rpX - 1, barY - 1, rpX + rpW + 1, barY + barH + 1, 0xFF5C4223);
        g.fill(rpX, barY, rpX + rpW, barY + barH, 0xFFD9C39A);
        int fillW = (int) (rpW * (studyProgress / 100.0f));
        if (fillW > 0) {
            int barCol = studyProgress >= 100.0f ? 0xFF10B981 : (isChanneling ? 0xFF0EA5E9 : 0xFF6366F1);
            g.fill(rpX, barY, rpX + fillW, barY + barH, barCol);
            g.fill(rpX, barY, rpX + fillW, barY + 3, 0x55FFFFFF);
        }

        // Status text
        String statusMsg;
        if (studyProgress >= 100.0f) {
            statusMsg = "§2Visualización completada. Ya puedes equipar este hechizo en [M].";
        } else if (isChanneling) {
            statusMsg = "§5Canalizando maná y grabando el concepto en tu mente...";
        } else {
            statusMsg = "§8Pulsa el botón inferior para iniciar el estudio del grimorio.";
        }
        var statusLines = this.font.split(Component.literal(statusMsg), rpW);
        int sy = top + 72;
        for (var line : statusLines) {
            g.drawString(this.font, line, rpX, sy, 0xFFFFFF, false);
            sy += 10;
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawCornerClasp(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 8, y + 8, 0xFFEAB308);
        g.fill(x + 2, y + 2, x + 6, y + 6, 0xFF92400E);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
