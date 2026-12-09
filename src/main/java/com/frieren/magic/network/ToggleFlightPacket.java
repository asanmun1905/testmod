package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ToggleFlightPacket() implements CustomPacketPayload {
    public static final Type<ToggleFlightPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "toggle_flight"));

    public static final StreamCodec<ByteBuf, ToggleFlightPacket> STREAM_CODEC =
            StreamCodec.unit(new ToggleFlightPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
