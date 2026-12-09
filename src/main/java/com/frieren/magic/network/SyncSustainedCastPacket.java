package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * S2C packet syncing whether a player is actively sustaining a continuous beam/stream spell.
 */
public record SyncSustainedCastPacket(UUID playerId, String spellId, boolean active) implements CustomPacketPayload {
    public static final Type<SyncSustainedCastPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "sync_sustained_cast"));

    public static final StreamCodec<ByteBuf, SyncSustainedCastPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SyncSustainedCastPacket::playerId,
            ByteBufCodecs.STRING_UTF8, SyncSustainedCastPacket::spellId,
            ByteBufCodecs.BOOL, SyncSustainedCastPacket::active,
            SyncSustainedCastPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
