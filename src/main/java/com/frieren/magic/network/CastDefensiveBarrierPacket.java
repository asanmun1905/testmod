package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CastDefensiveBarrierPacket(boolean active) implements CustomPacketPayload {
    public static final Type<CastDefensiveBarrierPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "cast_defensive_barrier"));

    public static final StreamCodec<ByteBuf, CastDefensiveBarrierPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CastDefensiveBarrierPacket::active,
            CastDefensiveBarrierPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
