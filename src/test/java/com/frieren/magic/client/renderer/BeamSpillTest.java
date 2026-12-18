package com.frieren.magic.client.renderer;

import com.frieren.magic.spell.BarrierPlane;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BeamSpillTest {
    private final List<Vec3> vertices = new ArrayList<>();
    private final VertexConsumer out = (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
            new Class[]{VertexConsumer.class}, (proxy,method,args) -> {
                if (method.getName().equals("addVertex")) {
                    int n=args.length;
                    vertices.add(new Vec3((float)args[n-3],(float)args[n-2],(float)args[n-1]));
                }
                return proxy;
            });
    private static final Vec3 Z = new Vec3(0,0,1), X = new Vec3(1,0,0), Y = new Vec3(0,1,0);
    private final Matrix4f matrix = new Matrix4f();

    @Test void sealRootsStayAtTheLip() {
        BeamSpill.seal(out,matrix,Vec3.ZERO,Z,6,1,1,X.scale(10),false);
        int lip = 96*4;
        assertEquals(lip + 17*12*4, vertices.size());
        assertTrue(vertices.get(0).distanceTo(vertices.get(lip-3)) < 1e-5);
        for (int i=lip;i<vertices.size();i+=48) {
            Vec3 p=vertices.get(i).lerp(vertices.get(i+3),.5);
            assertEquals(5.88,Math.hypot(p.x,p.y),.0001);
        }
    }

    @Test void onlyOpenCellsTransmitInkAndFire() {
        var whole=new BarrierPlane(Vec3.ZERO,Z,X,Y,1);
        var hole=new BarrierPlane(Vec3.ZERO,Z,X,Y,1,whole.at(Vec3.ZERO).bit());
        for (double slope : new double[]{0,.25}) for (boolean low : new boolean[]{true,false}) {
            for (var plane : List.of(whole,hole)) {
                vertices.clear();
                BeamSpill.impact(out,matrix,plane,Vec3.ZERO,Z.scale(-1),1.1,4,slope,.3f,1,X.scale(10),low);
                if (plane==whole && slope==0) assertTrue(vertices.isEmpty(), "No overflow inside a covered footprint");
                assertEquals(plane==hole,vertices.stream().anyMatch(p -> p.z < -.1));
                for (Vec3 p : vertices) if (p.z<=0) assertTrue(whole.at(Vec3.ZERO).contains(p.x,p.y));
            }
            vertices.clear();
            BeamSpill.impact(out,matrix,whole,Vec3.ZERO,Z.scale(-1),3.2,4,slope,.3f,1,X.scale(10),low);
            assertTrue(vertices.stream().anyMatch(p -> p.z < -1));
            for (Vec3 p : vertices) if (p.z==0) assertTrue(p.length()>1.7);
            for (int i=0; i<vertices.size(); i+=4) {
                if (vertices.get(i).z==0 && vertices.get(i+1).z<0) {
                    Vec3 root = vertices.get(i).lerp(vertices.get(i+3),.5);
                    assertNull(whole.at(root));
                    assertTrue(root.length()<2.95, "Jet detached from the rim");
                    if (slope==0) {
                        Vec3 tip = vertices.get(i+33).lerp(vertices.get(i+34),.5);
                        assertTrue(tip.subtract(root).cross(Z).length()<.09, "Jet turned away from beam");
                    }
                }
            }
        }
    }
}
