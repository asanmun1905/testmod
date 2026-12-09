package com.frieren.magic.aondor;

import java.util.ArrayList;
import java.util.List;

/**
 * Simplificación Ramer-Douglas-Peucker para mantener cada trazo dentro del límite de puntos.
 */
public final class RamerDouglasPeucker {

    private RamerDouglasPeucker() {}

    public static List<AonStroke.Pt> simplify(List<AonStroke.Pt> pts, double epsilon, int maxPoints) {
        if (pts.size() <= 2) {
            return new ArrayList<>(pts);
        }
        List<AonStroke.Pt> out = rdp(pts, 0, pts.size() - 1, epsilon);
        double curEps = epsilon;
        while (out.size() > maxPoints && curEps < 0.25) {
            curEps *= 1.35;
            out = rdp(pts, 0, pts.size() - 1, curEps);
        }
        if (out.size() > maxPoints) {
            List<AonStroke.Pt> sampled = new ArrayList<>(maxPoints);
            for (int i = 0; i < maxPoints; i++) {
                int idx = (int) Math.round(i * (out.size() - 1.0) / (maxPoints - 1.0));
                sampled.add(out.get(idx));
            }
            return sampled;
        }
        return out;
    }

    private static List<AonStroke.Pt> rdp(List<AonStroke.Pt> pts, int start, int end, double eps) {
        double maxDist = 0.0;
        int index = -1;
        AonStroke.Pt a = pts.get(start);
        AonStroke.Pt b = pts.get(end);

        for (int i = start + 1; i < end; i++) {
            double d = perpDistance(pts.get(i), a, b);
            if (d > maxDist) {
                maxDist = d;
                index = i;
            }
        }

        List<AonStroke.Pt> res = new ArrayList<>();
        if (maxDist > eps && index != -1) {
            List<AonStroke.Pt> left = rdp(pts, start, index, eps);
            List<AonStroke.Pt> right = rdp(pts, index, end, eps);
            res.addAll(left.subList(0, left.size() - 1));
            res.addAll(right);
        } else {
            res.add(a);
            res.add(b);
        }
        return res;
    }

    private static double perpDistance(AonStroke.Pt p, AonStroke.Pt a, AonStroke.Pt b) {
        double dx = b.u() - a.u();
        double dy = b.v() - a.v();
        double lenSq = dx * dx + dy * dy;
        if (lenSq < 1e-9) {
            return Math.hypot(p.u() - a.u(), p.v() - a.v());
        }
        return Math.abs(dy * p.u() - dx * p.v() + b.u() * a.v() - b.v() * a.u()) / Math.sqrt(lenSq);
    }
}
