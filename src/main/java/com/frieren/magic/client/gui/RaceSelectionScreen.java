package com.frieren.magic.client.gui;

import com.frieren.magic.mana.WizardProfileData.Race;
import com.frieren.magic.network.ChooseRacePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Initial race selection screen shown when entering a world for the first time.
 * Lets the player choose between Human, Elf, Dwarf, and Demon with Frieren-canonical traits.
 */
public class RaceSelectionScreen extends Screen {

    private record RaceCard(
            Race race,
            String subtitle,
            int accentColor,
            String manaText,
            String regenText,
            String traitText,
            String downsideText,
            String loreLine
    ) {}

    private static final List<RaceCard> CARDS = List.of(
            new RaceCard(
                    Race.HUMAN,
                    "Aprendizaje Rápido",
                    0xFF38BDF8,
                    "100 MP Base",
                    "Regen x1.0",
                    "+50% XP de Maestría",
                    "Sin desventajas",
                    "Corta vida, pero evolución explosiva como Fern."
            ),
            new RaceCard(
                    Race.ELF,
                    "Sabiduría Milenaria",
                    0xFF34D399,
                    "250 MP Base",
                    "Regen x1.5",
                    "-15% Coste de Maná",
                    "+5% Daño Físico",
                    "Reservas inmensas de maná como Frieren y Serie."
            ),
            new RaceCard(
                    Race.DWARF,
                    "Voluntad Férrea",
                    0xFFF59E0B,
                    "80 MP Base",
                    "Regen x0.8",
                    "-25% Daño Físico, +3❤",
                    "Menor maná base",
                    "Dureza inquebrantable en combate como Eisen."
            ),
            new RaceCard(
                    Race.DEMON,
                    "Poder Devastador",
                    0xFFF43F5E,
                    "300 MP Base",
                    "Regen x1.8",
                    "-10% Coste, +10% XP",
                    "+25% Daño Físico",
                    "Abundancia mágica abrumadora, cuerpo frágil."
            )
    );

    private Race selectedRace = Race.HUMAN;

    public RaceSelectionScreen() {
        super(Component.literal("Selección de Raza - Frieren Magic"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        int cardW = 104;
        int gap = 8;
        int totalW = CARDS.size() * cardW + (CARDS.size() - 1) * gap;
        int startX = centerX - totalW / 2;
        int cardTop = centerY - 78;

        for (int i = 0; i < CARDS.size(); i++) {
            final RaceCard card = CARDS.get(i);
            int cx = startX + i * (cardW + gap);
            this.addRenderableWidget(Button.builder(
                    Component.literal("Elegir " + card.race().getDisplayName()),
                    btn -> {
                        this.selectedRace = card.race();
                        if (this.minecraft != null && this.minecraft.player != null) {
                            this.minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 1.15f);
                        }
                    }
            ).bounds(cx + 4, cardTop + 122, cardW - 8, 18).build());
        }

        this.addRenderableWidget(Button.builder(
                Component.literal("§6§lConfirmar Linaje"),
                btn -> confirmSelection()
        ).bounds(centerX - 80, centerY + 76, 160, 22).build());
    }

    private void confirmSelection() {
        PacketDistributor.sendToServer(new ChooseRacePacket(selectedRace.name()));
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.8f, 1.2f);
        }
        this.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0xCC070B14);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // Title banner
        guiGraphics.drawCenteredString(this.font, "§b§lELIGE TU LINAJE MÁGICO", centerX, centerY - 108, 0xFFFFFF);
        guiGraphics.drawCenteredString(this.font, "§7Cada raza posee afinidades únicas de maná y combate", centerX, centerY - 96, 0xCBD5E1);

        int cardW = 104;
        int cardH = 146;
        int gap = 8;
        int totalW = CARDS.size() * cardW + (CARDS.size() - 1) * gap;
        int startX = centerX - totalW / 2;
        int cardTop = centerY - 78;

        for (int i = 0; i < CARDS.size(); i++) {
            RaceCard card = CARDS.get(i);
            int cx = startX + i * (cardW + gap);
            boolean isSelected = card.race() == this.selectedRace;

            int border = isSelected ? card.accentColor() : 0xFF334155;
            int bg = isSelected ? 0xEE131C31 : 0xDD0B1120;

            guiGraphics.fill(cx - 2, cardTop - 2, cx + cardW + 2, cardTop + cardH + 2, border);
            guiGraphics.fill(cx, cardTop, cx + cardW, cardTop + cardH, bg);
            guiGraphics.fill(cx, cardTop, cx + cardW, cardTop + 3, card.accentColor());

            guiGraphics.drawCenteredString(this.font, "§l" + card.race().getDisplayName(), cx + cardW / 2, cardTop + 10, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, card.subtitle(), cx + cardW / 2, cardTop + 22, card.accentColor());

            guiGraphics.fill(cx + 8, cardTop + 34, cx + cardW - 8, cardTop + 35, 0x44FFFFFF);

            guiGraphics.drawString(this.font, "§b" + card.manaText(), cx + 7, cardTop + 42, 0xFFFFFF, false);
            guiGraphics.drawString(this.font, "§3" + card.regenText(), cx + 7, cardTop + 55, 0xFFFFFF, false);
            guiGraphics.drawString(this.font, "§a" + card.traitText(), cx + 7, cardTop + 68, 0xFFFFFF, false);
            guiGraphics.drawString(this.font, "§c" + card.downsideText(), cx + 7, cardTop + 81, 0xFFFFFF, false);

            // Wrapped lore hint
            var loreLines = this.font.split(Component.literal(card.loreLine()), cardW - 14);
            int ly = cardTop + 96;
            for (var line : loreLines) {
                guiGraphics.drawString(this.font, line, cx + 7, ly, 0x94A3B8, false);
                ly += 9;
            }
        }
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
