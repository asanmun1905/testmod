package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Sincroniza Servidor -> Cliente los niveles de maestría (1..5) por cada Aon del jugador.
 */
public record SyncAonMasteryPacket(Map<String, Integer> levels) implements CustomPacketPayload {

    public static final Type<SyncAonMasteryPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_aon_mastery"));

    public static final StreamCodec<ByteBuf, SyncAonMasteryPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.VAR_INT.encode(buf, pkt.levels.size());
                for (var entry : pkt.levels.entrySet()) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, entry.getKey());
                    ByteBufCodecs.VAR_INT.encode(buf, entry.getValue());
                }
            },
            buf -> {
                int count = ByteBufCodecs.VAR_INT.decode(buf);
                Map<String, Integer> map = new HashMap<>(count);
                for (int i = 0; i < count; i++) {
                    String k = ByteBufCodecs.STRING_UTF8.decode(buf);
                    int v = ByteBufCodecs.VAR_INT.decode(buf);
                    map.put(k, v);
                }
                return new SyncAonMasteryPacket(map);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
