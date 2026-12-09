package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncManaPacket(float currentMana, float maxMana, boolean suppressing) implements CustomPacketPayload {
    public static final Type<SyncManaPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_mana"));

    public static final StreamCodec<ByteBuf, SyncManaPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, SyncManaPacket::currentMana,
            ByteBufCodecs.FLOAT, SyncManaPacket::maxMana,
            ByteBufCodecs.BOOL, SyncManaPacket::suppressing,
            SyncManaPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
