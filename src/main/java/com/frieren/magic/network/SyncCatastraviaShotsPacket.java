package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Paquete único por tick con el lote de disparos de agujas de Catastravia.
 * El servidor envía solo origen, dirección, foco y semilla; el cliente simula la trayectoria.
 */
public record SyncCatastraviaShotsPacket(
        int castId,
        int targetEntityId,
        double tx,
        double ty,
        double tz,
        List<Shot> shots
) implements CustomPacketPayload {

    public record Shot(
            byte focusIndex,
            float ox,
            float oy,
            float oz,
            float dx,
            float dy,
            float dz,
            int seed
    ) {}

    public static final Type<SyncCatastraviaShotsPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_catastravia_shots"));

    public static final StreamCodec<ByteBuf, SyncCatastraviaShotsPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.VAR_INT.encode(buf, pkt.castId);
                ByteBufCodecs.VAR_INT.encode(buf, pkt.targetEntityId);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.tx);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.ty);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.tz);
                ByteBufCodecs.VAR_INT.encode(buf, pkt.shots.size());
                for (Shot s : pkt.shots) {
                    ByteBufCodecs.BYTE.encode(buf, s.focusIndex);
                    ByteBufCodecs.FLOAT.encode(buf, s.ox);
                    ByteBufCodecs.FLOAT.encode(buf, s.oy);
                    ByteBufCodecs.FLOAT.encode(buf, s.oz);
                    ByteBufCodecs.FLOAT.encode(buf, s.dx);
                    ByteBufCodecs.FLOAT.encode(buf, s.dy);
                    ByteBufCodecs.FLOAT.encode(buf, s.dz);
                    ByteBufCodecs.VAR_INT.encode(buf, s.seed);
                }
            },
            buf -> {
                int castId = ByteBufCodecs.VAR_INT.decode(buf);
                int targetId = ByteBufCodecs.VAR_INT.decode(buf);
                double tx = ByteBufCodecs.DOUBLE.decode(buf);
                double ty = ByteBufCodecs.DOUBLE.decode(buf);
                double tz = ByteBufCodecs.DOUBLE.decode(buf);
                int count = Math.min(64, ByteBufCodecs.VAR_INT.decode(buf));
                List<Shot> shots = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    shots.add(new Shot(
                            ByteBufCodecs.BYTE.decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.VAR_INT.decode(buf)
                    ));
                }
                return new SyncCatastraviaShotsPacket(castId, targetId, tx, ty, tz, shots);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
