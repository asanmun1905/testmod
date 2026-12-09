package com.frieren.magic.aondor;

import com.frieren.magic.FrierenMagic;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cargador de plantillas JSON de AonDor desde assets/frieren_magic/aondor/templates/.
 */
public final class AonTemplateRegistry {

    private static final Gson GSON = new Gson();
    private static final String BASE_PATH = "/assets/frieren_magic/aondor/templates/";
    private static final Map<String, AonTemplate> TEMPLATES = new LinkedHashMap<>();
    private static boolean loaded = false;

    private AonTemplateRegistry() {}

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        TEMPLATES.clear();

        try (InputStream idxStream = AonTemplateRegistry.class.getResourceAsStream(BASE_PATH + "index.json")) {
            if (idxStream == null) {
                FrierenMagic.LOGGER.warn("No se encontró index.json de plantillas AonDor en {}", BASE_PATH);
                return;
            }
            JsonArray arr = GSON.fromJson(new InputStreamReader(idxStream, StandardCharsets.UTF_8), JsonArray.class);
            for (JsonElement el : arr) {
                String id = el.getAsString();
                loadTemplate(id);
            }
            FrierenMagic.LOGGER.info("Cargadas {} plantillas de AonDor.", TEMPLATES.size());
        } catch (Exception e) {
            FrierenMagic.LOGGER.error("Error cargando plantillas de AonDor", e);
        }
    }

    private static void loadTemplate(String id) {
        try (InputStream is = AonTemplateRegistry.class.getResourceAsStream(BASE_PATH + id + ".json")) {
            if (is == null) return;
            JsonObject obj = GSON.fromJson(new InputStreamReader(is, StandardCharsets.UTF_8), JsonObject.class);

            String gloss = obj.has("gloss") ? obj.get("gloss").getAsString() : id;
            String effect = obj.has("effect") ? obj.get("effect").getAsString() : "minor_aura";
            String actStr = obj.has("activationMode") ? obj.get("activationMode").getAsString() : "AUTO";
            AonTemplate.ActivationMode actMode = "TOCAR_CENTRO".equalsIgnoreCase(actStr)
                    ? AonTemplate.ActivationMode.TOCAR_CENTRO
                    : AonTemplate.ActivationMode.AUTO;

            float manaCost = obj.has("manaCost") ? obj.get("manaCost").getAsFloat() : 25.0f;
            boolean reqLearned = obj.has("requiresLearned") && obj.get("requiresLearned").getAsBoolean();

            String sizeTo = "radius";
            String rotTo = "none";
            if (obj.has("params") && obj.get("params").isJsonObject()) {
                JsonObject p = obj.getAsJsonObject("params");
                if (p.has("sizeTo")) sizeTo = p.get("sizeTo").getAsString();
                if (p.has("rotationTo")) rotTo = p.get("rotationTo").getAsString();
            }

            float cu0 = 0.42f, cv0 = -0.78f, cu1 = 0.85f, cv1 = -0.88f;
            if (obj.has("chasmLine") && obj.get("chasmLine").isJsonObject()) {
                JsonObject c = obj.getAsJsonObject("chasmLine");
                cu0 = c.get("u0").getAsFloat();
                cv0 = c.get("v0").getAsFloat();
                cu1 = c.get("u1").getAsFloat();
                cv1 = c.get("v1").getAsFloat();
            }

            List<List<AonStroke.Pt>> strokes = new ArrayList<>();
            if (obj.has("strokes") && obj.get("strokes").isJsonArray()) {
                for (JsonElement sEl : obj.getAsJsonArray("strokes")) {
                    List<AonStroke.Pt> pts = new ArrayList<>();
                    for (JsonElement pEl : sEl.getAsJsonArray()) {
                        JsonArray xy = pEl.getAsJsonArray();
                        pts.add(new AonStroke.Pt(xy.get(0).getAsFloat(), xy.get(1).getAsFloat()));
                    }
                    if (pts.size() >= 2) {
                        double len = 0.0;
                        for (int i = 1; i < pts.size(); i++) {
                            len += Math.hypot(pts.get(i).u() - pts.get(i - 1).u(), pts.get(i).v() - pts.get(i - 1).v());
                        }
                        if (len >= 0.005) strokes.add(pts);
                    }
                }
            }

            List<AonStroke.Pt> cloud = AonRecognizer.resampleStrokesToCloud(strokes, AonRecognizer.CLOUD_SIZE);
            float[] stats = AonRecognizer.normalizeCloudInPlace(cloud);
            List<List<AonStroke.Pt>> normStrokes = AonRecognizer.normalizePolylines(strokes, stats[0], stats[1], stats[2]);
            float[] distGrid = AonRecognizer.buildDistanceGrid(normStrokes);
            float gridNorm = AonRecognizer.computeGridNorm(distGrid);
            TEMPLATES.put(id, new AonTemplate(id, gloss, strokes, cu0, cv0, cu1, cv1,
                    actMode, effect, sizeTo, rotTo, manaCost, reqLearned, cloud, distGrid, gridNorm));
        } catch (Exception e) {
            FrierenMagic.LOGGER.warn("Error leyendo plantilla Aon {}: {}", id, e.getMessage());
        }
    }

    public static AonTemplate get(String id) {
        ensureLoaded();
        return TEMPLATES.get(id);
    }

    public static Collection<AonTemplate> getAll() {
        ensureLoaded();
        return Collections.unmodifiableCollection(TEMPLATES.values());
    }
}
