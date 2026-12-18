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
        lip(out,mat,center,axis,radius,age,opacity,low);
        int count = low ? 9 : 17;
        for (int i=0; i<count; i++) {
            double a = i * 2.399963 + .055*Math.sin(age*2.7 + i);
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            double wave = .5 + .5*Math.sin(i*37.3 + age*4.3);
            Vec3 root = center.add(radial.scale(radius*.98)).subtract(axis.scale(.07));
            // Preserve a sightline to the caster at the middle of the disc.
            double clearance = .21 + .79*SpellContours.smooth((Math.abs(Math.sin(a))-.12)/.41);
            Vec3 bend = root.add(radial.scale(radius*(.06+.13*wave))).subtract(axis.scale(radius*.08));
            Vec3 tip = bend.subtract(axis.scale(radius*clearance*(.26+.49*wave)))
                    .add(radial.scale(radius*.13*Math.sin(i*7.+age*3)));
            strip(out,mat,camera,root,bend,tip,radial,radius*clearance*(.034+.065*wave),10,age,i,opacity,null);
        }
    }

    // A continuous lip sits just behind the glyph. The outer marks rotate
    // independently of the texture, so they read even at grazing angles.
    static void lip(VertexConsumer out, Matrix4f mat, Vec3 center, Vec3 axis, double radius,
                    float age, float opacity, boolean low) {
        Vec3 right = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 up = right.cross(axis);
        Vec3 origin = center.subtract(axis.scale(.082));
        int segments = low ? 48 : 96;
        Vec3 last = right;
        for (int i=1; i<=segments; i++) {
            double a = 2*Math.PI*i/segments;
            Vec3 next = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            float u = 20 + (i-1f)/segments, v = 20 + (float)i/segments;
            float phase = age*.08f % 1;
            vertex(out,mat,origin.add(last.scale(radius*.94)),u,0,phase,opacity);
            vertex(out,mat,origin.add(next.scale(radius*.94)),v,0,phase,opacity);
            vertex(out,mat,origin.add(next.scale(radius*1.03)),v,1,phase,opacity);
            vertex(out,mat,origin.add(last.scale(radius*1.03)),u,1,phase,opacity);
            last = next;
        }
    }

    static void impact(VertexConsumer out, Matrix4f mat, BarrierPlane plane, Vec3 axisPoint, Vec3 axis,
                       double radius, double remaining, double slope, float age, float fade, Vec3 camera, boolean low) {
        boolean fire = slope > 0;
        Vec3 normal = plane.normal();
        Vec3 right = plane.right(), up = plane.up();
        if (fire) {
            // Flames spread along the incident face, consuming themselves at
            // the tips. Never start a tongue in a missing facet.
            int count = low ? 8 : 15;
            for (int i=0; i<count; i++) {
                double a = i*2.399963;
                Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                Vec3 edge = null;
                for (double d=2.8; d>=0; d-=.09) {
                    Vec3 p = plane.center().add(radial.scale(d));
                    if (p.subtract(axisPoint).cross(axis).lengthSqr() <= radius*radius && plane.at(p)!=null) {
                        edge=p;
                        break;
                    }
                }
                if (edge==null) continue;
                Vec3 root = edge.add(normal.scale(.085));
                Vec3 tangent = normal.cross(radial);
                double reach = Math.min(1.95,.58+radius*.51) * (.90+.19*Math.sin(i*17.));
                Vec3 bend = root.add(radial.scale(.56*reach)).add(normal.scale(.12));
                Vec3 tip = root.add(radial.scale(reach)).add(0,.27,0)
                        .add(tangent.scale(.16*Math.sin(i*2.1))).add(normal.scale(.14));
                strip(out,mat,camera,root,bend,tip,tangent,Math.min(.5,.12+radius*.22),
                        16,age,i*37,fade,plane);
            }
        }
        if (remaining <= .03) return;
        // A free edge is a boundary between one live hex and empty space.
        // Sample six neighbours in the hex basis, never the entire beam disc.
        for (var cell : BarrierPlane.CELLS) {
            Vec3 center = plane.center().add(right.scale(cell.x())).add(up.scale(cell.y()));
            if (plane.presence(cell)<=.08f) {
                jet(out,mat,plane,axisPoint,axis,center,right,radius,remaining,fire,
                        age,cell.index()*71,fade,camera,true);
                continue;
            }
            if (center.subtract(axisPoint).cross(axis).length() > radius+BarrierPlane.RADIUS) continue;
            for (int k=0;k<6;k++) {
                double angle = (k+.5)*Math.PI/3;
                Vec3 outward = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 neighbour = center.add(outward.scale(BarrierPlane.HEIGHT));
                if (plane.at(neighbour)!=null) continue;
                // Broken cells already have a single jet through their centre.
                if (plane.broken()!=0 && BarrierPlane.CELLS.stream().anyMatch(c ->
                        (plane.broken() & c.bit())!=0 && c.contains(cell.x()+Math.cos(angle)*BarrierPlane.HEIGHT,
                                cell.y()+Math.sin(angle)*BarrierPlane.HEIGHT))) continue;
                int seed = cell.index()*73+k*37;
                if (Math.floorMod(seed, low ? 5 : 3)!=0) continue;
                Vec3 rim = center.add(outward.scale(BarrierPlane.HEIGHT*.5));
                if (rim.subtract(axisPoint).cross(axis).lengthSqr()>radius*radius) continue;
                Vec3 root = rim.add(outward.scale(.09));
                jet(out,mat,plane,axisPoint,axis,root,normal.cross(outward),radius,remaining,
                        fire,age,seed,fade,camera,false);
            }
        }
    }

    private static void jet(VertexConsumer out, Matrix4f mat, BarrierPlane plane, Vec3 axisPoint,
                            Vec3 axis, Vec3 root, Vec3 lip, double radius, double remaining,
                            boolean fire, float age, int seed, float fade, Vec3 camera, boolean hole) {
        Vec3 delta = root.subtract(axisPoint);
        if (delta.cross(axis).lengthSqr()>radius*radius || plane.at(root)!=null) return;
        double length = remaining-delta.dot(axis);
        double variant = .5+.5*Math.sin(seed*13.47);
        if (fire) length = Math.min(length, .66+variant*.82);
        else if (!hole) length = Math.min(length, 2.4+variant*3.1);
        if (length<=.03) return;
        double width = hole ? .16 : .16+.06*variant;
        // At concave corners the neighbouring intact edge can be very close.
        while (width>.035 && (plane.at(root.add(lip.scale(width)))!=null
                || plane.at(root.subtract(lip.scale(width)))!=null)) width *= .7;
        Vec3 tip = root.add(axis.scale(length));
        // The fluid moves along the incident direction. Only its surface ripples.
        strip(out,mat,camera,root,root.lerp(tip,.5),tip,lip,width,fire?16:14,age,seed,fade,null);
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
        int steps = mode>=14 && clip==null ? 9 : 12;
        float phase = (seed & 255)/255f;
        for (int i=0; i<=steps; i++) {
            float u = (float)i/steps;
            double wave = Math.sin(8*u-6*age+seed)+.39*Math.sin(17*u-9*age+seed*3);
            Vec3 p = root.lerp(bend,u).lerp(bend.lerp(tip,u),u)
                    .add(across.scale(width*wave*u*(mode==10?.43:mode==14?.07:.19)));
            if (mode == 10) {
                double offset = Math.sin(Math.PI*u) * (.58*Math.sin(10*u-5*age+seed)
                        + .31*Math.sin(19*u-7*age+seed*3));
                p = p.add(side.scale(width*offset));
            }
            double w = width*(1+.14*wave*u)*(mode==16 ? 1-.97*u : 1-.98*u*u*u);
            Vec3 span = rootSide.lerp(side, Math.min(1, u*5)).scale(w);
            Vec3 l=p.subtract(span), r=p.add(span);
            if (clip!=null) {
                l=front(l,clip);
                r=front(r,clip);
            }
            if (i>0) {
                float prev = mode+(i-1f)/steps;
                float next = mode+u;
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
