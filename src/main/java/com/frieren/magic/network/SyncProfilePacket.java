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
        int maxSlots,
        List<Integer> masteryXp
) implements CustomPacketPayload {

    public SyncProfilePacket {
        if (masteryXp.size() != unlockedSpells.size()) throw new IllegalArgumentException("Invalid mastery count");
    }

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
                packet.masteryXp().forEach(xp -> ByteBufCodecs.VAR_INT.encode(buf, xp));
            },
            buf -> {
                String race = ByteBufCodecs.STRING_UTF8.decode(buf);
                int xp = ByteBufCodecs.INT.decode(buf);
                String rank = ByteBufCodecs.STRING_UTF8.decode(buf);
                var known = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf);
                var equipped = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf);
                String selected = ByteBufCodecs.STRING_UTF8.decode(buf);
                int slots = ByteBufCodecs.INT.decode(buf);
                var mastery = new java.util.ArrayList<Integer>(known.size());
                for (int i = 0; i < known.size(); i++) mastery.add(ByteBufCodecs.VAR_INT.decode(buf));
                return new SyncProfilePacket(race, xp, rank, known, equipped, selected, slots, mastery);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
