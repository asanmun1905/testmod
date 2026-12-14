package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EquipSpellPacket(String spellId, boolean equip, String replaceSelected) implements CustomPacketPayload {
    public EquipSpellPacket(String spellId, boolean equip) {
        this(spellId, equip, "");
    }

    public static final Type<EquipSpellPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "equip_spell"));

    public static final StreamCodec<ByteBuf, EquipSpellPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, EquipSpellPacket::spellId,
            ByteBufCodecs.BOOL, EquipSpellPacket::equip,
            ByteBufCodecs.STRING_UTF8, EquipSpellPacket::replaceSelected,
            EquipSpellPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
