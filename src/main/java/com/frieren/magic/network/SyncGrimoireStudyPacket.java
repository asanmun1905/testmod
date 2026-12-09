package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncGrimoireStudyPacket(String spellId, int percent) implements CustomPacketPayload {
    public static final Type<SyncGrimoireStudyPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_grimoire_study"));
    public static final StreamCodec<ByteBuf, SyncGrimoireStudyPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SyncGrimoireStudyPacket::spellId,
            ByteBufCodecs.INT, SyncGrimoireStudyPacket::percent,
            SyncGrimoireStudyPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
