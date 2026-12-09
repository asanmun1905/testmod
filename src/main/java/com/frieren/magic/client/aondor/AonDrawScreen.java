package com.frieren.magic.client.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.aondor.AonPlane;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla interactiva del modo dibujo de AonDor.
 * Bloquea el movimiento del jugador y la rotación de la cámara mientras está abierta,
 * oculta el cursor del sistema y dibuja el cursor de mano con brillo en la punta del dedo al trazar.
 */
public class AonDrawScreen extends Screen {

    private static final ResourceLocation HAND_CURSOR_TEX =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/gui/aon_hand_cursor.png");
    private static final float HOTSPOT_X = 0.393f;
    private static final float HOTSPOT_Y = 0.171f;

    private static final int DD_W = 152;
    private static final int DD_BTN_H = 20;
    private static final int DD_SEARCH_H = 18;
    private static final int DD_ROW_H = 16;
    private static final int DD_MAX_ROWS = 8;

    private boolean drawing = false;
    private float lastHealth = -1.0f;
    private int liveSyncTicks = 0;

    private Button guideToggleButton;
    private Button masteryToggleButton;
    private EditBox guideSearchBox;
    private boolean dropdownOpen = false;
    private int dropdownScroll = 0;
    private final List<AonTemplate> filteredGuides = new ArrayList<>();

    public AonDrawScreen() {
        super(Component.translatable("screen.frieren_magic.aon_draw"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            lastHealth = mc.player.getHealth();
            if (!AonDrawSession.isActive()) {
                Vec3 eye = mc.player.getEyePosition(1.0f);
                Vec3 look = mc.player.getViewVector(1.0f).normalize();
                Vec3 reach = eye.add(look.scale(4.5));
                BlockHitResult hit = mc.level != null
                        ? mc.level.clip(new ClipContext(eye, reach, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player))
                        : null;
                AonPlane plane;
                if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                    plane = AonPlane.createBlockFacePlane(hit.getBlockPos(), hit.getLocation(), hit.getDirection(), look);
                } else {
                    plane = AonPlane.createAirPlane(eye, look, ModConfig.AONDOR_AIR_PLANE_DISTANCE.get());
                }
                AonDrawSession.start(plane);
            }
        }

        GLFW.glfwSetInputMode(mc.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);

        int pad = 10;
        int btnH = 20;
        // Esquina inferior derecha: Activar / Deshacer / Borrar / Cancelar
        int y = this.height - pad - btnH;
        this.addRenderableWidget(Button.builder(Component.literal("Cancelar Aon"), b -> cancelAndClose())
                .bounds(this.width - pad - 92, y, 92, btnH).build());
        this.addRenderableWidget(Button.builder(Component.literal("Borrar todo"), b -> {
                    AonDrawSession.clearStrokes();
                    sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
                })
                .bounds(this.width - pad - 92 - 80 - 4, y, 80, btnH).build());
        this.addRenderableWidget(Button.builder(Component.literal("Deshacer"), b -> {
                    AonDrawSession.undoLast();
                    sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
                })
                .bounds(this.width - pad - 92 - 80 - 68 - 8, y, 68, btnH).build());
        this.addRenderableWidget(Button.builder(Component.literal("§6Activar"), b -> onActivatePressed())
                .bounds(this.width - pad - 92 - 80 - 68 - 64 - 12, y, 64, btnH).build());
        this.addRenderableWidget(Button.builder(Component.literal("§bFijar Runa"), b -> onArmPressed())
                .bounds(this.width - pad - 92 - 80 - 68 - 64 - 72 - 16, y, 72, btnH).build());
        this.addRenderableWidget(Button.builder(Component.literal("§d+ Mod"), b -> onQueueModifierPressed())
                .bounds(this.width - pad - 92 - 80 - 68 - 64 - 72 - 54 - 20, y, 54, btnH).build());

        masteryToggleButton = this.addRenderableWidget(Button.builder(
                Component.literal(getMasteryButtonText()),
                b -> {
                    boolean next = !AonDrawSession.isMasteryEnabled();
                    AonDrawSession.setMasteryEnabled(next);
                    if (next) {
                        AonDrawSession.applyMasteryPreDraw();
                    } else {
                        AonDrawSession.clearStrokes();
                    }
                    b.setMessage(Component.literal(getMasteryButtonText()));
                    sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
                }
        ).bounds(pad, y, 134, btnH).build());

        if (AonDrawSession.isDebugMode()) {
            this.addRenderableWidget(Button.builder(Component.literal("§bAutocompletar"), b -> {
                        AonDrawSession.autocompleteGuide();
                        sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
                    })
                    .bounds(pad + 138, y, 96, btnH).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("§6Grimorio"), b -> {
                    restoreSystemCursor();
                    Minecraft.getInstance().setScreen(new AonGrimoireScreen(this));
                })
                .bounds(pad, 62, 68, 18).build());

        if (AonDrawSession.isMasteryEnabled() && AonDrawSession.getStrokes().isEmpty()) {
            AonDrawSession.applyMasteryPreDraw();
            if (!AonDrawSession.getStrokes().isEmpty()) {
                sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
            }
        }

        if (AonDrawSession.isEasyMode() || AonDrawSession.isDebugMode()) {
            AonTemplateRegistry.ensureLoaded();
            int ddX = this.width - pad - DD_W;
            int ddY = pad;
            guideToggleButton = this.addRenderableWidget(Button.builder(
                    Component.literal("Guía: " + AonDrawSession.getGhostGuideId() + " ▼"),
                    b -> toggleDropdown()
            ).bounds(ddX, ddY, DD_W, DD_BTN_H).build());

            guideSearchBox = new EditBox(this.font, ddX, ddY + DD_BTN_H + 2, DD_W, DD_SEARCH_H, Component.literal("Buscar Aon"));
            guideSearchBox.setHint(Component.literal("Buscar por nombre..."));
            guideSearchBox.setMaxLength(32);
            guideSearchBox.setResponder(this::refreshFilteredGuides);
            guideSearchBox.setVisible(dropdownOpen);
            this.addRenderableWidget(guideSearchBox);
            refreshFilteredGuides(guideSearchBox.getValue());
        }
    }

    private void toggleDropdown() {
        dropdownOpen = !dropdownOpen;
        if (guideSearchBox != null) {
            guideSearchBox.setVisible(dropdownOpen);
            guideSearchBox.setFocused(dropdownOpen);
            if (dropdownOpen) {
                refreshFilteredGuides(guideSearchBox.getValue());
            }
        }
    }

    private void closeDropdown() {
        dropdownOpen = false;
        if (guideSearchBox != null) {
            guideSearchBox.setVisible(false);
            guideSearchBox.setFocused(false);
        }
    }

    private void refreshFilteredGuides(String query) {
        filteredGuides.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        AonTemplateRegistry.getAll().stream()
                .sorted(Comparator.comparing(AonTemplate::id))
                .filter(tpl -> q.isEmpty()
                        || tpl.id().toLowerCase(Locale.ROOT).contains(q)
                        || tpl.gloss().toLowerCase(Locale.ROOT).contains(q))
                .forEach(filteredGuides::add);
        int maxScroll = Math.max(0, filteredGuides.size() - DD_MAX_ROWS);
        if (dropdownScroll > maxScroll) {
            dropdownScroll = maxScroll;
        }
        if (dropdownScroll < 0) {
            dropdownScroll = 0;
        }
    }

    private void sendPacket(byte action) {
        if (!AonDrawSession.isActive()) return;
        java.util.List<com.frieren.magic.aondor.AonStroke> list = new java.util.ArrayList<>(AonDrawSession.getStrokes());
        if (action == com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE
                && AonDrawSession.getActiveStroke() != null
                && AonDrawSession.getActiveStroke().getPoints().size() >= 2) {
            list.add(AonDrawSession.getActiveStroke());
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new com.frieren.magic.network.DrawAonPacket(
                        action,
                        AonDrawSession.getPlane(),
                        list
                )
        );
    }

    private String getMasteryButtonText() {
        int lvl = AonDrawSession.getMasteryLevel(AonDrawSession.getGhostGuideId());
        String state = AonDrawSession.isMasteryEnabled() ? "§aON" : "§cOFF";
        return "Maestría: " + state + " §7(" + lvl + "/5)";
    }

    private void onActivatePressed() {
        sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_ACTIVATE);
        drawing = false;
        AonDrawSession.clear();
        restoreSystemCursor();
        super.onClose();
    }

    private void onArmPressed() {
        sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_ARM);
        drawing = false;
        AonDrawSession.clear();
        restoreSystemCursor();
        super.onClose();
    }

    private void onQueueModifierPressed() {
        String modId = AonDrawSession.tryQueueLocalModifier();
        if (modId != null) {
            sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_QUEUE_MODIFIER);
            AonDrawSession.clearStrokes();
            if (AonDrawSession.isMasteryEnabled()) {
                AonDrawSession.applyMasteryPreDraw();
            }
            sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
        } else {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal("§7[AonDor] Traza primero un Aon válido (máx. 2 modificadores)."), true);
            }
        }
    }

    private void cancelAndClose() {
        sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_CANCEL);
        drawing = false;
        AonDrawSession.clear();
        restoreSystemCursor();
        super.onClose();
    }

    @Override
    public void removed() {
        super.removed();
        restoreSystemCursor();
    }

    @Override
    public void onClose() {
        restoreSystemCursor();
        AonDrawSession.clear();
        super.onClose();
    }

    private static void restoreSystemCursor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getWindow() != null) {
            GLFW.glfwSetInputMode(mc.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        }
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive()) {
            cancelAndClose();
            return;
        }
        if (ModConfig.AONDOR_CANCEL_ON_DAMAGE.get()) {
            float hp = mc.player.getHealth();
            if (lastHealth > 0.0f && hp < lastHealth) {
                mc.player.displayClientMessage(Component.literal("§c[AonDor] Trazado interrumpido al recibir daño."), true);
                cancelAndClose();
                return;
            }
            lastHealth = hp;
        }
        // Mantener vivo el borrador en el servidor mientras el jugador está dibujando activamente
        if (drawing) {
            liveSyncTicks++;
            if (liveSyncTicks % 15 == 0) {
                sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
            }
        } else {
            liveSyncTicks = 0;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (dropdownOpen && button == 0) {
            int listX = this.width - 10 - DD_W;
            int listY = 10 + DD_BTN_H + 2 + DD_SEARCH_H + 2;
            int visibleRows = Math.min(DD_MAX_ROWS, filteredGuides.size());
            int listH = Math.max(DD_ROW_H, visibleRows * DD_ROW_H);
            if (mouseX >= listX && mouseX <= listX + DD_W && mouseY >= listY && mouseY < listY + listH) {
                if (!filteredGuides.isEmpty()) {
                    int row = (int) ((mouseY - listY) / DD_ROW_H);
                    int idx = dropdownScroll + row;
                    if (idx >= 0 && idx < filteredGuides.size()) {
                        AonTemplate chosen = filteredGuides.get(idx);
                        AonDrawSession.setGhostGuideId(chosen.id());
                        if (guideToggleButton != null) {
                            guideToggleButton.setMessage(Component.literal("Guía: " + chosen.id() + " ▼"));
                        }
                        if (AonDrawSession.isMasteryEnabled()) {
                            AonDrawSession.clearStrokes();
                            AonDrawSession.applyMasteryPreDraw();
                            sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
                        }
                        if (masteryToggleButton != null) {
                            masteryToggleButton.setMessage(Component.literal(getMasteryButtonText()));
                        }
                        closeDropdown();
                    }
                }
                return true;
            }
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (dropdownOpen) {
            closeDropdown();
            return true;
        }
        if (button == 0) {
            drawing = true;
            AonDrawSession.beginStroke();
            float[] uv = AonDrawSession.screenToPlane(mouseX, mouseY, this.width, this.height);
            if (uv != null) {
                AonDrawSession.appendPoint(uv[0], uv[1]);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (drawing && button == 0) {
            float[] uv = AonDrawSession.screenToPlane(mouseX, mouseY, this.width, this.height);
            if (uv != null) {
                AonDrawSession.appendPoint(uv[0], uv[1]);
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && drawing) {
            drawing = false;
            AonDrawSession.endStroke();
            sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (dropdownOpen) {
            int listX = this.width - 10 - DD_W;
            int listY = 10 + DD_BTN_H + 2 + DD_SEARCH_H + 2;
            int listH = DD_MAX_ROWS * DD_ROW_H;
            if (mouseX >= listX && mouseX <= listX + DD_W && mouseY >= listY && mouseY <= listY + listH) {
                int maxScroll = Math.max(0, filteredGuides.size() - DD_MAX_ROWS);
                if (scrollY > 0) {
                    dropdownScroll = Math.max(0, dropdownScroll - 1);
                } else if (scrollY < 0) {
                    dropdownScroll = Math.min(maxScroll, dropdownScroll + 1);
                }
                return true;
            }
        }
        if (scrollY > 0) {
            AonDrawSession.setWidthLevel(AonDrawSession.getWidthLevel() + 1);
            return true;
        } else if (scrollY < 0) {
            AonDrawSession.setWidthLevel(AonDrawSession.getWidthLevel() - 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (dropdownOpen && guideSearchBox != null && guideSearchBox.isVisible() && guideSearchBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeDropdown();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (dropdownOpen) {
                closeDropdown();
                return true;
            }
            cancelAndClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_Z && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            AonDrawSession.undoLast();
            sendPacket(com.frieren.magic.network.DrawAonPacket.ACTION_SYNC_LIVE);
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_5) {
            AonDrawSession.setWidthLevel(1 + (keyCode - GLFW.GLFW_KEY_1));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Sin desenfoque gaussiano del menú de Minecraft 1.21 para mantener la guía y los trazos 3D totalmente nítidos
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Sin fondo oscuro opaco: se ve el mundo real detrás con los trazos luminosos en 3D
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // HUD compacto arriba a la izquierda
        AonPlane plane = AonDrawSession.getPlane();
        String planeLabel = (plane != null && plane.onBlock()) ? "Bloque" : "Aire";
        int level = AonDrawSession.getWidthLevel();
        int strokeCount = AonDrawSession.getStrokes().size();
        int maxStrokes = ModConfig.AONDOR_MAX_STROKES.get();

        var mods = AonDrawSession.getQueuedModifiers();
        int hudH = mods.isEmpty() ? 46 : 58;
        guiGraphics.fill(8, 8, 224, 8 + hudH - 8, 0x880B101B);
        guiGraphics.drawString(this.font, "§6AonDor §7| Plano: §f" + planeLabel + " §7| Trazos: §f" + strokeCount + "/" + maxStrokes, 14, 14, 0xFFFFFF);
        guiGraphics.drawString(this.font, "§7Grosor [1-5 / Rueda]: §e" + level + " §7| §eCtrl+Z §7Deshacer", 14, 28, 0xDDDDDD);
        if (!mods.isEmpty()) {
            guiGraphics.drawString(this.font, "§dMods: §e" + String.join(" + ", mods), 14, 42, 0xFFDDFF);
        }

        if (dropdownOpen) {
            renderGuideDropdown(guiGraphics, mouseX, mouseY);
        }

        // Cursor de mano propio anclado a la punta del dedo
        int cursorSize = 36;
        int drawX = mouseX - Math.round(cursorSize * HOTSPOT_X);
        int drawY = mouseY - Math.round(cursorSize * HOTSPOT_Y);

        if (drawing) {
            // El dedo brilla mientras dibuja (intención activa)
            long ms = System.currentTimeMillis();
            int pulse = (int) (175 + 65 * Math.sin(ms * 0.015));
            int glowR = 5 + level * 2;
            guiGraphics.fill(mouseX - glowR, mouseY - glowR, mouseX + glowR, mouseY + glowR, (pulse / 2 << 24) | 0xFFE57F);
            guiGraphics.fill(mouseX - 3, mouseY - 3, mouseX + 3, mouseY + 3, (pulse << 24) | 0xFFF8DC);
        }

        RenderSystem.enableBlend();
        guiGraphics.blit(HAND_CURSOR_TEX, drawX, drawY, 0, 0, cursorSize, cursorSize, cursorSize, cursorSize);
        RenderSystem.disableBlend();
    }

    private void renderGuideDropdown(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int listX = this.width - 10 - DD_W;
        int listY = 10 + DD_BTN_H + 2 + DD_SEARCH_H + 2;
        int visibleRows = Math.max(1, Math.min(DD_MAX_ROWS, filteredGuides.size()));
        int listH = visibleRows * DD_ROW_H;

        guiGraphics.fill(listX - 1, listY - 1, listX + DD_W + 1, listY + listH + 1, 0xFF4B6B8A);
        guiGraphics.fill(listX, listY, listX + DD_W, listY + listH, 0xEB0B101B);

        if (filteredGuides.isEmpty()) {
            guiGraphics.drawString(this.font, "§7Sin coincidencias", listX + 6, listY + 4, 0xAAAAAA);
            return;
        }

        String currentId = AonDrawSession.getGhostGuideId();
        for (int i = 0; i < visibleRows; i++) {
            int idx = dropdownScroll + i;
            if (idx >= filteredGuides.size()) break;
            AonTemplate tpl = filteredGuides.get(idx);
            int rowY = listY + i * DD_ROW_H;
            boolean hovered = mouseX >= listX && mouseX <= listX + DD_W && mouseY >= rowY && mouseY < rowY + DD_ROW_H;
            boolean selected = tpl.id().equals(currentId);
            if (hovered) {
                guiGraphics.fill(listX, rowY, listX + DD_W, rowY + DD_ROW_H, 0x883A5F8A);
            } else if (selected) {
                guiGraphics.fill(listX, rowY, listX + DD_W, rowY + DD_ROW_H, 0x55224466);
            }
            int lvl = AonDrawSession.getMasteryLevel(tpl.id());
            String lvlBadge = lvl > 0 ? ("§e[" + lvl + "] ") : "";
            String label = lvlBadge + tpl.id() + " §8- §7" + tpl.gloss();
            if (this.font.width(label) > DD_W - 10) {
                while (label.length() > 4 && this.font.width(label + "...") > DD_W - 10) {
                    label = label.substring(0, label.length() - 1);
                }
                label = label + "...";
            }
            guiGraphics.drawString(this.font, (selected ? "§b" : "§f") + label, listX + 5, rowY + 4, 0xFFFFFF);
        }

        if (filteredGuides.size() > DD_MAX_ROWS) {
            int barH = Math.max(10, listH * DD_MAX_ROWS / filteredGuides.size());
            int maxScroll = filteredGuides.size() - DD_MAX_ROWS;
            int barY = listY + (listH - barH) * dropdownScroll / Math.max(1, maxScroll);
            guiGraphics.fill(listX + DD_W - 3, barY, listX + DD_W - 1, barY + barH, 0xAA88CCFF);
        }
    }
}
