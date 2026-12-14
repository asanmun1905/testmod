package com.frieren.magic.spell;

import com.frieren.magic.FrierenMagic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Short casts have no item-use session to tick. Keep the original aim until impact. */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public final class BeamArrival {
    private record Pending(ServerPlayer caster, ServerLevel level, long due, Runnable impact) {}
    private static final List<Pending> QUEUE = new ArrayList<>();

    static void schedule(ServerPlayer caster, Runnable impact) {
        ServerLevel level = caster.serverLevel();
        QUEUE.add(new Pending(caster, level, level.getGameTime() + BeamTiming.BURST_TICKS, impact));
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || QUEUE.isEmpty()) return;
        List<Pending> arriving = new ArrayList<>();
        QUEUE.removeIf(pending -> {
            if (pending.level() != level || level.getGameTime() < pending.due()) return false;
            arriving.add(pending);
            return true;
        });
        for (Pending pending : arriving) {
            ServerPlayer caster = pending.caster();
            if (caster.isAlive() && caster.level() == level) pending.impact().run();
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        QUEUE.removeIf(pending -> pending.caster() == event.getEntity());
    }

    @SubscribeEvent
    public static void clear(ServerStoppedEvent event) { QUEUE.clear(); }
}
