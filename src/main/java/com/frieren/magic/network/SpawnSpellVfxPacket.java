package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C packet instructing clients to spawn a 3D procedural visual effect for a cast spell.
 */
public record SpawnSpellVfxPacket(
        String spellId,
        double startX, double startY, double startZ,
        double endX, double endY, double endZ,
        float radius,
        int durationTicks
) implements CustomPacketPayload {

    public static final Type<SpawnSpellVfxPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "spawn_spell_vfx"));

    public static final StreamCodec<ByteBuf, SpawnSpellVfxPacket> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SpawnSpellVfxPacket decode(ByteBuf buf) {
            String spellId = ByteBufCodecs.STRING_UTF8.decode(buf);
            double sx = buf.readDouble();
            double sy = buf.readDouble();
            double sz = buf.readDouble();
            double ex = buf.readDouble();
            double ey = buf.readDouble();
            double ez = buf.readDouble();
            float radius = buf.readFloat();
            int duration = buf.readInt();
            return new SpawnSpellVfxPacket(spellId, sx, sy, sz, ex, ey, ez, radius, duration);
        }

        @Override
        public void encode(ByteBuf buf, SpawnSpellVfxPacket pkt) {
            ByteBufCodecs.STRING_UTF8.encode(buf, pkt.spellId());
            buf.writeDouble(pkt.startX());
            buf.writeDouble(pkt.startY());
            buf.writeDouble(pkt.startZ());
            buf.writeDouble(pkt.endX());
            buf.writeDouble(pkt.endY());
            buf.writeDouble(pkt.endZ());
            buf.writeFloat(pkt.radius());
            buf.writeInt(pkt.durationTicks());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
