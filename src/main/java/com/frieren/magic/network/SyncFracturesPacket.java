package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record SyncFracturesPacket(UUID owner, long mask, boolean shattered) implements CustomPacketPayload {
    public static final Type<SyncFracturesPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_fractures"));

    public static final StreamCodec<ByteBuf, SyncFracturesPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SyncFracturesPacket::owner,
            ByteBufCodecs.VAR_LONG, SyncFracturesPacket::mask,
            ByteBufCodecs.BOOL, SyncFracturesPacket::shattered,
            SyncFracturesPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
