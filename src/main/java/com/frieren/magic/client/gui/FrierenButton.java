package com.frieren.magic.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class FrierenButton extends Button {
    enum Style {
        ROW, SELECTED, CONTROL, PAPER, STUDY
    }

    private final Style style;
    private final String badge;

    FrierenButton(int x, int y, int w, int h, Component label, Style style, String badge, OnPress onPress) {
        super(x, y, w, h, label, onPress, DEFAULT_NARRATION);
        this.style = style;
        this.badge = badge;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean highlighted = active && isHoveredOrFocused();
        boolean paper = style == Style.PAPER || style == Style.STUDY;
        boolean selected = style == Style.SELECTED;
        boolean row = style == Style.ROW || selected;
        int fill = switch (style) {
            case PAPER -> highlighted ? 0xFFF0DEB9 : 0xFFE0CDA6;
            case STUDY -> highlighted ? 0xFF49655E : 0xFF374F49;
            case SELECTED -> highlighted ? 0xFF483E2F : 0xFF393329;
            default -> highlighted ? 0xFF303E47 : 0xFF222D35;
        };
        int edge = paper ? 0xFF9A815C : FrierenUi.EDGE;
        if (selected) edge = FrierenUi.GOLD;
        if (highlighted && !paper && !selected) edge = FrierenUi.MANA;
        int color = style == Style.PAPER ? 0xFF453725 : selected ? FrierenUi.GOLD : FrierenUi.TEXT;
        if (!active && !paper) {
            fill = 0xFF1B242B;
            color = FrierenUi.MUTED;
        }

        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        FrierenUi.panel(g, x, y, w, h, fill, edge);
        if (selected) g.fill(x, y + 1, x + 2, y + h - 1, FrierenUi.GOLD);

        var font = Minecraft.getInstance().font;
        String label = getMessage().getString();
        int labelY = y + (h - font.lineHeight) / 2;
        int badgeWidth = Math.min(font.width(badge), w / 3);
        if (!badge.isEmpty()) {
            int badgeX = x + w - badgeWidth - 8;
            g.fill(badgeX - 3, y + 2, x + w - 4, y + h - 2, 0xFF151E25);
            FrierenUi.text(g, font, badge, badgeX, labelY, FrierenUi.MANA, badgeWidth);
        }
        int labelX = row ? x + 7 : x + Math.max(2, (w - font.width(label)) / 2);
        FrierenUi.text(g, font, label, labelX, labelY, color,
                x + w - labelX - (badge.isEmpty() ? (row ? 5 : 2) : badgeWidth + 14));
    }
}
