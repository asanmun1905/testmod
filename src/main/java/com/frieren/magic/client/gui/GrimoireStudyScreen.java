package com.frieren.magic.client.gui;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.ClientWizardData;
import com.frieren.magic.client.ModKeyBindings;
import com.frieren.magic.network.StudySpellPacket;
import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.spell.Spell;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

public class GrimoireStudyScreen extends Screen {
    private static final int PAPER = 0xFFF2E5C8;
    private static final int INK = 0xFF3D3126;
    private static final int RULE = 0xFFC0A67D;
    private static final int GREEN = 0xFF405C4D;

    private final String spellId;
    private float studyProgress;
    private boolean isChanneling;
    private int left;
    private int top;
    private int pageWidth;
    private int bookHeight;
    private ItemStack bookIcon = ItemStack.EMPTY;

    public GrimoireStudyScreen(String spellId) {
        super(Component.literal("Grimorio antiguo"));
        this.spellId = spellId;
    }

    @Override
    protected void init() {
        pageWidth = Math.min(174, (width - 20) / 2);
        bookHeight = Math.min(204, height - 20);
        left = width / 2 - pageWidth;
        top = (height - bookHeight) / 2;
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                FrierenMagic.MOD_ID, "grimoire_" + spellId));
        bookIcon = new ItemStack(item == Items.AIR ? Items.BOOK : item);

        boolean known = ClientWizardData.getUnlockedSpells().contains(spellId);
        if (known) {
            studyProgress = 100.0f;
            isChanneling = false;
        }
        int right = left + pageWidth + 12;
        int contentWidth = pageWidth - 24;
        int bottom = top + bookHeight;

        if (!known) {
            var study = new FrierenButton(right, bottom - 49, contentWidth, 18,
                    Component.literal(isChanneling ? "Estudiando…" : "Iniciar estudio"),
                    FrierenButton.Style.STUDY, "", button -> {
                        if (!isChanneling && !ClientWizardData.getUnlockedSpells().contains(spellId)) {
                            isChanneling = true;
                            button.setMessage(Component.literal("Estudiando…"));
                            button.active = false;
                        }
                    });
            study.active = !isChanneling;
            addRenderableWidget(study);
        }
        addRenderableWidget(new FrierenButton(right, bottom - 27, contentWidth, 16,
                Component.literal("Cerrar"), FrierenButton.Style.PAPER, "", button -> onClose()))
                .setTooltip(Tooltip.create(Component.literal("Cerrar [Esc]")));
    }

    @Override
    public void tick() {
        super.tick();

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
        g.fill(0, 0, width, height, 0x790D141A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);

        int spine = left + pageWidth;
        int right = spine + pageWidth;
        int bottom = top + bookHeight;
        FrierenUi.panel(g, left - 4, top - 4, 2 * pageWidth + 8, bookHeight + 8, 0xFF5C4334, 0xFF2C211B);
        g.fill(left, top, right, bottom + 2, RULE);
        g.fill(left, top, right, bottom, PAPER);
        g.fill(spine - 3, top, spine + 3, bottom, 0xFFE0CDAB);
        g.fill(spine, top, spine + 1, bottom, RULE);

        int x = left + 12;
        int contentWidth = pageWidth - 24;
        int studyX = spine + 12;
        heading(g, "Grimorio antiguo", x, contentWidth);
        heading(g, "Estudio", studyX, contentWidth);

        Component name = FrierenUi.spellName(spellId).copy().withStyle(ChatFormatting.BOLD);
        g.renderItem(bookIcon, x, top + 31);
        g.drawWordWrap(font, name, x + 23, top + 32, contentWidth - 23, INK);

        Spell spell = ModSpells.getSpell(spellId).orElse(null);
        int statsY = top + 57;
        if (spell != null) {
            FrierenUi.panel(g, x, statsY, contentWidth, 32, 0xFFE9D8B5, RULE);
            FrierenUi.text(g, font, "Coste  " + (int) spell.getManaCost() + " MP",
                    x + 5, statsY + 6, INK, contentWidth - 10);
            String charge = spell.getMaxChargeTicks() > 0
                    ? spell.getMinChargeTicks() + "–" + spell.getMaxChargeTicks() + " ticks" : "Instantánea";
            FrierenUi.text(g, font, "Canalización  " + charge, x + 5, statsY + 18, INK, contentWidth - 10);
        }

        Component quote = Component.literal("«La magia es el mundo de la visualización. Si puedes imaginarlo con claridad, puedes darle forma.»")
                .withStyle(ChatFormatting.ITALIC);
        int quoteY = spell == null ? statsY : statsY + 43;
        g.enableScissor(x, quoteY, x + contentWidth, Math.max(quoteY, bottom - 8));
        g.drawWordWrap(font, quote, x, quoteY, contentWidth, 0xFF66533C);
        g.disableScissor();

        boolean complete = studyProgress >= 100.0f;
        g.drawString(font, "Comprensión", studyX, top + 36, INK, false);
        String percent = (int) studyProgress + "%";
        g.drawString(font, percent, studyX + contentWidth - font.width(percent), top + 36, GREEN, false);
        FrierenUi.bar(g, studyX, top + 49, contentWidth, 5, studyProgress / 100.0f,
                0xFFD8C39C, complete ? GREEN : 0xFF548084);
        String detail = complete
                ? "Ya puedes equiparlo desde el registro " + FrierenUi.shortcut(ModKeyBindings.OPEN_WIZARD_MENU) + "."
                : isChanneling ? "Estás fijando la forma del hechizo en tu mente."
                : "Visualiza el hechizo para aprenderlo.";
        g.drawWordWrap(font, Component.literal(detail), studyX, top + 65, contentWidth, INK);
        if (complete) {
            g.drawString(font, Component.literal("Hechizo dominado").withStyle(ChatFormatting.BOLD),
                    studyX, bottom - 44, GREEN, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void heading(GuiGraphics g, String title, int x, int w) {
        g.drawString(font, title, x, top + 11, 0xFF704B32, false);
        g.fill(x, top + 24, x + w, top + 25, RULE);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
