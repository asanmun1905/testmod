package com.frieren.magic.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

import java.util.function.Supplier;

/** Vanilla assigns a random yaw before adding a mob. Scope the override to the placing player's egg. */
public final class CasterEgg extends DeferredSpawnEggItem {
    private static final ThreadLocal<Float> YAW = new ThreadLocal<>();

    public CasterEgg(Supplier<? extends EntityType<? extends Mob>> type, int base, int spots, Properties props) {
        super(type, base, spots, props);
    }

    public static Float placementYaw() { return YAW.get(); }

    private static <T> T place(Player player, Supplier<T> spawn) {
        if (player == null || player.level().isClientSide) return spawn.get();
        Float previous = YAW.get();
        YAW.set(player.getYRot());
        try { return spawn.get(); }
        finally {
            if (previous == null) YAW.remove();
            else YAW.set(previous);
        }
    }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        return place(ctx.getPlayer(), () -> super.useOn(ctx));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return place(player, () -> super.use(level, player, hand));
    }
}
