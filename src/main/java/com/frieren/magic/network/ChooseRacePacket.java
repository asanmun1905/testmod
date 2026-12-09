package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S packet sent when the player selects their race in {@link com.frieren.magic.client.gui.RaceSelectionScreen}.
 */
public record ChooseRacePacket(String raceName) implements CustomPacketPayload {
    public static final Type<ChooseRacePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "choose_race"));

    public static final StreamCodec<ByteBuf, ChooseRacePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ChooseRacePacket::raceName,
            ChooseRacePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
