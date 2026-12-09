package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record StudySpellPacket(String spellId, boolean offHand, boolean start) implements CustomPacketPayload {
    public static final Type<StudySpellPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "study_spell"));
    public static final StreamCodec<ByteBuf, StudySpellPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StudySpellPacket::spellId,
            ByteBufCodecs.BOOL, StudySpellPacket::offHand,
            ByteBufCodecs.BOOL, StudySpellPacket::start,
            StudySpellPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
