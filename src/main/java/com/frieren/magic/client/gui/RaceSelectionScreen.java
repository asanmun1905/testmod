package com.frieren.magic.client.gui;

import com.frieren.magic.mana.WizardProfileData.Race;
import com.frieren.magic.network.ChooseRacePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class RaceSelectionScreen extends Screen {
    private Race selected = Race.HUMAN;
    private int x;
    private int y;
    private int panelWidth;
    private int panelHeight;
    private int cardWidth;

    public RaceSelectionScreen() {
        super(Component.literal("Elegir linaje"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(344, width - 16);
        panelHeight = Math.min(192, height - 14);
        x = (width - panelWidth) / 2;
        y = (height - panelHeight) / 2;
        cardWidth = Math.min(100, panelWidth / 3);
        int rowStep = Math.min(25, (panelHeight - 49) / Race.values().length);
        for (Race race : Race.values()) {
            addRenderableWidget(new FrierenButton(x + 10, y + 34 + race.ordinal() * rowStep,
                    cardWidth, Math.min(19, rowStep - 2), Component.literal(race.getDisplayName()),
                    race == selected ? FrierenButton.Style.SELECTED : FrierenButton.Style.ROW, "", button -> {
                        if (selected == race) return;
                        selected = race;
                        rebuildWidgets();
                    }));
        }

        int detailX = x + cardWidth + 22;
        addRenderableWidget(new FrierenButton(detailX, y + panelHeight - 26,
                x + panelWidth - 10 - detailX, 16, Component.literal("Confirmar linaje"),
                FrierenButton.Style.CONTROL, "", button -> {
                    PacketDistributor.sendToServer(new ChooseRacePacket(selected.name()));
                    onClose();
                }));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x900D141A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        FrierenUi.panel(g, x, y, panelWidth, panelHeight, FrierenUi.PANEL, FrierenUi.EDGE);
        g.drawString(font, Component.literal("Elige tu linaje").withStyle(ChatFormatting.BOLD),
                x + 10, y + 11, FrierenUi.TEXT, false);
        g.fill(x + 10, y + 26, x + panelWidth - 10, y + 27, FrierenUi.EDGE);

        int detailX = x + cardWidth + 22;
        int detailWidth = x + panelWidth - 10 - detailX;
        g.fill(detailX - 6, y + 34, detailX - 5, y + panelHeight - 10, FrierenUi.EDGE);
        FrierenUi.text(g, font, selected.getDisplayName(), detailX, y + 35, FrierenUi.GOLD, detailWidth);
        String[] stats = {
                "Reserva inicial  " + FrierenUi.number(selected.getBaseMaxMana()) + " MP",
                "Regeneración  ×" + FrierenUi.number(selected.getManaRegenMultiplier()),
                "Coste mágico  ×" + FrierenUi.number(selected.getManaCostMultiplier()),
                "Experiencia mágica  ×" + FrierenUi.number(selected.getXpGainMultiplier()),
                "Daño físico recibido  ×" + FrierenUi.number(selected.getPhysicalDamageTakenMultiplier()),
                "Salud extra  +" + FrierenUi.number(selected.getBonusMaxHealth() / 2.0) + " corazones"
        };
        int lineStep = Math.min(13, (panelHeight - 74) / stats.length);
        for (int i = 0; i < stats.length; i++) {
            FrierenUi.text(g, font, stats[i], detailX, y + 47 + i * lineStep,
                    i == 0 ? FrierenUi.MANA : FrierenUi.MUTED, detailWidth);
        }
        int loreY = y + 51 + stats.length * lineStep;
        if (loreY + 10 <= y + panelHeight - 31) {
            String lore = switch (selected) {
                case HUMAN -> "Aprende magia con rapidez.";
                case ELF -> "Gran reserva y hechizos más eficientes.";
                case DWARF -> "Más resistente al daño físico.";
                case DEMON -> "Gran poder mágico y mayor fragilidad física.";
            };
            g.enableScissor(detailX, loreY, detailX + detailWidth, y + panelHeight - 30);
            g.drawWordWrap(font, Component.literal(lore), detailX, loreY, detailWidth, FrierenUi.TEXT);
            g.disableScissor();
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
