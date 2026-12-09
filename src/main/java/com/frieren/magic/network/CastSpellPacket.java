package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Requests one of the first three equipped spell slots. The server times and performs the cast. */
public record CastSpellPacket(int slot) implements CustomPacketPayload {
    public static final Type<CastSpellPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "cast_spell"));

    public static final StreamCodec<ByteBuf, CastSpellPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CastSpellPacket::slot,
            CastSpellPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
