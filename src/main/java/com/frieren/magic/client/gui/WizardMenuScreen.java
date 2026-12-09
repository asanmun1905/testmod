package com.frieren.magic.client.gui;

import com.frieren.magic.client.ClientManaData;
import com.frieren.magic.client.ClientWizardData;
import com.frieren.magic.client.ModKeyBindings;
import com.frieren.magic.network.EquipSpellPacket;
import com.frieren.magic.network.SelectSpellPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class WizardMenuScreen extends Screen {

    // Dimensiones del panel
    private static final int PANEL_W = 420;
    private static final int PANEL_H = 290;
    private static final int COL_LEFT_W  = 200; // columna de ranuras equipadas
    private static final int COL_RIGHT_W = 190; // columna de hechizos disponibles
    private static final int ROW_H = 22;

    public WizardMenuScreen() {
        super(Component.literal("Registro del Mago"));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Cerrar con M, ESC o la tecla configurada
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_M
                || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE
                || ModKeyBindings.OPEN_WIZARD_MENU.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float pt) {
        // Sin desenfoque de fondo 1.21 para mantener el texto nítido
        g.fill(0, 0, this.width, this.height, 0x90060A14);
    }

    @Override
    public boolean isPauseScreen() {
        return false; // El juego sigue corriendo mientras el menú está abierto
    }

    @Override
    protected void init() {
        int left   = (this.width  - PANEL_W) / 2;
        int top    = (this.height - PANEL_H) / 2;

        int headerH = 72; // altura reservada para la cabecera + divisor
        int bodyTop = top + headerH;

        List<String> equipped  = ClientWizardData.getEquippedSpells();
        List<String> unlocked  = ClientWizardData.getUnlockedSpells();
        int maxSlots           = ClientWizardData.getMaxSlots();

        // ── Columna IZQUIERDA: ranuras equipadas ──────────────────────────────
        int colLeft = left + 10;

        // Slots visuales (aunque vacíos, se muestran hasta maxSlots)
        for (int i = 0; i < maxSlots; i++) {
            final int slotIdx = i;
            int btnY = bodyTop + 14 + (i * ROW_H);

            if (btnY + ROW_H > top + PANEL_H - 40) break; // seguridad de borde

            if (i < equipped.size()) {
                // ── Ranura OCUPADA ──
                final String spellId = equipped.get(i);
                boolean isActive = spellId.equals(ClientWizardData.getSelectedSpell());

                String quickTag = switch (i) {
                    case 0 -> " §8[Z]";
                    case 1 -> " §8[X]";
                    case 2 -> " §8[C]";
                    default -> "";
                };

                String prefix = isActive ? "§6▶ §e" : "§7";
                String label  = prefix + getPrettySpellName(spellId) + quickTag
                        + (isActive ? " §a◀" : "");

                // Botón seleccionar (ocupa casi toda la anchura de la columna)
                this.addRenderableWidget(
                        Button.builder(Component.literal(label), btn -> {
                                    ClientWizardData.setSelectedSpell(spellId);
                                    PacketDistributor.sendToServer(new SelectSpellPacket(spellId));
                                    playClick();
                                    this.rebuildWidgets();
                                })
                                .bounds(colLeft, btnY, COL_LEFT_W - 24, ROW_H - 2)
                                .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                                        Component.literal("§7Clic para seleccionar este hechizo")))
                                .build()
                );

                // Botón quitar ✕ (solo si hay más de 1 equipado)
                if (equipped.size() > 1) {
                    this.addRenderableWidget(
                            Button.builder(Component.literal("§c✕"), btn -> {
                                        PacketDistributor.sendToServer(new EquipSpellPacket(spellId, false));
                                        playClick();
                                        this.rebuildWidgets();
                                    })
                                    .bounds(colLeft + COL_LEFT_W - 22, btnY, 20, ROW_H - 2)
                                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                                            Component.literal("§cQuitar de ranuras")))
                                    .build()
                    );
                }

            } else {
                // ── Ranura VACÍA ──
                this.addRenderableWidget(
                        Button.builder(Component.literal("§8— Ranura vacía —"), btn -> {})
                                .bounds(colLeft, btnY, COL_LEFT_W - 2, ROW_H - 2)
                                .build()
                );
                // Deshabilitar el botón de ranura vacía
            }
        }

        // ── Columna DERECHA: hechizos aprendidos NO equipados ─────────────────
        int colRight = left + 10 + COL_LEFT_W + 10;

        // Filtrar lista: quitar habilidades innatas (defensive_barrier, flight) y los ya equipados
        List<String> available = new ArrayList<>();
        for (String id : unlocked) {
            if ("defensive_barrier".equals(id) || "flight".equals(id)) continue;
            if (!equipped.contains(id)) available.add(id);
        }

        boolean slotsFull = equipped.size() >= maxSlots;

        for (int j = 0; j < available.size(); j++) {
            final String spellId = available.get(j);
            int btnY = bodyTop + 14 + (j * ROW_H);
            if (btnY + ROW_H > top + PANEL_H - 40) break;

            if (slotsFull) {
                // Sin hueco — botón gris deshabilitado
                this.addRenderableWidget(
                        Button.builder(
                                        Component.literal("§8" + getPrettySpellName(spellId)),
                                        btn -> {}
                                )
                                .bounds(colRight, btnY, COL_RIGHT_W, ROW_H - 2)
                                .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                                        Component.literal("§cNo hay ranuras libres. Quita un hechizo primero.")))
                                .build()
                );
            } else {
                // Con hueco — botón verde para equipar
                this.addRenderableWidget(
                        Button.builder(
                                        Component.literal("§a+ §f" + getPrettySpellName(spellId)),
                                        btn -> {
                                            PacketDistributor.sendToServer(new EquipSpellPacket(spellId, true));
                                            playClick();
                                            this.rebuildWidgets();
                                        }
                                )
                                .bounds(colRight, btnY, COL_RIGHT_W, ROW_H - 2)
                                .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                                        Component.literal("§aAñadir a ranuras de hechizo")))
                                .build()
                );
            }
        }

        // Si no hay hechizos disponibles (todos equipados o sin aprender más)
        // No añadimos nada — el texto "§7(todos equipados)" se pinta en render()

        // Botón Cerrar en la esquina superior derecha
        this.addRenderableWidget(
                Button.builder(Component.literal("§c✕"), btn -> this.onClose())
                        .bounds(left + PANEL_W - 26, top + 6, 18, 18)
                        .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                                Component.literal("Cerrar menú [M / ESC]")))
                        .build()
        );
    }

    // ─── Render de fondo y textos ────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        // Fondo semiopaco de pantalla
        this.renderBackground(g, mouseX, mouseY, pt);

        int left   = (this.width  - PANEL_W) / 2;
        int top    = (this.height - PANEL_H) / 2;
        int right  = left + PANEL_W;
        int bottom = top  + PANEL_H;

        // ── Fondo del panel ──
        g.fill(left - 3, top - 3, right + 3, bottom + 3, 0xFF38BDF8); // borde cian
        g.fill(left - 1, top - 1, right + 1, bottom + 1, 0xFF0F172A); // borde oscuro
        g.fill(left,     top,     right,     bottom,     0xFA1E293B); // panel

        // ── Cabecera ──
        g.drawString(font, "§b§lREGISTRO DE MAGO — ASOCIACIÓN CONTINENTAL", left + 12, top + 8, 0xFFFFFF, true);
        g.drawString(font,
                "§7Raza: §e" + ClientWizardData.getRace() +
                " §7| Rango: §6" + ClientWizardData.getRank(),
                left + 12, top + 20, 0xFFFFFF, false);
        g.drawString(font,
                "§7Maná: §b" + (int) ClientManaData.getCurrentMana() +
                " / " + (int) ClientManaData.getMaxMana() +
                " MP  §7| XP: §a" + ClientWizardData.getTotalXp(),
                left + 12, top + 32, 0xFFFFFF, false);

        int equipped = ClientWizardData.getEquippedSpells().size();
        int maxSlots = ClientWizardData.getMaxSlots();
        g.drawString(font,
                "§7Ranuras: §e" + equipped + " §7/ §6" + maxSlots +
                "  §8[R = ciclar  |  Z/X/C = atajos rápidos]",
                left + 12, top + 44, 0xFFFFFF, false);

        // Divisor cabecera
        g.fill(left + 10, top + 56, right - 10, top + 57, 0xFF38BDF8);

        // ── Títulos de columnas ──
        int headerH = 72;
        int bodyTop = top + headerH;
        int colLeft  = left + 10;
        int colRight = left + 10 + COL_LEFT_W + 10;

        g.drawString(font, "§e§lHECHIZOS EQUIPADOS", colLeft, bodyTop + 2, 0xFFFFFF, false);
        g.drawString(font, "§a§lDISPONIBLES", colRight, bodyTop + 2, 0xFFFFFF, false);

        // Divisor vertical entre columnas
        g.fill(colLeft + COL_LEFT_W + 4, bodyTop, colLeft + COL_LEFT_W + 5, bottom - 36, 0xFF334155);

        // ── Texto si no hay hechizos disponibles ──
        List<String> unlockedList = ClientWizardData.getUnlockedSpells();
        List<String> equippedList = ClientWizardData.getEquippedSpells();
        boolean noneAvailable = unlockedList.stream()
                .filter(id -> !"defensive_barrier".equals(id) && !"flight".equals(id) && !equippedList.contains(id))
                .findFirst().isEmpty();

        if (noneAvailable) {
            g.drawString(font, "§8(ninguno sin equipar)", colRight, bodyTop + 16, 0xAAAAAA, false);
        }

        // ── Pie del panel ──
        g.fill(left + 10, bottom - 36, right - 10, bottom - 35, 0xFF334155); // divisor inferior
        boolean hasFlight = unlockedList.contains("flight");
        g.drawString(font, "§a🛡 §fBarrera: §e[G]  " + (hasFlight ? "§b✦ §fVuelo: §e[V]" : "§8✦ Vuelo: Primer Rango"),
                left + 12, bottom - 30, 0xFFFFFF, false);
        g.drawString(font, "§8[M] o [ESC] para cerrar", left + 12, bottom - 18, 0x888888, false);

        // Widgets encima
        super.render(g, mouseX, mouseY, pt);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private void playClick() {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 1.3f);
        }
    }

    /** Nombre corto para mostrar en botones (sin superar ~22 chars) */
    private String getPrettySpellName(String spellId) {
        return switch (spellId) {
            case "zoltraak"         -> "Zoltraak";
            case "judradjim"        -> "Judradjim";
            case "vollzanbel"       -> "Vollzanbel";
            case "reelseiden"       -> "Reelseiden";
            case "defensive_barrier"-> "Barrera Defensiva";
            case "jilwer"           -> "Jilwer";
            case "waldgose"         -> "Waldgose";
            case "bargland"         -> "Bargland";
            case "sorganeil"        -> "Sorganeil";
            case "flower_bed"       -> "Campo de Flores";
            case "rust_clean"       -> "Limpieza Metal";
            case "see_through"      -> "Percepción Maná";
            case "catastravia"      -> "Catastravia";
            case "doom"             -> "Doom";
            case "daosdorg"         -> "Daosdorg";
            case "nephtear"         -> "Nephtear";
            case "medrozobalt"      -> "Medrozobalt";
            case "flight"           -> "Magia de Vuelo";
            default                 -> spellId;
        };
    }
}
