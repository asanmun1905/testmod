package com.frieren.magic.aondor;

import com.frieren.magic.ModConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Reconocedor multitrazo por campo de distancia 2D (24x24) + nube de puntos ($P/$Q),
 * invariante a escala, orden y sentido de trazos, sin espejo, con detección de rotación
 * y Línea del Abismo. Inmune a contornos dobles de SVG frente a trazos simples humanos.
 */
public final class AonRecognizer {

    public static final int CLOUD_SIZE = 96;
    public static final int GRID_SIZE = 32;
    private static final float GRID_EXTENT = 1.85f;
    private static final double SIGMA = 0.13;

    public enum Status {
        SUCCESS,
        PARTIAL_NO_CHASM,
        PARTIAL_LOW_SCORE,
        NO_MATCH
    }

    public record RecognitionResult(
            AonTemplate template,
            float score,
            float rotationDeg,
            float sizeBlocks,
            boolean hasChasmLine,
            Status status
    ) {}

    private AonRecognizer() {}

    public static RecognitionResult recognize(List<AonStroke> inputStrokes) {
        return recognize(inputStrokes, ModConfig.AONDOR_EASY_MODE.get());
    }

    public static RecognitionResult recognize(List<AonStroke> inputStrokes, boolean easyMode) {
        AonTemplateRegistry.ensureLoaded();
        if (inputStrokes == null || inputStrokes.isEmpty() || AonTemplateRegistry.getAll().isEmpty()) {
            return new RecognitionResult(null, 0.0f, 0.0f, 0.0f, false, Status.NO_MATCH);
        }

        List<List<AonStroke.Pt>> rawPolys = new ArrayList<>();
        for (AonStroke s : inputStrokes) {
            if (s.getPoints().size() >= 2) rawPolys.add(s.getPoints());
        }
        if (rawPolys.isEmpty()) {
            return new RecognitionResult(null, 0.0f, 0.0f, 0.0f, false, Status.NO_MATCH);
        }

        CandidateEval bestAll = evaluateBestTemplate(rawPolys);

        // Si hay >= 2 trazos, probamos aislar cada trazo recto y corto como posible Línea del Abismo
        CandidateEval bestWithChasm = null;
        int bestChasmIdx = -1;
        if (rawPolys.size() >= 2 && bestAll != null) {
            for (int c = 0; c < rawPolys.size(); c++) {
                List<AonStroke.Pt> candidate = rawPolys.get(c);
                double cLen = pathLength(candidate);
                if (cLen < 0.08 || cLen > 1.35) continue;
                AonStroke.Pt first = candidate.get(0);
                AonStroke.Pt last = candidate.get(candidate.size() - 1);
                double straightDist = Math.hypot(last.u() - first.u(), last.v() - first.v());
                if (straightDist < cLen * 0.85) continue;
                if (!isChasmLineInLowerRight(candidate, bestAll.centroidU, bestAll.centroidV, bestAll.rmsScale, bestAll.rotRad)) {
                    continue;
                }
                List<List<AonStroke.Pt>> without = new ArrayList<>(rawPolys.size() - 1);
                for (int j = 0; j < rawPolys.size(); j++) {
                    if (j != c) without.add(rawPolys.get(j));
                }
                CandidateEval ev = evaluateBestTemplate(without);
                if (ev != null && (bestWithChasm == null || ev.score > bestWithChasm.score)) {
                    bestWithChasm = ev;
                    bestChasmIdx = c;
                }
            }
        }

        CandidateEval chosen = bestAll;
        boolean chasmFound = false;
        if (bestWithChasm != null && bestChasmIdx >= 0) {
            boolean chasmValid = isChasmLineInLowerRight(rawPolys.get(bestChasmIdx),
                    bestWithChasm.centroidU, bestWithChasm.centroidV, bestWithChasm.rmsScale, bestWithChasm.rotRad);
            if (chasmValid && bestWithChasm.score >= bestAll.score - 0.05f) {
                chosen = bestWithChasm;
                chasmFound = true;
            }
        }

        if (chosen == null || chosen.template == null) {
            return new RecognitionResult(null, 0.0f, 0.0f, 0.0f, false, Status.NO_MATCH);
        }

        float passThresh = getPassThreshold();
        float partialThresh = getPartialThreshold();

        Status status;
        if (chosen.score >= passThresh) {
            if (!easyMode && !chasmFound) {
                status = Status.PARTIAL_NO_CHASM;
            } else {
                status = Status.SUCCESS;
            }
        } else if (chosen.score >= partialThresh) {
            status = Status.PARTIAL_LOW_SCORE;
        } else {
            status = Status.NO_MATCH;
        }

        float rotDeg = (float) Math.toDegrees(chosen.rotRad);
        rotDeg = ((rotDeg % 360.0f) + 360.0f) % 360.0f;
        float sizeBlocks = chosen.rmsScale * 2.0f;

        return new RecognitionResult(chosen.template, chosen.score, rotDeg, sizeBlocks, chasmFound, status);
    }

    private static String getToleranceSafe() {
        try {
            return ModConfig.AONDOR_TOLERANCE.get();
        } catch (IllegalStateException ignored) {
            return "NORMAL";
        }
    }

    private static float getPassThreshold() {
        String tol = getToleranceSafe();
        if ("STRICT".equalsIgnoreCase(tol)) return 0.74f;
        if ("PERMISSIVE".equalsIgnoreCase(tol)) return 0.42f;
        return 0.56f;
    }

    private static float getPartialThreshold() {
        String tol = getToleranceSafe();
        if ("STRICT".equalsIgnoreCase(tol)) return 0.54f;
        if ("PERMISSIVE".equalsIgnoreCase(tol)) return 0.28f;
        return 0.38f;
    }

    private static boolean isChasmLineInLowerRight(List<AonStroke.Pt> stroke,
                                                   float cu, float cv, float scale, float rotRad) {
        if (stroke.size() < 2 || scale < 0.05f) return false;
        double midU = 0.0, midV = 0.0;
        for (AonStroke.Pt p : stroke) {
            midU += p.u();
            midV += p.v();
        }
        midU /= stroke.size();
        midV /= stroke.size();

        double du = (midU - cu) / scale;
        double dv = (midV - cv) / scale;
        double cos = Math.cos(-rotRad);
        double sin = Math.sin(-rotRad);
        double lu = du * cos - dv * sin;
        double lv = du * sin + dv * cos;

        return lu > 0.10 && lu < 1.85 && lv < -0.08 && lv > -1.85;
    }

    private record CandidateEval(AonTemplate template, float score, float rotRad,
                                 float centroidU, float centroidV, float rmsScale) {}

    private static CandidateEval evaluateBestTemplate(List<List<AonStroke.Pt>> polys) {
        List<AonStroke.Pt> cloud = resampleStrokesToCloud(polys, CLOUD_SIZE);
        if (cloud.isEmpty()) return null;

        float[] stats = normalizeCloudInPlace(cloud);
        float cu = stats[0], cv = stats[1], rms = stats[2];
        List<List<AonStroke.Pt>> normPolys = normalizePolylines(polys, cu, cv, rms);
        float[] inputGrid = buildDistanceGrid(normPolys);
        float inputNorm = computeGridNorm(inputGrid);

        AonTemplate bestTpl = null;
        float bestScore = -1.0f;
        float bestRot = 0.0f;

        for (AonTemplate tpl : AonTemplateRegistry.getAll()) {
            if (tpl.normalizedCloud().isEmpty() || tpl.gridNorm() <= 1e-5f) continue;

            float localBestScore = -1.0f;
            float localBestAng = 0.0f;
            for (int step = 0; step < 24; step++) {
                float ang = (float) (step * Math.PI * 2.0 / 24.0);
                float sc = imageCosineScore(inputGrid, inputNorm, tpl, ang);
                if (sc > localBestScore) {
                    localBestScore = sc;
                    localBestAng = ang;
                }
            }
            for (int d = -5; d <= 5; d++) {
                float ang = localBestAng + (float) Math.toRadians(d * 2.5);
                float sc = imageCosineScore(inputGrid, inputNorm, tpl, ang);
                if (sc > localBestScore) {
                    localBestScore = sc;
                    localBestAng = ang;
                }
            }

            if (localBestScore > bestScore) {
                bestScore = localBestScore;
                bestTpl = tpl;
                bestRot = localBestAng;
            }
        }

        return new CandidateEval(bestTpl, bestScore, bestRot, cu, cv, rms);
    }

    public static float computeGridNorm(float[] grid) {
        double sumSq = 0.0;
        for (float v : grid) {
            sumSq += (double) v * v;
        }
        return (float) Math.sqrt(sumSq);
    }

    /**
     * Compara directamente la imagen 2D final rasterizada (32x32) del dibujo contra la plantilla
     * mediante similitud coseno en la rotación dada.
     */
    private static float imageCosineScore(float[] inputGrid, float inputNorm,
                                          AonTemplate tpl, float rotRad) {
        if (inputNorm <= 1e-5f || tpl.gridNorm() <= 1e-5f) return 0.0f;
        double cos = Math.cos(-rotRad);
        double sin = Math.sin(-rotRad);
        float[] tplGrid = tpl.distGrid();

        double dot = 0.0;
        for (int gy = 0; gy < GRID_SIZE; gy++) {
            float v = -GRID_EXTENT + (2.0f * GRID_EXTENT) * gy / (GRID_SIZE - 1);
            int rowOff = gy * GRID_SIZE;
            for (int gx = 0; gx < GRID_SIZE; gx++) {
                float a = inputGrid[rowOff + gx];
                if (a <= 0.01f) continue;
                float u = -GRID_EXTENT + (2.0f * GRID_EXTENT) * gx / (GRID_SIZE - 1);
                float ru = (float) (u * cos - v * sin);
                float rv = (float) (u * sin + v * cos);
                dot += a * sampleGrid(tplGrid, ru, rv);
            }
        }

        double cosine = dot / ((double) inputNorm * tpl.gridNorm());
        // Pequeño desempate hacia orientación derecha (0°) si dos formas son casi idénticas
        double uprightBonus = 0.012 * Math.cos(rotRad);
        return (float) Math.max(0.0, Math.min(1.0, cosine + uprightBonus));
    }

    private static float sampleGrid(float[] grid, float u, float v) {
        float fx = (u + GRID_EXTENT) / (2.0f * GRID_EXTENT) * (GRID_SIZE - 1);
        float fy = (v + GRID_EXTENT) / (2.0f * GRID_EXTENT) * (GRID_SIZE - 1);
        int x0 = (int) Math.floor(fx);
        int y0 = (int) Math.floor(fy);
        if (x0 < 0 || x0 >= GRID_SIZE - 1 || y0 < 0 || y0 >= GRID_SIZE - 1) return 0.0f;
        float tx = fx - x0;
        float ty = fy - y0;
        float c00 = grid[y0 * GRID_SIZE + x0];
        float c10 = grid[y0 * GRID_SIZE + x0 + 1];
        float c01 = grid[(y0 + 1) * GRID_SIZE + x0];
        float c11 = grid[(y0 + 1) * GRID_SIZE + x0 + 1];
        float c0 = c00 + (c10 - c00) * tx;
        float c1 = c01 + (c11 - c01) * tx;
        return c0 + (c1 - c0) * ty;
    }

    public static List<List<AonStroke.Pt>> normalizePolylines(List<List<AonStroke.Pt>> polys,
                                                              float cu, float cv, float rms) {
        List<List<AonStroke.Pt>> out = new ArrayList<>(polys.size());
        for (var poly : polys) {
            List<AonStroke.Pt> np = new ArrayList<>(poly.size());
            for (var p : poly) {
                np.add(new AonStroke.Pt((p.u() - cu) / rms, (p.v() - cv) / rms));
            }
            out.add(np);
        }
        return out;
    }

    public static float[] buildDistanceGrid(List<List<AonStroke.Pt>> normPolys) {
        float[] grid = new float[GRID_SIZE * GRID_SIZE];
        double invTwoSigSq = 1.0 / (2.0 * SIGMA * SIGMA);

        for (int gy = 0; gy < GRID_SIZE; gy++) {
            float v = -GRID_EXTENT + (2.0f * GRID_EXTENT) * gy / (GRID_SIZE - 1);
            for (int gx = 0; gx < GRID_SIZE; gx++) {
                float u = -GRID_EXTENT + (2.0f * GRID_EXTENT) * gx / (GRID_SIZE - 1);
                double minDistSq = Double.MAX_VALUE;
                for (var poly : normPolys) {
                    for (int i = 1; i < poly.size(); i++) {
                        AonStroke.Pt a = poly.get(i - 1);
                        AonStroke.Pt b = poly.get(i);
                        double dSq = distPointToSegSq(u, v, a.u(), a.v(), b.u(), b.v());
                        if (dSq < minDistSq) minDistSq = dSq;
                    }
                }
                grid[gy * GRID_SIZE + gx] = (float) Math.exp(-minDistSq * invTwoSigSq);
            }
        }
        return grid;
    }

    private static double distPointToSegSq(double px, double py, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;
        if (lenSq < 1e-8) {
            double ex = px - ax, ey = py - ay;
            return ex * ex + ey * ey;
        }
        double t = Math.max(0.0, Math.min(1.0, ((px - ax) * dx + (py - ay) * dy) / lenSq));
        double projX = ax + t * dx;
        double projY = ay + t * dy;
        double ex = px - projX, ey = py - projY;
        return ex * ex + ey * ey;
    }

    public static List<AonStroke.Pt> resampleStrokesToCloud(List<List<AonStroke.Pt>> strokes, int targetCount) {
        double totalLen = 0.0;
        for (var s : strokes) totalLen += pathLength(s);
        if (totalLen < 1e-5) return List.of();

        List<AonStroke.Pt> cloud = new ArrayList<>(targetCount);
        for (var s : strokes) {
            double sLen = pathLength(s);
            int count = Math.max(2, (int) Math.round(targetCount * (sLen / totalLen)));
            double step = sLen / (count - 1);
            double accum = 0.0;
            cloud.add(s.get(0));
            AonStroke.Pt prev = s.get(0);
            for (int i = 1; i < s.size(); i++) {
                AonStroke.Pt cur = s.get(i);
                double d = Math.hypot(cur.u() - prev.u(), cur.v() - prev.v());
                while (accum + d >= step && step > 1e-6) {
                    double t = (step - accum) / d;
                    AonStroke.Pt interp = new AonStroke.Pt(
                            (float) (prev.u() + t * (cur.u() - prev.u())),
                            (float) (prev.v() + t * (cur.v() - prev.v()))
                    );
                    cloud.add(interp);
                    prev = interp;
                    d = Math.hypot(cur.u() - prev.u(), cur.v() - prev.v());
                    accum = 0.0;
                }
                accum += d;
                prev = cur;
            }
        }
        if (cloud.size() > targetCount) {
            List<AonStroke.Pt> thinned = new ArrayList<>(targetCount);
            double step = (double) cloud.size() / targetCount;
            for (int i = 0; i < targetCount; i++) {
                thinned.add(cloud.get(Math.min(cloud.size() - 1, (int) Math.floor(i * step))));
            }
            return thinned;
        }
        return cloud;
    }

    public static float[] normalizeCloudInPlace(List<AonStroke.Pt> cloud) {
        if (cloud.isEmpty()) return new float[]{0f, 0f, 1f};
        double cx = 0.0, cy = 0.0;
        for (var p : cloud) {
            cx += p.u();
            cy += p.v();
        }
        cx /= cloud.size();
        cy /= cloud.size();

        double sqSum = 0.0;
        for (var p : cloud) {
            double dx = p.u() - cx;
            double dy = p.v() - cy;
            sqSum += dx * dx + dy * dy;
        }
        double rms = Math.max(0.05, Math.sqrt(sqSum / cloud.size()));
        for (int i = 0; i < cloud.size(); i++) {
            var p = cloud.get(i);
            cloud.set(i, new AonStroke.Pt((float) ((p.u() - cx) / rms), (float) ((p.v() - cy) / rms)));
        }
        return new float[]{(float) cx, (float) cy, (float) rms};
    }

    private static double pathLength(List<AonStroke.Pt> pts) {
        double len = 0.0;
        for (int i = 1; i < pts.size(); i++) {
            len += Math.hypot(pts.get(i).u() - pts.get(i - 1).u(), pts.get(i).v() - pts.get(i - 1).v());
        }
        return len;
    }
}
