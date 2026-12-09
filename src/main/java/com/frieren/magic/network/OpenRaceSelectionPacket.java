package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C packet instructing the client to open the race selection screen.
 */
public record OpenRaceSelectionPacket() implements CustomPacketPayload {
    public static final Type<OpenRaceSelectionPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "open_race_selection"));

    public static final StreamCodec<ByteBuf, OpenRaceSelectionPacket> STREAM_CODEC =
            StreamCodec.unit(new OpenRaceSelectionPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
