package com.frieren.magic.client.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.aondor.AonLoreRegistry;
import com.frieren.magic.aondor.AonStroke;
import com.frieren.magic.aondor.AonTemplate;
import com.frieren.magic.aondor.AonTemplateRegistry;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Interfaz del Grimorio de AonDor (Fase H) usando la textura de libro abierto:
 * - Vista Índice: cuadrícula de Aones (dibujo arriba, nombre abajo) con buscador y paginación.
 * - Vista Detalle: dibujo en grande en la página izquierda y significado, efecto, sinergia e historia en la derecha.
 */
public class AonGrimoireScreen extends Screen {

    private static final ResourceLocation BG_TEX =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/gui/aon_grimoire_bg.png");

    private static final int BOOK_W = 360;
    private static final int BOOK_H = 240;
    private static final int PER_PAGE = 9;
    private static final int PER_SPREAD = 18;

    private final Screen parent;
    private final List<AonTemplate> allTemplates = new ArrayList<>();
    private final List<AonTemplate> filtered = new ArrayList<>();
    private int spreadPage = 0;
    private AonTemplate selectedAon = null;

    private EditBox searchBox;
    private Button prevBtn;
    private Button nextBtn;
    private Button backBtn;
    private Button setGuideBtn;

    public AonGrimoireScreen() {
        this(null);
    }

    public AonGrimoireScreen(Screen parent) {
        super(Component.literal("Grimorio de AonDor"));
        this.parent = parent;
    }

    @Override
    public void onClose() {
        if (this.parent != null) {
            Minecraft.getInstance().setScreen(this.parent);
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        AonTemplateRegistry.ensureLoaded();
        allTemplates.clear();
        allTemplates.addAll(AonTemplateRegistry.getAll());
        allTemplates.sort(Comparator.comparing(AonTemplate::id));

        int bx = (this.width - BOOK_W) / 2;
        int by = (this.height - BOOK_H) / 2;

        searchBox = new EditBox(this.font, bx + 26, by - 22, 140, 16, Component.literal("Buscar Aon"));
        searchBox.setHint(Component.literal("Buscar Aon..."));
        searchBox.setMaxLength(28);
        searchBox.setResponder(q -> {
            spreadPage = 0;
            refreshFilter(q);
        });
        this.addRenderableWidget(searchBox);

        prevBtn = this.addRenderableWidget(Button.builder(Component.literal("◀"), b -> onPrevPressed())
                .bounds(bx + 26, by + BOOK_H - 34, 22, 16).build());
        nextBtn = this.addRenderableWidget(Button.builder(Component.literal("▶"), b -> onNextPressed())
                .bounds(bx + BOOK_W - 48, by + BOOK_H - 34, 22, 16).build());

        backBtn = this.addRenderableWidget(Button.builder(Component.literal("← Índice"), b -> {
                    selectedAon = null;
                    updateWidgetVisibility();
                })
                .bounds(bx + 26, by + BOOK_H - 34, 56, 16).build());

        setGuideBtn = this.addRenderableWidget(Button.builder(Component.literal("Usar Guía"), b -> {
                    if (selectedAon != null) {
                        AonDrawSession.setGhostGuideId(selectedAon.id());
                        Minecraft mc = Minecraft.getInstance();
                        if (mc.player != null) {
                            mc.player.displayClientMessage(Component.literal(
                                    "§6[Grimorio AonDor] §aGuía fijada: §eAon " + cap(selectedAon.id())), true);
                        }
                    }
                })
                .bounds(bx + 92, by + BOOK_H - 34, 72, 16).build());

        refreshFilter(searchBox.getValue());
        updateWidgetVisibility();
    }

    private void refreshFilter(String query) {
        filtered.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (AonTemplate t : allTemplates) {
            if (q.isEmpty()
                    || t.id().toLowerCase(Locale.ROOT).contains(q)
                    || t.gloss().toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(t);
            }
        }
        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) PER_SPREAD));
        if (spreadPage >= totalPages) spreadPage = totalPages - 1;
        if (spreadPage < 0) spreadPage = 0;
    }

    private void updateWidgetVisibility() {
        boolean detail = selectedAon != null;
        if (searchBox != null) searchBox.setVisible(!detail);
        if (backBtn != null) backBtn.visible = detail;
        if (setGuideBtn != null) setGuideBtn.visible = detail;
        if (prevBtn != null) prevBtn.visible = !detail;
        if (nextBtn != null) nextBtn.visible = !detail;
        if (detail) {
            if (prevBtn != null) prevBtn.visible = true;
            if (nextBtn != null) nextBtn.visible = true;
        }
    }

    private void onPrevPressed() {
        if (selectedAon != null) {
            int idx = allTemplates.indexOf(selectedAon);
            if (idx > 0) selectedAon = allTemplates.get(idx - 1);
            else if (!allTemplates.isEmpty()) selectedAon = allTemplates.get(allTemplates.size() - 1);
        } else if (spreadPage > 0) {
            spreadPage--;
        }
    }

    private void onNextPressed() {
        if (selectedAon != null) {
            int idx = allTemplates.indexOf(selectedAon);
            if (idx >= 0 && idx + 1 < allTemplates.size()) selectedAon = allTemplates.get(idx + 1);
            else if (!allTemplates.isEmpty()) selectedAon = allTemplates.get(0);
        } else {
            int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) PER_SPREAD));
            if (spreadPage + 1 < totalPages) spreadPage++;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (selectedAon == null && button == 0) {
            int bx = (this.width - BOOK_W) / 2;
            int by = (this.height - BOOK_H) / 2;
            int start = spreadPage * PER_SPREAD;
            for (int slot = 0; slot < PER_SPREAD; slot++) {
                int idx = start + slot;
                if (idx >= filtered.size()) break;
                int[] rect = getCellBounds(bx, by, slot);
                if (mouseX >= rect[0] && mouseX <= rect[0] + rect[2]
                        && mouseY >= rect[1] && mouseY <= rect[1] + rect[3]) {
                    selectedAon = filtered.get(idx);
                    updateWidgetVisibility();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && selectedAon != null) {
            selectedAon = null;
            updateWidgetVisibility();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int[] getCellBounds(int bx, int by, int slot) {
        boolean rightPage = slot >= PER_PAGE;
        int local = slot % PER_PAGE;
        int col = local % 3;
        int row = local / 3;
        int pageX = rightPage ? (bx + 190) : (bx + 26);
        int pageY = by + 28;
        int cellW = 46;
        int cellH = 56;
        return new int[]{pageX + col * (cellW + 2), pageY + row * (cellH + 2), cellW, cellH};
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Sin desenfoque gaussiano de Minecraft 1.21 para que el grimorio y los Aones se vean totalmente nítidos
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x88000000);

        int bx = (this.width - BOOK_W) / 2;
        int by = (this.height - BOOK_H) / 2;

        RenderSystem.enableBlend();
        g.blit(BG_TEX, bx, by, 0, 0, BOOK_W, BOOK_H, BOOK_W, BOOK_H);
        RenderSystem.disableBlend();

        if (selectedAon == null) {
            renderIndexPages(g, bx, by, mouseX, mouseY);
        } else {
            renderDetailPages(g, bx, by, selectedAon);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderIndexPages(GuiGraphics g, int bx, int by, int mouseX, int mouseY) {
        g.drawString(this.font, "Códice de AonDor", bx + 48, by + 15, 0x3B2613, false);
        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) PER_SPREAD));
        String pageLabel = (spreadPage + 1) + " / " + totalPages;
        g.drawString(this.font, pageLabel, bx + 252, by + 15, 0x3B2613, false);

        int start = spreadPage * PER_SPREAD;
        for (int slot = 0; slot < PER_SPREAD; slot++) {
            int idx = start + slot;
            if (idx >= filtered.size()) break;
            AonTemplate tpl = filtered.get(idx);
            int[] rect = getCellBounds(bx, by, slot);
            int cx = rect[0], cy = rect[1], cw = rect[2], ch = rect[3];
            boolean hovered = mouseX >= cx && mouseX <= cx + cw && mouseY >= cy && mouseY <= cy + ch;

            if (hovered) {
                g.fill(cx, cy, cx + cw, cy + ch, 0x337A5A2B);
                g.renderOutline(cx, cy, cw, ch, 0xAA6A4A1C);
            }

            // Dibujo del Aon arriba
            drawAonVector(g, tpl, cx + 6, cy + 3, cw - 12, 34, 1);

            // Nombre abajo
            String name = cap(tpl.id());
            int lvl = AonDrawSession.getMasteryLevel(tpl.id());
            if (lvl > 0) name = name + " ★" + lvl;
            int tw = this.font.width(name);
            g.drawString(this.font, name, cx + (cw - tw) / 2, cy + 41, hovered ? 0x1A2847 : 0x3A2410, false);
        }
    }

    private void renderDetailPages(GuiGraphics g, int bx, int by, AonTemplate tpl) {
        // Página izquierda: Título + Aon grande + Maestría
        int lx = bx + 26;
        int ly = by + 18;
        String title = "Aon " + cap(tpl.id());
        g.drawString(this.font, title, lx + (142 - this.font.width(title)) / 2, ly, 0x221408, false);
        String gloss = "\"" + tpl.gloss() + "\"";
        g.drawString(this.font, gloss, lx + (142 - this.font.width(gloss)) / 2, ly + 12, 0x5C3D1E, false);

        int boxX = lx + 16;
        int boxY = ly + 28;
        int boxS = 110;
        g.fill(boxX, boxY, boxX + boxS, boxY + boxS, 0x1A5A3E1B);
        g.renderOutline(boxX, boxY, boxS, boxS, 0x66705025);
        drawAonVector(g, tpl, boxX + 8, boxY + 8, boxS - 16, boxS - 16, 2);

        int lvl = AonDrawSession.getMasteryLevel(tpl.id());
        String mast = "Maestría: Nivel " + lvl + "/5";
        g.drawString(this.font, mast, lx + (142 - this.font.width(mast)) / 2, boxY + boxS + 8, 0x2E4A6B, false);

        // Página derecha: Significado, Efecto, Sinergia e Historia detallada
        int rx = bx + 190;
        int ry = by + 18;
        int maxW = 142;

        AonLoreRegistry.AonEntryInfo info = AonLoreRegistry.get(tpl);
        ry = drawSection(g, "Significado", tpl.gloss(), rx, ry, maxW, 0x221408, 0x4A3018);
        ry = drawSection(g, "Efecto", info.effectDesc(), rx, ry + 4, maxW, 0x1A3B5C, 0x2C2418);
        ry = drawSection(g, "Sinergia", info.modSynergy(), rx, ry + 4, maxW, 0x5A2E6B, 0x3B283E);
        ry = drawSection(g, "Historia", info.loreDesc(), rx, ry + 4, maxW, 0x5C3D1E, 0x3A2815);

        String tech = "Trazos: " + tpl.strokes().size() + " | Modo: " + tpl.activationMode().name();
        g.drawString(this.font, tech, rx, by + BOOK_H - 48, 0x665038, false);
    }

    private int drawSection(GuiGraphics g, String heading, String body, int x, int y, int maxW, int hCol, int bCol) {
        g.drawString(this.font, heading + ":", x, y, hCol, false);
        y += 10;
        List<FormattedCharSequence> lines = this.font.split(Component.literal(body), maxW);
        for (FormattedCharSequence line : lines) {
            if (y > this.height / 2 + BOOK_H / 2 - 58) break;
            g.drawString(this.font, line, x, y, bCol, false);
            y += 9;
        }
        return y;
    }

    private static void drawAonVector(GuiGraphics g, AonTemplate tpl, int x, int y, int w, int h, int thickness) {
        float minU = Float.MAX_VALUE, maxU = -Float.MAX_VALUE;
        float minV = Float.MAX_VALUE, maxV = -Float.MAX_VALUE;
        for (var poly : tpl.strokes()) {
            for (AonStroke.Pt p : poly) {
                if (p.u() < minU) minU = p.u();
                if (p.u() > maxU) maxU = p.u();
                if (p.v() < minV) minV = p.v();
                if (p.v() > maxV) maxV = p.v();
            }
        }
        if (tpl.chasmU0() < minU) minU = tpl.chasmU0();
        if (tpl.chasmU1() < minU) minU = tpl.chasmU1();
        if (tpl.chasmU0() > maxU) maxU = tpl.chasmU0();
        if (tpl.chasmU1() > maxU) maxU = tpl.chasmU1();
        if (tpl.chasmV0() < minV) minV = tpl.chasmV0();
        if (tpl.chasmV1() < minV) minV = tpl.chasmV1();
        if (tpl.chasmV0() > maxV) maxV = tpl.chasmV0();
        if (tpl.chasmV1() > maxV) maxV = tpl.chasmV1();

        float span = Math.max(0.2f, Math.max(maxU - minU, maxV - minV));
        float cx = (minU + maxU) * 0.5f;
        float cy = (minV + maxV) * 0.5f;
        float scale = Math.min(w, h) / span;
        float midX = x + w * 0.5f;
        float midY = y + h * 0.5f;

        for (var poly : tpl.strokes()) {
            for (int i = 1; i < poly.size(); i++) {
                AonStroke.Pt a = poly.get(i - 1);
                AonStroke.Pt b = poly.get(i);
                int x0 = Math.round(midX + (a.u() - cx) * scale);
                int y0 = Math.round(midY - (a.v() - cy) * scale);
                int x1 = Math.round(midX + (b.u() - cx) * scale);
                int y1 = Math.round(midY - (b.v() - cy) * scale);
                drawLine(g, x0, y0, x1, y1, thickness, 0xFF1A2B4C);
            }
        }

        int cx0 = Math.round(midX + (tpl.chasmU0() - cx) * scale);
        int cy0 = Math.round(midY - (tpl.chasmV0() - cy) * scale);
        int cx1 = Math.round(midX + (tpl.chasmU1() - cx) * scale);
        int cy1 = Math.round(midY - (tpl.chasmV1() - cy) * scale);
        drawLine(g, cx0, cy0, cx1, cy1, Math.max(1, thickness), 0xFFB88014);
    }

    private static void drawLine(GuiGraphics g, int x0, int y0, int x1, int y1, int thickness, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int steps = Math.max(1, Math.max(dx, dy));
        int r0 = thickness / 2;
        int r1 = Math.max(1, thickness - r0);
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            int px = Math.round(x0 + (x1 - x0) * t);
            int py = Math.round(y0 + (y1 - y0) * t);
            g.fill(px - r0, py - r0, px + r1, py + r1, color);
        }
    }

    private static String cap(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
