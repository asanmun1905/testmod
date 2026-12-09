package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record SyncProfilePacket(
        String race,
        int totalXp,
        String rank,
        List<String> unlockedSpells,
        List<String> equippedSpells,
        String selectedSpell,
        int maxSlots
) implements CustomPacketPayload {

    public static final Type<SyncProfilePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_profile"));

    public static final StreamCodec<ByteBuf, SyncProfilePacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, packet.race());
                ByteBufCodecs.INT.encode(buf, packet.totalXp());
                ByteBufCodecs.STRING_UTF8.encode(buf, packet.rank());
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, packet.unlockedSpells());
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, packet.equippedSpells());
                ByteBufCodecs.STRING_UTF8.encode(buf, packet.selectedSpell());
                ByteBufCodecs.INT.encode(buf, packet.maxSlots());
            },
            buf -> new SyncProfilePacket(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf),
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.INT.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
