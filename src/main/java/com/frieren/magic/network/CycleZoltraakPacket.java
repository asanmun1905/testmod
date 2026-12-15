package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CycleZoltraakPacket() implements CustomPacketPayload {
    public static final Type<CycleZoltraakPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "cycle_zoltraak"));
    public static final StreamCodec<ByteBuf, CycleZoltraakPacket> CODEC = StreamCodec.unit(new CycleZoltraakPacket());

    @Override public Type<CycleZoltraakPacket> type() { return TYPE; }
}
