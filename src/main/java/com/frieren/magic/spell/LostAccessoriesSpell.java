package com.frieren.magic.spell;

import com.frieren.magic.item.StaffItem;
import com.frieren.magic.network.SpawnSpellVfxPacket;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;

public class LostAccessoriesSpell implements Spell {
    @Override public String getId() { return "lost_accessories"; }
    @Override public Component getDisplayName() { return Component.translatable("spell.frieren_magic." + getId()); }
    @Override public float getManaCost() { return 9.0f; }
    @Override public int getMinChargeTicks() { return 5; }
    @Override public int getMaxChargeTicks() { return 16; }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel world)) return;
        int mastery = player.getData(ModAttachments.PROFILE).getSpellMasteryLevel(getId());
        int radius = 10 + 6 * mastery;
        ItemStack sample = player.getMainHandItem().getItem() instanceof StaffItem
                ? player.getOffhandItem() : player.getMainHandItem();
        boolean filterByItem = player.isCrouching() && !sample.isEmpty();

        ItemEntity target = nearest(world, player, radius, filterByItem ? sample : ItemStack.EMPTY);
        if (target == null) {
            player.displayClientMessage(filterByItem
                    ? Component.translatable("message.frieren_magic.lost_accessories.no_match", sample.getHoverName(), radius)
                    : Component.translatable("message.frieren_magic.lost_accessories.none", radius), true);
            return;
        }

        Vec3 from = player.getEyePosition().subtract(0, 0.25, 0);
        Vec3 to = target.position().add(0, 0.25, 0);
        PacketDistributor.sendToPlayer(player,
                new SpawnSpellVfxPacket(getId(), from.x, from.y, from.z, to.x, to.y, to.z, 0.68f, 55));
        world.sendParticles(player, ParticleTypes.GLOW, true, to.x, to.y + 0.4, to.z,
                12, 0.19, 0.35, 0.19, 0.015);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75f, 1.6f);
        player.displayClientMessage(Component.translatable("message.frieren_magic.lost_accessories.found",
                target.getItem().getHoverName(), Math.round(player.distanceTo(target))), true);
    }

    /** Empty samples match any drop. Never reveal items reserved for another player. */
    public static ItemEntity nearest(ServerLevel world, Player player, int radius, ItemStack sample) {
        return world.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(radius),
                        item -> item.isAlive() && !item.getItem().isEmpty()
                                && item.distanceToSqr(player) <= radius * radius
                                && (item.getTarget() == null || item.getTarget().equals(player.getUUID()))
                                && (sample.isEmpty() || ItemStack.isSameItem(item.getItem(), sample)))
                .stream().min(Comparator.comparingDouble(item -> item.distanceToSqr(player))).orElse(null);
    }
}
