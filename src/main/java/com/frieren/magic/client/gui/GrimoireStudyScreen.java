package com.frieren.magic.client.gui;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.ClientWizardData;
import com.frieren.magic.client.ModKeyBindings;
import com.frieren.magic.network.StudySpellPacket;
import com.frieren.magic.mana.StudyTiming;
import com.frieren.magic.item.GrimoireItem;
import com.frieren.magic.registry.ModItems;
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
    private final boolean offHand;
    private int studyTicks;
    private boolean interrupted;
    private boolean bookmarked;
    private float studyProgress;
    private boolean isChanneling;
    private int left;
    private int top;
    private int pageWidth;
    private int bookHeight;
    private ItemStack bookIcon = ItemStack.EMPTY;

    public GrimoireStudyScreen(String spellId, boolean offHand, int studyTicks) {
        super(Component.literal("Grimorio antiguo"));
        this.spellId = spellId;
        this.offHand = offHand;
        this.studyTicks = studyTicks;
    }

    private void refreshDuration() {
        if (minecraft == null || minecraft.player == null || isChanneling) return;
        var hand = offHand ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
        if (minecraft.player.getItemInHand(hand).getItem() instanceof GrimoireItem book
                && spellId.equals(book.getSpellId())) {
            bookmarked = GrimoireItem.hasBookmark(minecraft.player, hand);
            studyTicks = StudyTiming.duration(book.getStudyTicksRequired(), bookmarked);
        }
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

        refreshDuration();
        boolean known = studyProgress >= 100 || ClientWizardData.getUnlockedSpells().contains(spellId);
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
                            refreshDuration();
                            interrupted = false;
                            isChanneling = true;
                            PacketDistributor.sendToServer(new StudySpellPacket(spellId, offHand, true));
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

    public void updateStudy(String id, int percent) {
        if (!spellId.equals(id) || !isChanneling) return;
        studyProgress = Math.max(0, percent);
        if (percent >= 100 || percent < 0) {
            isChanneling = false;
            interrupted = percent < 0;
            if (percent >= 100 && minecraft != null && minecraft.player != null) {
                minecraft.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.0f);
            }
            rebuildWidgets();
        }
    }

    @Override
    public void removed() {
        if (isChanneling && minecraft != null && minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new StudySpellPacket(spellId, offHand, false));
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
        var lines = font.split(name, contentWidth - 23);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            g.drawString(font, lines.get(i), x + 23, top + 30 + i * font.lineHeight, INK, false);
        }

        boolean barrier = "defensive_barrier".equals(spellId);
        Spell spell = ModSpells.getSpell(spellId).orElse(null);
        int statsY = top + 61;
        if (spell != null) {
            FrierenUi.panel(g, x, statsY, contentWidth, 32, 0xFFE9D8B5, RULE);
            String cost = spell.isSustained()
                    ? FrierenUi.number(20 * spell.getManaCostPerTick()) + " MP/s"
                    : FrierenUi.number(spell.getManaCost()) + " MP";
            FrierenUi.text(g, font, barrier ? "Maná al bloquear" : "Coste base  " + cost, x + 5, statsY + 6, INK, contentWidth - 10);
            String charge = FrierenUi.number(spell.getMinChargeTicks() / 20.0);
            if (!spell.isSustained() && spell.getMaxChargeTicks() > spell.getMinChargeTicks()) {
                charge += "–" + FrierenUi.number(spell.getMaxChargeTicks() / 20.0);
            }
            FrierenUi.text(g, font, barrier ? "Activación inmediata" : "Carga  " + charge + " s", x + 5, statsY + 18, INK, contentWidth - 10);
        }

        int effectY = statsY + 42;
        g.enableScissor(x, effectY, x + contentWidth, Math.max(effectY, bottom - 8));
        g.drawString(font, "Efecto", x, effectY, GREEN, false);
        g.drawWordWrap(font, Component.translatable("effect.frieren_magic." + spellId),
                x, effectY + 14, contentWidth, INK);
        g.disableScissor();

        boolean complete = studyProgress >= 100.0f;
        String percent = (int) studyProgress + "%";
        FrierenUi.text(g, font, "Comprensión", studyX, top + 36, INK, contentWidth - font.width(percent) - 5);
        g.drawString(font, percent, studyX + contentWidth - font.width(percent), top + 36, GREEN, false);
        FrierenUi.bar(g, studyX, top + 49, contentWidth, 5, studyProgress / 100.0f,
                0xFFD8C39C, complete ? GREEN : 0xFF548084);
        String detail = complete
                ? (barrier ? "Mantén " + FrierenUi.shortcut(ModKeyBindings.CAST_DEFENSIVE_BARRIER) + " para protegerte."
                           : "Ya puedes equiparlo desde el registro " + FrierenUi.shortcut(ModKeyBindings.OPEN_WIZARD_MENU) + ".")
                : isChanneling ? "Tiempo restante aprox. " +
                        StudyTiming.remainingSeconds(studyTicks, (int) studyProgress) + " s."
                : interrupted ? "Estudio interrumpido. Sujeta el grimorio para volver a intentarlo."
                : "Tiempo de estudio " + FrierenUi.number(studyTicks / 20.0) + " s."
                        + " Mantén el grimorio en la mano.";
        g.enableScissor(studyX, top + 63, studyX + contentWidth, Math.max(top + 63, bottom - 51));
        g.drawWordWrap(font, Component.literal(detail), studyX, top + 65, contentWidth, INK);
        if (!complete && bookmarked) {
            g.renderItem(ModItems.LUNAR_BOOKMARK.get().getDefaultInstance(), studyX, top + 111);
            FrierenUi.text(g, font, "Estudio −25 %", studyX + 20, top + 115, GREEN, contentWidth - 20);
        }
        g.disableScissor();
        if (complete) {
            FrierenUi.text(g, font, "Hechizo dominado", studyX, bottom - 44, GREEN, contentWidth);
        }

        super.render(g, mouseX, mouseY, partialTick);
        if (mouseX >= x && mouseX < x + contentWidth && mouseY >= top + 29 && mouseY < statsY) {
            g.renderTooltip(font, bookIcon, mouseX, mouseY);
        }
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
