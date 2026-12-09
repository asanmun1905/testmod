package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncBlackHolePacket(
        int id,
        double x,
        double y,
        double z,
        float rs,
        float supernovaProgress,
        boolean remove
) implements CustomPacketPayload {

    public static final Type<SyncBlackHolePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_black_hole"));

    public static final StreamCodec<ByteBuf, SyncBlackHolePacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.VAR_INT.encode(buf, pkt.id);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.x);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.y);
                ByteBufCodecs.DOUBLE.encode(buf, pkt.z);
                ByteBufCodecs.FLOAT.encode(buf, pkt.rs);
                ByteBufCodecs.FLOAT.encode(buf, pkt.supernovaProgress);
                ByteBufCodecs.BOOL.encode(buf, pkt.remove);
            },
            buf -> new SyncBlackHolePacket(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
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
