package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record SyncBarrierPacket(UUID playerId, boolean active, float integrity, long broken) implements CustomPacketPayload {
    public static final Type<SyncBarrierPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_barrier"));

    public static final StreamCodec<ByteBuf, SyncBarrierPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SyncBarrierPacket::playerId,
            ByteBufCodecs.BOOL, SyncBarrierPacket::active,
            ByteBufCodecs.FLOAT, SyncBarrierPacket::integrity,
            ByteBufCodecs.VAR_LONG, SyncBarrierPacket::broken,
            SyncBarrierPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
