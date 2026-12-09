package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncAonEasyModePacket(boolean easyMode, boolean debugMode) implements CustomPacketPayload {

    public static final Type<SyncAonEasyModePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_aon_easy_mode"));

    public static final StreamCodec<ByteBuf, SyncAonEasyModePacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                ByteBufCodecs.BOOL.encode(buf, pkt.easyMode);
                ByteBufCodecs.BOOL.encode(buf, pkt.debugMode);
            },
            buf -> new SyncAonEasyModePacket(ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
