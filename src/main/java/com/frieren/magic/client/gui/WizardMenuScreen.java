package com.frieren.magic.client.gui;

import com.frieren.magic.client.ClientManaData;
import com.frieren.magic.client.ClientWizardData;
import com.frieren.magic.client.ModKeyBindings;
import com.frieren.magic.item.StaffItem;
import com.frieren.magic.mana.SpellCasting;
import com.frieren.magic.mana.WizardProfileData.Race;
import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.network.EquipSpellPacket;
import com.frieren.magic.network.SelectSpellPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;

public class WizardMenuScreen extends Screen {
    private static final int ROW_STEP = 18;
    private static final int CONTENT_Y = 80;
    private static final int FOOTER_HEIGHT = 42;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int columnWidth;
    private int rowCount;
    private int equippedOffset;
    private int availableOffset;
    private List<String> equipped = List.of();
    private List<String> unlocked = List.of();
    private List<String> available = List.of();
    private String selected;
    private int maxSlots;
    private StaffItem staff;
    private Race race;

    public WizardMenuScreen() {
        super(Component.literal("Registro del Mago"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(420, width - 16);
        panelHeight = Math.min(310, height - 12);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        columnWidth = (panelWidth - 30) / 2;
        rowCount = Math.max(1, (panelHeight - CONTENT_Y - FOOTER_HEIGHT) / ROW_STEP);

        equipped = List.copyOf(ClientWizardData.getEquippedSpells());
        unlocked = List.copyOf(ClientWizardData.getUnlockedSpells());
        available = unlocked.stream()
                .filter(id -> !"defensive_barrier".equals(id) && !"flight".equals(id) && !equipped.contains(id))
                .toList();
        selected = ClientWizardData.getSelectedSpell();
        maxSlots = ClientWizardData.getMaxSlots();
        staff = currentStaff();
        race = currentRace();
        equippedOffset = Math.min(equippedOffset, maxOffset(slotCount()));
        availableOffset = Math.min(availableOffset, maxOffset(available.size()));

        addButton(panelX + panelWidth - 26, panelY + 9, 16, 16, Component.literal("×"),
                FrierenButton.Style.CONTROL, "", "Cerrar registro", button -> onClose());
        for (int row = 0; row < rowCount; row++) {
            int y = panelY + CONTENT_Y + row * ROW_STEP;
            int slot = equippedOffset + row;
            if (slot < equipped.size()) {
                addEquippedRow(slot, leftColumn(), y);
            }
            int index = availableOffset + row;
            if (index < available.size()) {
                addAvailableRow(available.get(index), rightColumn(), y);
            }
        }
        addListControls(true, leftColumn(), slotCount());
        addListControls(false, rightColumn(), available.size());
    }

    private void addEquippedRow(int slot, int x, int y) {
        String id = equipped.get(slot);
        boolean removable = equipped.size() > 1;
        String badge = switch (slot) {
            case 0 -> ModKeyBindings.QUICK_SPELL_1.getTranslatedKeyMessage().getString();
            case 1 -> ModKeyBindings.QUICK_SPELL_2.getTranslatedKeyMessage().getString();
            case 2 -> ModKeyBindings.QUICK_SPELL_3.getTranslatedKeyMessage().getString();
            default -> "";
        };
        var name = FrierenUi.spellName(id);
        var row = addButton(x, y, columnWidth - (removable ? 20 : 0), 16, name,
                id.equals(selected) ? FrierenButton.Style.SELECTED : FrierenButton.Style.ROW,
                badge, "Seleccionar " + name.getString(), button -> {
                    ClientWizardData.setSelectedSpell(id);
                    PacketDistributor.sendToServer(new SelectSpellPacket(id));
                    rebuildWidgets();
                });
        row.setTooltip(spellTooltip(id, "Clic para seleccionar"));
        if (removable) {
            addButton(x + columnWidth - 16, y, 16, 16, Component.literal("−"),
                    FrierenButton.Style.CONTROL, "", "Quitar " + name.getString(),
                    button -> PacketDistributor.sendToServer(new EquipSpellPacket(id, false)));
        }
    }

    private void addAvailableRow(String id, int x, int y) {
        boolean hasRoom = equipped.size() < maxSlots;
        var name = FrierenUi.spellName(id);
        var button = addButton(x, y, columnWidth, 16, name, FrierenButton.Style.ROW,
                hasRoom ? "+" : "", hasRoom ? "Equipar " + name.getString() : "No hay ranuras libres",
                b -> PacketDistributor.sendToServer(new EquipSpellPacket(id, true)));
        button.active = hasRoom;
        button.setTooltip(spellTooltip(id, hasRoom ? "Clic para equipar" : "No hay ranuras libres"));
    }

    private StaffItem currentStaff() {
        return minecraft == null || minecraft.player == null ? null : StaffItem.getHeldStaff(minecraft.player);
    }

    private Race currentRace() {
        String name = ClientWizardData.getRace();
        for (Race candidate : Race.values()) {
            if (candidate.getDisplayName().equalsIgnoreCase(name) || candidate.name().equalsIgnoreCase(name)) {
                return candidate;
            }
        }
        return Race.HUMAN;
    }

    private Tooltip spellTooltip(String id, String action) {
        var spell = ModSpells.getSpell(id).orElse(null);
        Component title = FrierenUi.spellName(id);
        if (spell == null) return Tooltip.create(title.copy().append("\n" + action));

        String effect = switch (id) {
            case "zoltraak" -> "Dispara magia ofensiva. La maestría cambia la variante.";
            case "judradjim" -> "Lanza un rayo que daña a lo largo de su recorrido y al impactar.";
            case "vollzanbel" -> "Proyecta un torrente de fuego en la dirección apuntada.";
            case "reelseiden" -> "Lanza un corte de gran penetración.";
            case "jilwer" -> "Impulsa al mago en la dirección de la mirada.";
            case "waldgose" -> "Levanta un tornado que atrae y daña.";
            case "bargland" -> "Fractura el suelo y golpea a los enemigos cercanos.";
            case "sorganeil" -> "Inmoviliza a un objetivo visible.";
            case "flower_bed" -> "Siembra donde apuntas. La flor de la otra mano sirve de patrón.";
            case "textile_cleansing" -> "Apaga el fuego y sacude la escarcha. Agáchate para quitar el tinte de la armadura en la otra mano.";
            case "rust_clean", "bronze_cleansing" -> "Limpia metales y retira la oxidación.";
            case "see_through" -> "Revela presencias cercanas a través de obstáculos.";
            case "mimic_detection" -> "Distingue cofres auténticos y mímicos. Solo tú ves las marcas.";
            case "himmelsnacht" -> "Emite una onda de luz sagrada.";
            case "goldenherz" -> "Restaura salud y limpia efectos negativos.";
            case "black_hole" -> "Atrae entidades y colapsa en una explosión.";
            case "catastravia" -> "Canaliza una ráfaga de agujas luminosas.";
            case "daosdorg" -> "Incendia la zona e inflama tornados cercanos.";
            case "nephtear" -> "Dispara lanzas de hielo que ralentizan al impactar.";
            case "medrozobalt" -> "Desata un vórtice de cortes.";
            case "doom" -> "Crea una singularidad que termina en una gran explosión.";
            default -> "";
        };

        String cost = "Coste " + FrierenUi.number(SpellCasting.effectiveCost(spell.getManaCost(), staff, race)) + " MP";
        if (spell.isSustained()) {
            String upkeep = FrierenUi.number(20 * SpellCasting.effectiveCost(spell.getManaCostPerTick(), staff, race));
            cost = "Sostenido " + upkeep + " MP/s";
            if (spell.getManaCost() > 0) {
                cost += "  ·  Toque " + FrierenUi.number(SpellCasting.effectiveCost(spell.getManaCost(), staff, race)) + " MP";
            }
        }

        int minimum = staff == null ? spell.getMinChargeTicks() : staff.realChargeTicks(spell.getMinChargeTicks());
        int maximum = staff == null ? spell.getMaxChargeTicks() : staff.realChargeTicks(spell.getMaxChargeTicks());
        String charge = "Carga " + FrierenUi.number(minimum / 20.0) + " s";
        if (maximum > minimum && !spell.isSustained()) {
            charge = "Carga " + FrierenUi.number(minimum / 20.0) + "–" + FrierenUi.number(maximum / 20.0) + " s";
        }
        if ("catastravia".equals(id)) charge += "  ·  Gran Mago";
        String staffInfo = "Sujeta un bastón para lanzar.";
        if (staff != null && minecraft != null && minecraft.player != null) {
            var player = minecraft.player;
            var held = player.getMainHandItem().getItem() instanceof StaffItem
                    ? player.getMainHandItem() : player.getOffhandItem();
            staffInfo = held.getHoverName().getString();
        }
        return Tooltip.create(title.copy().append("\n" + effect + "\n" + cost + "\n" + charge
                + "\n" + staffInfo + "\n" + action));
    }

    private FrierenButton addButton(int x, int y, int w, int h, Component label, FrierenButton.Style style,
                                    String badge, String hint, Button.OnPress onPress) {
        var button = new FrierenButton(x, y, w, h, label, style, badge, onPress);
        button.setTooltip(Tooltip.create(Component.literal(hint)));
        return addRenderableWidget(button);
    }

    private void addListControls(boolean left, int x, int total) {
        if (total <= rowCount) return;
        int offset = left ? equippedOffset : availableOffset;
        int y = panelY + panelHeight - 39;
        addButton(x + columnWidth - 34, y, 16, 14, Component.literal("‹"), FrierenButton.Style.CONTROL,
                "", "Subir lista", button -> scroll(left, -rowCount)).active = offset > 0;
        addButton(x + columnWidth - 16, y, 16, 14, Component.literal("›"), FrierenButton.Style.CONTROL,
                "", "Bajar lista", button -> scroll(left, rowCount)).active = offset < maxOffset(total);
    }

    @Override
    public void tick() {
        super.tick();
        if (!equipped.equals(ClientWizardData.getEquippedSpells())
                || !unlocked.equals(ClientWizardData.getUnlockedSpells())
                || !Objects.equals(selected, ClientWizardData.getSelectedSpell())
                || maxSlots != ClientWizardData.getMaxSlots() || staff != currentStaff() || race != currentRace()) {
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseY >= panelY + CONTENT_Y && mouseY < panelY + panelHeight - FOOTER_HEIGHT && scrollY != 0) {
            int step = scrollY > 0 ? -1 : 1;
            if (mouseX >= leftColumn() && mouseX < leftColumn() + columnWidth) return scroll(true, step);
            if (mouseX >= rightColumn() && mouseX < rightColumn() + columnWidth) return scroll(false, step);
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean scroll(boolean left, int step) {
        int previous = left ? equippedOffset : availableOffset;
        int next = Math.clamp(previous + step, 0, maxOffset(left ? slotCount() : available.size()));
        if (next == previous) return false;
        if (left) equippedOffset = next;
        else availableOffset = next;
        rebuildWidgets();
        return true;
    }

    private int leftColumn() { return panelX + 10; }
    private int rightColumn() { return panelX + panelWidth - columnWidth - 10; }
    private int slotCount() { return Math.max(maxSlots, equipped.size()); }
    private int maxOffset(int total) { return Math.max(0, total - rowCount); }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_M || keyCode == GLFW.GLFW_KEY_ESCAPE
                || ModKeyBindings.OPEN_WIZARD_MENU.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x720D141A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        FrierenUi.panel(g, panelX, panelY, panelWidth, panelHeight, FrierenUi.PANEL, FrierenUi.EDGE);
        int x = leftColumn();
        int y = panelY;
        g.drawString(font, Component.literal("Registro de mago").withStyle(ChatFormatting.BOLD),
                x, y + 11, FrierenUi.TEXT, false);
        g.drawString(font, "Asociación Continental", x, y + 24, FrierenUi.GOLD, false);
        FrierenUi.text(g, font, ClientWizardData.getRace() + "  ·  " + ClientWizardData.getRank(),
                x, y + 38, FrierenUi.MUTED, panelWidth - 20);
        String stats = "Maná " + Math.round(ClientManaData.getCurrentMana()) + "/"
                + Math.round(ClientManaData.getMaxMana()) + " MP   ·   XP " + ClientWizardData.getTotalXp();
        FrierenUi.text(g, font, stats, x, y + 50, FrierenUi.MANA, panelWidth - 20);
        g.fill(x, y + 63, panelX + panelWidth - 10, y + 64, FrierenUi.EDGE);
        FrierenUi.text(g, font, "Equipados  " + equipped.size() + "/" + maxSlots,
                x, y + 68, FrierenUi.GOLD, columnWidth);
        FrierenUi.text(g, font, "Disponibles  " + available.size(),
                rightColumn(), y + 68, FrierenUi.MUTED, columnWidth);

        for (int row = Math.max(0, equipped.size() - equippedOffset); row < rowCount; row++) {
            if (equippedOffset + row >= slotCount()) break;
            int rowY = y + CONTENT_Y + row * ROW_STEP;
            FrierenUi.panel(g, x, rowY, columnWidth, 16, 0xFF192229, 0xFF37444B);
            FrierenUi.text(g, font, "Ranura vacía", x + 7, rowY + 4, FrierenUi.MUTED, columnWidth - 14);
        }
        if (available.isEmpty()) {
            FrierenUi.text(g, font, "Sin hechizos disponibles", rightColumn() + 2,
                    y + CONTENT_Y + 4, FrierenUi.MUTED, columnWidth - 4);
        }
        drawRange(g, x, equippedOffset, slotCount());
        drawRange(g, rightColumn(), availableOffset, available.size());

        int footer = y + panelHeight - 20;
        g.fill(x, footer - 2, panelX + panelWidth - 10, footer - 1, FrierenUi.EDGE);
        String hints = FrierenUi.shortcut(ModKeyBindings.CYCLE_SPELL) + " Ciclar   "
                + FrierenUi.shortcut(ModKeyBindings.CAST_DEFENSIVE_BARRIER) + " Barrera";
        if (unlocked.contains("flight")) hints += "   " + FrierenUi.shortcut(ModKeyBindings.TOGGLE_FLIGHT) + " Vuelo";
        FrierenUi.text(g, font, hints, x, footer + 4, FrierenUi.MUTED, panelWidth - 20);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawRange(GuiGraphics g, int x, int offset, int total) {
        if (total <= rowCount) return;
        String range = (offset + 1) + "–" + Math.min(total, offset + rowCount) + " / " + total;
        FrierenUi.text(g, font, range, x, panelY + panelHeight - 36, FrierenUi.MUTED, columnWidth - 40);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
