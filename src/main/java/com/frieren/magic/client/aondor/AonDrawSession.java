package com.frieren.magic.client.aondor;

import com.frieren.magic.ModConfig;
import com.frieren.magic.aondor.AonPlane;
import com.frieren.magic.aondor.AonStroke;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Estado del trazado de AonDor en el cliente (plano activo, trazos locales y matrices de cámara).
 */
public final class AonDrawSession {

    private static boolean active = false;
    private static AonPlane plane = null;
    private static final List<AonStroke> STROKES = new CopyOnWriteArrayList<>();
    private static AonStroke activeStroke = null;
    private static int widthLevel = 2;

    private static final Matrix4f INV_VIEW_PROJ = new Matrix4f();
    private static Vec3 camPos = Vec3.ZERO;
    private static boolean hasMatrices = false;
    private static String ghostGuideId = "ehe";
    private static boolean gameRuleEasyMode = false;
    private static boolean debugMode = false;
    private static boolean masteryEnabled = true;
    private static final java.util.Map<String, Integer> MASTERY_LEVELS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final List<String> QUEUED_MODIFIERS = new CopyOnWriteArrayList<>();

    private AonDrawSession() {}

    public static List<String> getQueuedModifiers() {
        return QUEUED_MODIFIERS;
    }

    public static String tryQueueLocalModifier() {
        if (!isActive() || STROKES.isEmpty() || QUEUED_MODIFIERS.size() >= 2) return null;
        var res = com.frieren.magic.aondor.AonRecognizer.recognize(STROKES, isEasyMode());
        if (res.template() != null && (res.status() == com.frieren.magic.aondor.AonRecognizer.Status.SUCCESS
                || (isEasyMode() && res.status() == com.frieren.magic.aondor.AonRecognizer.Status.PARTIAL_NO_CHASM))) {
            QUEUED_MODIFIERS.add(res.template().id());
            return res.template().id();
        }
        return null;
    }

    public static void setMasteryMap(java.util.Map<String, Integer> map) {
        MASTERY_LEVELS.clear();
        if (map != null) {
            MASTERY_LEVELS.putAll(map);
        }
    }

    public static int getMasteryLevel(String id) {
        if (id == null) return 0;
        return Math.max(0, Math.min(5, MASTERY_LEVELS.getOrDefault(id, 0)));
    }

    public static boolean isMasteryEnabled() {
        return masteryEnabled;
    }

    public static void setMasteryEnabled(boolean enabled) {
        masteryEnabled = enabled;
    }

    public static void setGameRuleEasyMode(boolean easy) {
        gameRuleEasyMode = easy;
    }

    public static void setDebugMode(boolean debug) {
        debugMode = debug;
    }

    public static boolean isDebugMode() {
        return debugMode;
    }

    public static boolean isEasyMode() {
        return gameRuleEasyMode || ModConfig.AONDOR_EASY_MODE.get();
    }

    public static void setGhostGuideId(String id) {
        if (id != null && !id.isEmpty()) {
            ghostGuideId = id;
        }
    }

    /**
     * Pre-dibuja una fracción de los trazos de la guía actual según su nivel de maestría (0..5).
     * En nivel 5/5 completa el Aon entero incluida la Línea del Abismo.
     */
    public static void applyMasteryPreDraw() {
        if (!isActive() || !masteryEnabled) return;
        int lvl = getMasteryLevel(ghostGuideId);
        if (lvl <= 0) return;
        var tpl = com.frieren.magic.aondor.AonTemplateRegistry.get(ghostGuideId);
        if (tpl == null || tpl.strokes().isEmpty()) return;

        STROKES.clear();
        activeStroke = null;
        float scale = 0.72f;
        int maxStrokes = ModConfig.AONDOR_MAX_STROKES.get();
        int total = tpl.strokes().size();
        int count = (lvl >= 5) ? total : Math.max(1, Math.round(total * (lvl / 5.0f)));
        for (int i = 0; i < count && i < total; i++) {
            if (STROKES.size() >= maxStrokes - 1) break;
            var poly = tpl.strokes().get(i);
            if (poly.size() < 2) continue;
            AonStroke st = new AonStroke(1);
            for (var p : poly) {
                st.addPoint(p.u() * scale, p.v() * scale);
            }
            if (st.getPoints().size() >= 2) {
                STROKES.add(st);
            }
        }
        if (lvl >= 5) {
            AonStroke chasm = new AonStroke(1);
            chasm.addPoint(tpl.chasmU0() * scale, tpl.chasmV0() * scale);
            chasm.addPoint(tpl.chasmU1() * scale, tpl.chasmV1() * scale);
            STROKES.add(chasm);
        }
    }

    public static void autocompleteGuide() {
        if (!isActive()) return;
        var tpl = com.frieren.magic.aondor.AonTemplateRegistry.get(ghostGuideId);
        if (tpl == null) return;
        STROKES.clear();
        activeStroke = null;
        float scale = 0.72f;
        int maxStrokes = ModConfig.AONDOR_MAX_STROKES.get();
        for (var poly : tpl.strokes()) {
            if (STROKES.size() >= maxStrokes - 1) break;
            if (poly.size() < 2) continue;
            AonStroke st = new AonStroke(1);
            for (var p : poly) {
                st.addPoint(p.u() * scale, p.v() * scale);
            }
            if (st.getPoints().size() >= 2) {
                STROKES.add(st);
            }
        }
        // Añadir la Línea del Abismo perfecta abajo a la derecha
        AonStroke chasm = new AonStroke(1);
        chasm.addPoint(tpl.chasmU0() * scale, tpl.chasmV0() * scale);
        chasm.addPoint(tpl.chasmU1() * scale, tpl.chasmV1() * scale);
        STROKES.add(chasm);
    }

    public static String getGhostGuideId() {
        return ghostGuideId;
    }

    public static void cycleGhostGuide() {
        com.frieren.magic.aondor.AonTemplateRegistry.ensureLoaded();
        var list = new java.util.ArrayList<>(com.frieren.magic.aondor.AonTemplateRegistry.getAll());
        if (list.isEmpty()) return;
        int idx = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(ghostGuideId)) {
                idx = (i + 1) % list.size();
                break;
            }
        }
        ghostGuideId = list.get(idx).id();
    }

    public static void start(AonPlane newPlane) {
        active = true;
        plane = newPlane;
        STROKES.clear();
        activeStroke = null;
        QUEUED_MODIFIERS.clear();
    }

    public static void clear() {
        active = false;
        plane = null;
        STROKES.clear();
        activeStroke = null;
        hasMatrices = false;
        QUEUED_MODIFIERS.clear();
    }

    public static boolean isActive() {
        return active && plane != null;
    }

    public static boolean hasAnyRenderable() {
        return isActive() && (!STROKES.isEmpty() || activeStroke != null
                || ModConfig.AONDOR_DEBUG_PLANE.get() || isEasyMode());
    }

    public static boolean hasStrokes() {
        return isActive() && (!STROKES.isEmpty() || activeStroke != null);
    }

    public static AonPlane getPlane() {
        return plane;
    }

    public static List<AonStroke> getStrokes() {
        return STROKES;
    }

    public static AonStroke getActiveStroke() {
        return activeStroke;
    }

    public static int getWidthLevel() {
        return widthLevel;
    }

    public static void setWidthLevel(int level) {
        widthLevel = Math.max(1, Math.min(5, level));
    }

    public static void beginStroke() {
        if (!isActive() || STROKES.size() >= ModConfig.AONDOR_MAX_STROKES.get()) return;
        activeStroke = new AonStroke(widthLevel);
    }

    public static void appendPoint(float u, float v) {
        if (activeStroke != null) {
            activeStroke.addPoint(u, v);
        }
    }

    public static void endStroke() {
        if (activeStroke == null) return;
        if (activeStroke.getPoints().size() >= 2 && STROKES.size() < ModConfig.AONDOR_MAX_STROKES.get()) {
            AonStroke simp = activeStroke.simplified(
                    ModConfig.AONDOR_RDP_EPSILON.get(),
                    ModConfig.AONDOR_MAX_POINTS_PER_STROKE.get()
            );
            STROKES.add(simp);
        }
        activeStroke = null;
    }

    public static void undoLast() {
        if (!STROKES.isEmpty()) {
            STROKES.remove(STROKES.size() - 1);
        }
    }

    public static void clearStrokes() {
        STROKES.clear();
        activeStroke = null;
    }

    public static void updateCameraMatrices(Matrix4f modelView, Matrix4f proj, Vec3 cameraPos) {
        Matrix4f vp = new Matrix4f(proj).mul(modelView);
        vp.invert(INV_VIEW_PROJ);
        camPos = cameraPos;
        hasMatrices = true;
    }

    public static float[] screenToPlane(double mouseX, double mouseY, int guiW, int guiH) {
        if (!isActive() || !hasMatrices || guiW <= 0 || guiH <= 0) {
            return null;
        }
        float ndcX = (float) ((mouseX / guiW) * 2.0 - 1.0);
        float ndcY = (float) (1.0 - (mouseY / guiH) * 2.0);

        Vector4f near = new Vector4f(ndcX, ndcY, -1.0f, 1.0f).mul(INV_VIEW_PROJ);
        Vector4f far = new Vector4f(ndcX, ndcY, 1.0f, 1.0f).mul(INV_VIEW_PROJ);
        if (Math.abs(near.w) < 1e-6f || Math.abs(far.w) < 1e-6f) {
            return null;
        }
        near.div(near.w);
        far.div(far.w);

        Vec3 rayOrigin = camPos.add(near.x, near.y, near.z);
        Vec3 rayEnd = camPos.add(far.x, far.y, far.z);
        Vec3 rayDir = rayEnd.subtract(rayOrigin);
        if (rayDir.lengthSqr() < 1e-8) {
            return null;
        }
        return plane.intersectRay(rayOrigin, rayDir.normalize());
    }
}
