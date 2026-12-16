package com.frieren.magic.client.renderer;

import com.frieren.magic.spell.BarrierPlane;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Flow strips share the Large material. UV.x selects seal, splash, ink or fire. */
final class BeamSpill {
    private BeamSpill() {}

    static void seal(VertexConsumer out, Matrix4f mat, Vec3 center, Vec3 axis, double radius,
                     float age, float opacity, Vec3 camera, boolean low) {
        Vec3 right = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 up = right.cross(axis);
        int count = low ? 9 : 17;
        for (int i=0; i<count; i++) {
            double a = i * 2.399963;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            double wave = .5 + .5*Math.sin(i*37.3 + age*4.3);
            Vec3 root = center.add(radial.scale(radius*.98)).subtract(axis.scale(.07));
            Vec3 bend = root.add(radial.scale(radius*(.11+.09*wave))).subtract(axis.scale(radius*.08));
            Vec3 tip = bend.subtract(axis.scale(radius*(.38+.48*wave)))
                    .add(radial.scale(radius*.045*Math.sin(i*7.)));
            strip(out,mat,camera,root,bend,tip,radial,radius*(.032+.053*wave),10,age,i,opacity,null);
        }
    }

    static void impact(VertexConsumer out, Matrix4f mat, BarrierPlane plane, Vec3 axisPoint, Vec3 axis,
                       double radius, double remaining, double slope, float age, float fade, Vec3 camera, boolean low) {
        boolean fire = slope > 0;
        Vec3 normal = plane.normal();
        Vec3 right = plane.right(), up = plane.up();
        int count = low ? 10 : 19;
        // Only emit splashes where the incident footprint meets an intact facet.
        for (int i=0; i<count; i++) {
            double a = i*2.399963;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 edge = null;
            for (double d=Math.min(2.85, radius+axisPoint.distanceTo(plane.center())); d>=0; d-=.18) {
                Vec3 p = plane.center().add(radial.scale(d));
                if (p.subtract(axisPoint).cross(axis).lengthSqr() <= radius*radius && plane.at(p)!=null) {
                    edge=p;
                    break;
                }
            }
            if (edge==null) continue;
            double pulse = .5+.5*Math.sin(6.7*age+i*12.3+Math.sin(3*age+i));
            Vec3 root = edge.add(normal.scale(.09));
            Vec3 bend = root.add(radial.scale(.4+.47*pulse)).add(normal.scale(.17));
            Vec3 tip = bend.add(radial.scale(.7+1.53*pulse)).add(normal.scale(.3+pulse*.9))
                    .add(normal.cross(radial).scale(.36*Math.sin(i*4.7+age*3)));
            strip(out,mat,camera,root,bend,tip,normal.cross(radial),.19+.23*pulse,
                    fire?16:12,age,i,fade,plane);
        }
        if (remaining <= .03) return;
        // Sample the real honeycomb, including the empty outer columns. Each
        // stream starts inside its own aperture and travels behind the shield.
        double step = BarrierPlane.RADIUS*1.5;
        int columns = Math.min(20,(int)Math.ceil(radius/step/Math.max(.32,-axis.dot(normal)))+1);
        int rows = Math.min(18,(int)Math.ceil(radius/BarrierPlane.HEIGHT/Math.max(.32,-axis.dot(normal)))+1);
        Vec3 offset = axisPoint.subtract(plane.center());
        int cx = (int)Math.round(offset.dot(right)/step);
        int cy = (int)Math.round(offset.dot(up)/BarrierPlane.HEIGHT);
        for (int x=cx-columns; x<=cx+columns; x++) for (int y=cy-rows; y<=cy+rows; y++) {
            double dx = step*x, dy = BarrierPlane.HEIGHT*(y+.5*(x&1));
            boolean outside = Math.hypot(dx/2.52,dy/2.05)>1;
            if (outside && low && ((x+y)&1)!=0) continue;
            Vec3 root = plane.center().add(right.scale(dx)).add(up.scale(dy));
            Vec3 delta = root.subtract(axisPoint);
            double forward = delta.dot(axis);
            Vec3 lateral = delta.subtract(axis.scale(forward));
            if (lateral.lengthSqr()>radius*radius || (!outside && plane.at(root)!=null)) continue;
            double length = remaining-forward;
            if (length<=.03) continue;
            int seed = x*73+y*37;
            Vec3 flow = axis.add(lateral.scale(slope/Math.max(.01,radius)));
            if (flow.dot(normal)>=-.001) continue;
            // The broad sheet breaks into short, diverging tongues along the
            // rim. Only jets through actual holes retain the full visual range.
            int mode = fire ? 16 : outside ? 18 : 14;
            if (outside) {
                double pulse = .5 + .5*Math.sin(seed*1.73 - age*5.2);
                length = Math.min(length, 1.3 + 2.9*pulse + .7*Math.cos(seed*2.7));
                Vec3 outward = right.scale(dx).add(up.scale(dy)).normalize();
                flow = flow.add(outward.scale(.22 + .18*pulse));
            }
            Vec3 tip = root.add(flow.scale(length));
            double width = outside ? (low ? .49 : .34) : .155 + .067 * Math.sin(seed*3.67 + age*4.);

            // The incident bell narrows at the shield. Feed the bypass from
            // inside that neck, otherwise the outer ribbons float in mid-air.
            Vec3 eyeSide = flow.cross(camera.subtract(root));
            Vec3 lip = eyeSide.subtract(normal.scale(eyeSide.dot(normal)));
            lip = lip.lengthSqr()<1.e-8 ? right : lip.normalize();
            double feed = Math.min(fire ? 1.45 : 2.15, radius*.77);
            Vec3 base = front(axisPoint.subtract(axis.scale(feed)).add(lateral.scale(.38)),plane);
            Vec3 elbow = root.subtract(flow.scale(.43*feed));
            Vec3 lastL = base, lastR = base;
            for (int j=0; j<=4; j++) {
                float u = j*.25f;
                Vec3 p = base.lerp(elbow,u).lerp(elbow.lerp(root,u),u);
                Vec3 half = lip.scale(width*(.7+.3*u));
                Vec3 l = p.subtract(half), r = p.add(half);
                if (j>0) {
                    vertex(out,mat,lastL,mode+(u-.25f)*.38f,0,(seed&255)/255f,fade);
                    vertex(out,mat,l,mode+u*.38f,0,(seed&255)/255f,fade);
                    vertex(out,mat,r,mode+u*.38f,1,(seed&255)/255f,fade);
                    vertex(out,mat,lastR,mode+(u-.25f)*.38f,1,(seed&255)/255f,fade);
                }
                lastL=l;
                lastR=r;
            }
            strip(out,mat,camera,root,root.lerp(tip,.5),tip,lip,width,mode,age,seed,fade,null);
        }
    }

    private static void strip(VertexConsumer out, Matrix4f mat, Vec3 eye, Vec3 root, Vec3 bend, Vec3 tip,
                              Vec3 across, double width, int mode, float age, int seed, float fade, BarrierPlane clip) {
        Vec3 dir = tip.subtract(root);
        Vec3 view = dir.cross(eye.subtract(root));
        Vec3 side = view.lengthSqr()<1e-8 ? across : view.normalize();
        // Keep the entire root on the aperture, even with oblique incidence.
        Vec3 rootSide = side;
        if (mode>=14 && clip==null) rootSide = side.dot(across)<0 ? across.scale(-1) : across;
        Vec3 previousL = root, previousR = root;
        int steps = mode>=14 && clip==null ? 5 : 12;
        float phase = (seed & 255)/255f;
        for (int i=0; i<=steps; i++) {
            float u = (float)i/steps;
            double wave = Math.sin(8*u-6*age+seed)+.39*Math.sin(17*u-9*age+seed*3);
            Vec3 p = root.lerp(bend,u).lerp(bend.lerp(tip,u),u)
                    .add(across.scale(width*wave*u*(mode==10?.43:.23)));
            double w = width*(1+.14*wave*u)*(1-.98*u*u*u);
            Vec3 span = rootSide.lerp(side, Math.min(1, u*5)).scale(w);
            Vec3 l=p.subtract(span), r=p.add(span);
            if (clip!=null) {
                l=front(l,clip);
                r=front(r,clip);
            }
            if (i>0) {
                float origin = mode>=14 && clip==null ? .38f : 0f;
                float prev = mode+origin+(1-origin)*(i-1f)/steps;
                float next = mode+origin+(1-origin)*u;
                vertex(out,mat,previousL,prev,0,phase,fade);
                vertex(out,mat,l,next,0,phase,fade);
                vertex(out,mat,r,next,1,phase,fade);
                vertex(out,mat,previousR,prev,1,phase,fade);
            }
            previousL=l;
            previousR=r;
        }
    }

    static Vec3 front(Vec3 p, BarrierPlane plane) {
        double d=p.subtract(plane.center()).dot(plane.normal());
        return d>=.035 ? p : p.add(plane.normal().scale(.035-d));
    }

    private static void vertex(VertexConsumer out, Matrix4f mat, Vec3 p, float u, float v, float seed, float fade) {
        out.addVertex(mat,(float)p.x,(float)p.y,(float)p.z).setUv(u,v).setColor(seed,.5f,1f,fade);
    }
}
