package com.frieren.magic.client.aondor;

import com.frieren.magic.aondor.AonTemplate;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** One antialiased glyph per template and display size, owned by the open book. */
final class AonPageInk {
    private record Key(String id, int pixels) {}
    private final Map<Key, ResourceLocation> cache = new HashMap<>();

    void clear() {
        cache.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        cache.clear();
    }

    void draw(GuiGraphics gui, AonTemplate template, int x, int y, int size) {
        Minecraft mc = Minecraft.getInstance();
        int pixels = size * Math.clamp((int) Math.round(mc.getWindow().getGuiScale()), 1, 4);
        ResourceLocation texture = cache.computeIfAbsent(new Key(template.id(), pixels), key -> {
            NativeImage image = new NativeImage(pixels, pixels, true);
            rasterize(template, image);
            return mc.getTextureManager().register("aon_ink", new DynamicTexture(image));
        });
        RenderSystem.enableBlend();
        gui.blit(texture, x, y, 0, 0, size, size, size, size);
        RenderSystem.disableBlend();
    }

    private static void rasterize(AonTemplate tpl, NativeImage image) {
        int n = image.getWidth();
        float span = Math.max(1f, Math.max(Math.max(Math.abs(tpl.chasmU0()), Math.abs(tpl.chasmU1())),
                Math.max(Math.abs(tpl.chasmV0()), Math.abs(tpl.chasmV1()))));
        float scale = (n - 4) / (2f * span);
        for (var poly : tpl.strokes()) {
            for (int i = 1; i < poly.size(); i++) {
                var a = poly.get(i - 1);
                var b = poly.get(i);
                segment(image, scale, a.u(), a.v(), b.u(), b.v(), 0x4C2B1A);
            }
        }
        segment(image, scale, tpl.chasmU0(), tpl.chasmV0(), tpl.chasmU1(), tpl.chasmV1(), 0x1480B8);
    }

    // Coverage is the union of segments. Repeated SVG outlines never darken a joint twice.
    private static void segment(NativeImage img, float scale, float u, float v, float endU, float endV, int abgr) {
        int n = img.getWidth();
        float x = (n - 1) * .5f + u * scale, y = (n - 1) * .5f - v * scale;
        float dx = (endU - u) * scale, dy = (v - endV) * scale;
        float len2 = Math.max(.000001f, dx * dx + dy * dy);
        float radius = Math.max(.55f, n * .005f) + .5f;
        int xMax = Math.min(n - 1, (int) (x + Math.max(0, dx) + radius));
        int yMax = Math.min(n - 1, (int) (y + Math.max(0, dy) + radius));
        for (int j = Math.max(0, (int) (y + Math.min(0, dy) - radius)); j <= yMax; j++) {
            for (int i = Math.max(0, (int) (x + Math.min(0, dx) - radius)); i <= xMax; i++) {
                float t = Math.clamp(((i - x) * dx + (j - y) * dy) / len2, 0f, 1f);
                float ex = i - x - t * dx, ey = j - y - t * dy;
                int a = Math.min(255, (int) ((radius - Math.sqrt(ex * ex + ey * ey)) * 255));
                if (a > (img.getPixelRGBA(i, j) >>> 24)) img.setPixelRGBA(i, j, a << 24 | abgr);
            }
        }
    }
}
