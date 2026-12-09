package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToggleSuppressionPacket() implements CustomPacketPayload {
    public static final Type<ToggleSuppressionPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "toggle_suppression"));

    public static final StreamCodec<ByteBuf, ToggleSuppressionPacket> STREAM_CODEC = StreamCodec.unit(new ToggleSuppressionPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
