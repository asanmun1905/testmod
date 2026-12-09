package com.frieren.magic.client.gui;

import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.spell.Spell;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class FrierenUi {
    public static final int PANEL = 0xF0172028;
    public static final int EDGE = 0xFF49575E;
    public static final int TEXT = 0xFFF2E8D7;
    public static final int MUTED = 0xFFAFBAC1;
    public static final int MANA = 0xFF87C9D0;
    public static final int GOLD = 0xFFD8B67B;

    private FrierenUi() {}

    public static void panel(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) {
        g.fill(x, y, x + w, y + h, fill);
        g.renderOutline(x, y, w, h, edge);
    }

    public static void text(GuiGraphics g, Font font, String text, int x, int y, int color, int maxWidth) {
        if (maxWidth <= 0) return;
        String visible = font.width(text) <= maxWidth
                ? text : font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("…"))) + "…";
        g.drawString(font, visible, x, y, color, false);
    }

    public static void bar(GuiGraphics g, int x, int y, int width, int height, float fraction, int track, int color) {
        g.fill(x, y, x + width, y + height, track);
        int filled = Math.round(width * Math.clamp(fraction, 0.0f, 1.0f));
        if (filled > 0) g.fill(x, y, x + filled, y + height, color);
    }

    public static Component spellName(String id) {
        return ModSpells.getSpell(id).map(Spell::getDisplayName)
                .orElseGet(() -> Component.literal(id == null ? "—" : id.replace('_', ' ')));
    }

    public static String number(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        return rounded == (long) rounded ? Long.toString((long) rounded) : Double.toString(rounded).replace('.', ',');
    }

    public static String shortcut(KeyMapping key) {
        return "[" + key.getTranslatedKeyMessage().getString() + "]";
    }
}
