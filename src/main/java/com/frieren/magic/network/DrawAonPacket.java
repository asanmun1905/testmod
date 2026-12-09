package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.aondor.AonPlane;
import com.frieren.magic.aondor.AonStroke;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Paquete Cliente -> Servidor con el plano y los trazos actuales de AonDor.
 * action: 0 = SYNC_LIVE, 1 = ACTIVATE, 2 = CANCEL, 3 = ARM, 4 = QUEUE_MODIFIER.
 */
public record DrawAonPacket(
        byte action,
        AonPlane plane,
        List<AonStroke> strokes
) implements CustomPacketPayload {

    public static final byte ACTION_SYNC_LIVE = 0;
    public static final byte ACTION_ACTIVATE = 1;
    public static final byte ACTION_CANCEL = 2;
    public static final byte ACTION_ARM = 3;
    public static final byte ACTION_QUEUE_MODIFIER = 4;

    public static final Type<DrawAonPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "draw_aon"));

    public static final StreamCodec<ByteBuf, DrawAonPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.BYTE.encode(buf, pkt.action);
                writePlane(buf, pkt.plane);
                writeStrokes(buf, pkt.strokes);
            },
            buf -> new DrawAonPacket(
                    ByteBufCodecs.BYTE.decode(buf),
                    readPlane(buf),
                    readStrokes(buf)
            )
    );

    public static void writePlane(ByteBuf buf, AonPlane p) {
        ByteBufCodecs.DOUBLE.encode(buf, p.origin().x);
        ByteBufCodecs.DOUBLE.encode(buf, p.origin().y);
        ByteBufCodecs.DOUBLE.encode(buf, p.origin().z);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.normal().x);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.normal().y);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.normal().z);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.uAxis().x);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.uAxis().y);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.uAxis().z);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.vAxis().x);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.vAxis().y);
        ByteBufCodecs.FLOAT.encode(buf, (float) p.vAxis().z);
        ByteBufCodecs.BOOL.encode(buf, p.onBlock());
        ByteBufCodecs.VAR_INT.encode(buf, p.blockPos().getX());
        ByteBufCodecs.VAR_INT.encode(buf, p.blockPos().getY());
        ByteBufCodecs.VAR_INT.encode(buf, p.blockPos().getZ());
        ByteBufCodecs.FLOAT.encode(buf, p.maxHalfExtent());
    }

    public static AonPlane readPlane(ByteBuf buf) {
        Vec3 origin = new Vec3(
                ByteBufCodecs.DOUBLE.decode(buf),
                ByteBufCodecs.DOUBLE.decode(buf),
                ByteBufCodecs.DOUBLE.decode(buf)
        );
        Vec3 normal = new Vec3(
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf)
        );
        Vec3 uAxis = new Vec3(
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf)
        );
        Vec3 vAxis = new Vec3(
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf),
                ByteBufCodecs.FLOAT.decode(buf)
        );
        boolean onBlock = ByteBufCodecs.BOOL.decode(buf);
        BlockPos bp = new BlockPos(
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf)
        );
        float maxExt = ByteBufCodecs.FLOAT.decode(buf);
        return new AonPlane(origin, normal, uAxis, vAxis, onBlock, bp, maxExt);
    }

    public static void writeStrokes(ByteBuf buf, List<AonStroke> strokes) {
        int sc = Math.min(128, strokes.size());
        ByteBufCodecs.VAR_INT.encode(buf, sc);
        for (int i = 0; i < sc; i++) {
            AonStroke s = strokes.get(i);
            ByteBufCodecs.BYTE.encode(buf, (byte) s.getWidthLevel());
            List<AonStroke.Pt> pts = s.getPoints();
            int pc = Math.min(512, pts.size());
            ByteBufCodecs.VAR_INT.encode(buf, pc);
            for (int j = 0; j < pc; j++) {
                AonStroke.Pt pt = pts.get(j);
                ByteBufCodecs.FLOAT.encode(buf, pt.u());
                ByteBufCodecs.FLOAT.encode(buf, pt.v());
            }
        }
    }

    public static List<AonStroke> readStrokes(ByteBuf buf) {
        int sc = Math.max(0, Math.min(128, ByteBufCodecs.VAR_INT.decode(buf)));
        List<AonStroke> strokes = new ArrayList<>(sc);
        for (int i = 0; i < sc; i++) {
            int level = ByteBufCodecs.BYTE.decode(buf);
            int pc = Math.max(0, Math.min(512, ByteBufCodecs.VAR_INT.decode(buf)));
            List<AonStroke.Pt> pts = new ArrayList<>(pc);
            for (int j = 0; j < pc; j++) {
                pts.add(new AonStroke.Pt(
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)
                ));
            }
            strokes.add(new AonStroke(pts, level));
        }
        return strokes;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
