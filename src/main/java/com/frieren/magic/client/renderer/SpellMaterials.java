package com.frieren.magic.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Camera-relative geometry for the shared additive spell shader. */
final class SpellMaterials {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final int THREAD = 0, PETAL = 1, STAR = 2, ICE = 3, SHAFT = 4, HEX = 5, ARC = 6;
    private static final int BLOSSOM = 7, STONE = 8;
    private static final int SKY = 0x74deff, GOLD = 0xffc356;
    private final VertexConsumer out;
    private final Matrix4f matrix;
    private final Vec3 camera;
    private int remaining = 480;

    SpellMaterials(VertexConsumer out, Matrix4f matrix, Vec3 camera) {
        this.out = out;
        this.matrix = matrix;
        this.camera = camera;
    }

    private void vertex(Vec3 p, float u, float v, int rgb, int alpha) {
        out.addVertex(matrix, (float)p.x, (float)p.y, (float)p.z)
                .setUv(u, v).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha);
    }

    private void quad(Vec3 centre, Vec3 x, Vec3 y, int shape, int color, double opacity) {
        if (remaining <= 0 || opacity < 0.01) return;
        remaining--;
        Vec3 c = centre.subtract(camera);
        int alpha = Math.min(255, (int)(opacity * 255));
        float u = 2 * shape;
        vertex(c.subtract(x).subtract(y), u, 0, color, alpha);
        vertex(c.add(x).subtract(y), u+1, 0, color, alpha);
        vertex(c.add(x).add(y), u+1, 1, color, alpha);
        vertex(c.subtract(x).add(y), u, 1, color, alpha);
    }

    private static Vec3 side(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > 0.97 ? EAST : UP).normalize();
    }

    private void spark(Vec3 p, int shape, double size, double angle, int color, double alpha) {
        Vec3 view = camera.subtract(p).normalize();
        Vec3 x = side(view), y = x.cross(view);
        Vec3 r = x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
        quad(p, r.scale(size), r.cross(view).scale(size * (shape == ICE ? 1.7 : 1)), shape, color, alpha);
    }

    private void streak(Vec3 a, Vec3 b, double width, int color, double alpha) {
        Vec3 axis = b.subtract(a);
        if (axis.lengthSqr() < 1e-6) return;
        Vec3 normal = axis.cross(camera.subtract(a));
        Vec3 edge = normal.lengthSqr() < 1e-8 ? side(axis.normalize()) : normal.normalize();
        quad(a.lerp(b, 0.5), axis.scale(0.5), edge.scale(width), THREAD, color, alpha);
    }

    void flight(Vec3 p, Vec3 velocity, double time) {
        if (p.distanceToSqr(camera) > 48*48) return;
        double speed = Math.min(1.2,velocity.length());
        for (int i = 0; i < 3; i++) {
            double a = time*2.7 + i*2.0944;
            Vec3 foot = p.add(0.39*Math.cos(a),0.12,0.39*Math.sin(a));
            if (speed > 0.12) streak(foot.subtract(velocity.scale(2.4)),foot,0.072,SKY,0.56*speed);
            else spark(foot,STAR,0.085,a,SKY,0.56);
        }
    }

    void effect(String id, Vec3 p, Vec3 end, double radius, double t) {
        if (remaining <= 0 || t >= 1 || p.distanceToSqr(camera) > 112*112) return;
        double fade = Math.min(1, (1-t)*3);
        double wave = Math.sin(Math.PI*t);
        int n = p.distanceToSqr(camera) > 32*32 ? 8 : 24;
        switch (id) {
            case "jilwer" -> {
                Vec3 dir = end.subtract(p).normalize();
                Vec3 right = side(dir), up = right.cross(dir);
                for (int i = 0; i < 12; i++) {
                    double a = i*Math.PI/6;
                    Vec3 offset = right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).scale(0.54+0.33*t);
                    streak(p.lerp(end,t*0.68).add(offset),p.lerp(end,0.74+0.26*t).add(offset.scale(1.24)),
                            0.045+0.025*(i%3),i%2==0 ? SKY : 0xc3baff,fade);
                }
            }
            case "flower_bed" -> {
                for (int i = 0; i < n; i++) {
                    double distance = Math.sqrt((i + 0.5) / n);
                    double bloom = Math.min(1, Math.max(0, (t - 0.48 * distance) * 5));
                    if (bloom == 0) continue;
                    double angle = i * 2.39996;
                    Vec3 flower = p.add(radius * distance * Math.cos(angle), 0.12 + 0.15 * bloom,
                            radius * distance * Math.sin(angle));
                    int tint = i % 3 == 0 ? 0x829aff : i % 3 == 1 ? 0xffb6d2 : 0xe9d9ff;
                    spark(flower, BLOSSOM, (0.13 + 0.035 * (i % 3)) * bloom, angle, tint, fade * bloom);
                }
            }
            case "textile_cleansing" -> {
                for (int i = 0; i < n; i++) {
                    double angle = i * 2.39996 + t * 4.5;
                    Vec3 q = p.add(radius * 0.9 * Math.cos(angle), 0.12 + t * (0.6 + i % 6 * 0.27),
                            radius * 0.9 * Math.sin(angle));
                    boolean petal = i % 4 == 0;
                    spark(q, petal ? PETAL : STAR, petal ? 0.12 : 0.08, angle + t * 5,
                            petal ? 0xffb6d2 : 0xc3edff, fade);
                }
            }
            case "lost_accessories" -> {
                Vec3 column = end.add(0, 1.45, 0);
                quad(column, side(camera.subtract(column).normalize()).scale(0.25), UP.scale(1.4),
                        SHAFT, 0x86ffe7, 0.66 * fade);
                spark(end.add(0, 0.38 + 0.14 * wave, 0), STAR, 0.44, t * 4, GOLD, fade);
                for (int i = 0; i < 6; i++) {
                    double progress = (t * 1.7 + i / 6.0) % 1;
                    Vec3 point = p.lerp(end, 0.09 + progress * 0.91);
                    spark(point, STAR, 0.11 + 0.1 * progress, t * 7, 0x86ffe7, 0.68 * fade);
                }
            }
            case "staff_repair" -> {
                for (int i = 0; i < 10; i++) {
                    double angle = i * Math.PI / 5 + t * 6;
                    double d = radius * (1 - t);
                    Vec3 offset = new Vec3(d * Math.cos(angle), (i % 2 == 0 ? 1 : -1) * d * 0.43,
                            d * Math.sin(angle));
                    streak(p.add(offset), p.add(offset.scale(0.78)), 0.04, GOLD, fade);
                    spark(p.add(offset), STAR, 0.13, angle, i % 2 == 0 ? GOLD : 0xffa458, fade);
                }
                spark(p, STAR, 0.28 * wave, t, 0xffead1, fade);
            }
            case "goldenherz", "himmelsnacht" -> {
                boolean sacred = id.equals("himmelsnacht");
                for (int i=0; i<n; i++) {
                    double a = i*2.39996 + t*(sacred ? 0.35 : 2);
                    double d = sacred ? radius*(0.32+0.53*(i%5)/4) : 0.72+0.7*(1-t);
                    Vec3 q = p.add(d*Math.cos(a),sacred ? 0.2+6*(1-t) : 0.15+t*2.45,d*Math.sin(a));
                    double brightness = wave*(0.58+0.42*Math.cos(i+t*13));
                    spark(q,STAR,0.12+(i%4)*0.07,a,GOLD,brightness);
                    if (sacred && i%3==0) quad(q.add(0,2,0),side(camera.subtract(q).normalize()).scale(0.6),
                            UP.scale(5),SHAFT,0xffdb94,0.48*wave);
                }
            }
            case "nephtear_spear" -> {
                Vec3 head = p.lerp(end,t);
                spark(head,STAR,0.33,t*4,SKY,fade);
                streak(p.lerp(end,Math.max(0,t-0.18)),head,0.16,SKY,fade);
            }
            case "nephtear_impact", "bargland" -> {
                boolean ice = id.equals("nephtear_impact");
                for (int i=0; i<12; i++) {
                    double a = i*2.39996;
                    Vec3 dir = new Vec3(Math.cos(a),0,Math.sin(a));
                    if (ice) spark(p.add(dir.scale(t*1.65)).add(0,wave*(0.6+i%4*0.35),0),
                            ICE,0.09+0.04*(i%3),a+t*4,SKY,fade);
                    else {
                        Vec3 tip = p.add(dir.scale(radius*Math.min(1,t*3))).add(0,0.09,0);
                        streak(p.add(dir.scale(radius * t * 0.4)).add(0, 0.1, 0), tip, 0.055, 0xb99b78, fade);
                        Vec3 debris = tip.add(0, wave * (0.35 + (i % 4) * 0.27), 0);
                        spark(debris, STONE, 0.15 + 0.045 * (i % 3), a + t * 2.7,
                                i % 2 == 0 ? 0x998474 : 0xbcaa8d, wave * fade);
                    }
                }
            }
            case "rust_clean", "bronze_cleansing", "mimic_detection", "see_through" -> {
                boolean scan = id.equals("mimic_detection") || id.equals("see_through");
                int tint = scan ? (id.equals("mimic_detection") ? 0xff6856 : SKY)
                        : id.equals("rust_clean") ? 0xc3edff : GOLD;
                double d = radius*Math.min(1,t/0.82);
                for (int i=0; i<n; i++) {
                    double a = 2*Math.PI*i/n + 0.35*t;
                    Vec3 q = p.add(d*Math.cos(a),0.21+wave*(0.25+i%3*0.13),d*Math.sin(a));
                    if (scan) streak(q,q.add(0,i%3==0 ? 1.1 : 0.42,0),0.08,tint,fade);
                    else spark(q,STAR,0.16+0.09*(i%3),a+t*5,tint,fade);
                }
            }
            case "barrier_hit" -> {
                Vec3 normal = end.subtract(p).normalize(), x = side(normal), y = x.cross(normal);
                double size = 0.18 + 0.53*t;
                quad(p,x.scale(size),y.scale(size*0.866),HEX,SKY,fade);
                quad(p,x.scale(size*1.7),y.scale(size*1.7),ARC,0xb5edff,0.57*fade);
            }
        }
    }
}
