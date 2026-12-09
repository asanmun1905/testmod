package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.aondor.AonPlane;
import com.frieren.magic.aondor.AonStroke;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/**
 * Paquete Servidor -> Cliente para sincronizar trazos visibles a otros jugadores
 * y notificar destello/apagado por fallo o expiración por inactividad.
 */
public record SyncAonStrokesPacket(
        UUID ownerId,
        byte state,
        AonPlane plane,
        List<AonStroke> strokes
) implements CustomPacketPayload {

    public static final byte STATE_DRAWING = 0;
    public static final byte STATE_FIZZLE_FAIL = 1;
    public static final byte STATE_REMOVE = 2;

    public static final Type<SyncAonStrokesPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_aon_strokes"));

    public static final StreamCodec<ByteBuf, SyncAonStrokesPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                UUIDUtil.STREAM_CODEC.encode(buf, pkt.ownerId);
                ByteBufCodecs.BYTE.encode(buf, pkt.state);
                DrawAonPacket.writePlane(buf, pkt.plane);
                DrawAonPacket.writeStrokes(buf, pkt.strokes);
            },
            buf -> new SyncAonStrokesPacket(
                    UUIDUtil.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.BYTE.decode(buf),
                    DrawAonPacket.readPlane(buf),
                    DrawAonPacket.readStrokes(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
