package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncCatastraviaPacket(
        int id,
        int casterId,
        byte phase,
        int phaseTick,
        double ox,
        double oy,
        double oz,
        double tx,
        double ty,
        double tz,
        int targetEntityId,
        boolean barrierShattered,
        boolean remove
) implements CustomPacketPayload {

    public static final Type<SyncCatastraviaPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_catastravia"));

    public static final StreamCodec<ByteBuf, SyncCatastraviaPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.VAR_INT.encode(buf, pkt.id);
                ByteBufCodecs.VAR_INT.encode(buf, pkt.casterId);
                ByteBufCodecs.BYTE.encode(buf, pkt.phase);
                ByteBufCodecs.VAR_INT.encode(buf, pkt.phaseTick);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.ox);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.oy);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.oz);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.tx);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.ty);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.tz);
                ByteBufCodecs.VAR_INT.encode(buf, pkt.targetEntityId);
                ByteBufCodecs.BOOL.encode(buf, pkt.barrierShattered);
                ByteBufCodecs.BOOL.encode(buf, pkt.remove);
            },
            buf -> new SyncCatastraviaPacket(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BYTE.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
