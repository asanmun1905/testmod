package com.frieren.magic.aondor;

import java.util.ArrayList;
import java.util.List;

/**
 * Un trazo continuo de AonDor en coordenadas locales (u, v) del plano, con nivel de grosor (1-5).
 */
public class AonStroke {

    public static final float[] WIDTH_LEVELS = {0.014f, 0.022f, 0.034f, 0.050f, 0.070f};

    public record Pt(float u, float v) {}

    private final List<Pt> points;
    private final int widthLevel;
    private final float halfWidth;

    public AonStroke(int widthLevel) {
        this.points = new ArrayList<>();
        this.widthLevel = Math.max(1, Math.min(5, widthLevel));
        this.halfWidth = WIDTH_LEVELS[this.widthLevel - 1];
    }

    public AonStroke(List<Pt> points, int widthLevel) {
        this.points = new ArrayList<>(points);
        this.widthLevel = Math.max(1, Math.min(5, widthLevel));
        this.halfWidth = WIDTH_LEVELS[this.widthLevel - 1];
    }

    public void addPoint(float u, float v) {
        if (!points.isEmpty()) {
            Pt last = points.get(points.size() - 1);
            float dx = u - last.u();
            float dy = v - last.v();
            if (dx * dx + dy * dy < 0.00025f) return;
        }
        points.add(new Pt(u, v));
    }

    public List<Pt> getPoints() {
        return points;
    }

    public int getWidthLevel() {
        return widthLevel;
    }

    public float getHalfWidth() {
        return halfWidth;
    }

    public AonStroke simplified(double epsilon, int maxPoints) {
        List<Pt> simp = RamerDouglasPeucker.simplify(points, epsilon, maxPoints);
        return new AonStroke(simp, widthLevel);
    }
}
