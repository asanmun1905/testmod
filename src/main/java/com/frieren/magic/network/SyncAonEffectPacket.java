package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Paquete Servidor -> Cliente para efectos persistentes de AonDor (Ehe, Edo, Ashe).
 * effectType: 1 = EHE_COLUMN, 2 = EDO_WALL, 3 = ASHE_LIGHT
 */
public record SyncAonEffectPacket(
        int id,
        byte effectType,
        double x, double y, double z,
        float dx, float dy, float dz,
        float ux, float uy, float uz,
        float vx, float vy, float vz,
        float sizeA,
        float sizeB,
        float lifeProgress,
        boolean remove
) implements CustomPacketPayload {

    public static final byte TYPE_EHE = 1;
    public static final byte TYPE_EDO = 2;
    public static final byte TYPE_ASHE = 3;

    public static final Type<SyncAonEffectPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_aon_effect"));

    public static final StreamCodec<ByteBuf, SyncAonEffectPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.VAR_INT.encode(buf, pkt.id);
                ByteBufCodecs.BYTE.encode(buf, pkt.effectType);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.x);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.y);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.z);
                ByteBufCodecs.FLOAT.encode(buf, pkt.dx);
                ByteBufCodecs.FLOAT.encode(buf, pkt.dy);
                ByteBufCodecs.FLOAT.encode(buf, pkt.dz);
                ByteBufCodecs.FLOAT.encode(buf, pkt.ux);
                ByteBufCodecs.FLOAT.encode(buf, pkt.uy);
                ByteBufCodecs.FLOAT.encode(buf, pkt.uz);
                ByteBufCodecs.FLOAT.encode(buf, pkt.vx);
                ByteBufCodecs.FLOAT.encode(buf, pkt.vy);
                ByteBufCodecs.FLOAT.encode(buf, pkt.vz);
                ByteBufCodecs.FLOAT.encode(buf, pkt.sizeA);
                ByteBufCodecs.FLOAT.encode(buf, pkt.sizeB);
                ByteBufCodecs.FLOAT.encode(buf, pkt.lifeProgress);
                ByteBufCodecs.BOOL.encode(buf, pkt.remove);
            },
            buf -> new SyncAonEffectPacket(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BYTE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
