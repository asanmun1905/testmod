package com.frieren.magic.spell;

import com.frieren.magic.entity.MimicEntity;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public class MimicDetectionSpell implements Spell {
    @Override public String getId() { return "mimic_detection"; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.mimic_detection");
    }

    @Override public float getManaCost() { return 8.0f; }
    @Override public int getMinChargeTicks() { return 5; }
    @Override public int getMaxChargeTicks() { return 20; }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel world)) return;
        var profile = player.getData(ModAttachments.PROFILE);
        int radius = 10 + 5 * profile.getSpellMasteryLevel(getId());
        // Detection feedback is private to the caster, like the target markers.
        var origin = player.position();
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.frieren.magic.network.SpawnSpellVfxPacket(getId(), origin.x, origin.y, origin.z,
                        origin.x, origin.y, origin.z, radius, 24));
        var mimics = world.getEntitiesOfClass(MimicEntity.class, player.getBoundingBox().inflate(radius),
                e -> e.isAlive() && e.distanceToSqr(player) <= radius * radius).stream()
                .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(player))).toList();

        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(radius));
        var block = world.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 unobstructed = block.getLocation();
        MimicEntity focused = null;
        double nearestSighting = eye.distanceToSqr(unobstructed);
        for (var mimic : mimics) {
            var sighting = mimic.getBoundingBox().inflate(0.13).clip(eye, unobstructed);
            if (sighting.isPresent() && eye.distanceToSqr(sighting.get()) < nearestSighting) {
                nearestSighting = eye.distanceToSqr(sighting.get());
                focused = mimic;
            }
        }

        if (focused != null) {
            highlight(world, player, focused);
            player.displayClientMessage(Component.translatable(focused.getType() == ModEntities.ARCHIVE_MIMIC.get()
                    ? "message.frieren_magic.mimic.archive" : "message.frieren_magic.mimic.target"), true);
        } else if (block.getType() == HitResult.Type.BLOCK
                && world.getBlockState(block.getBlockPos()).getBlock() instanceof AbstractChestBlock<?>) {
            Vec3 pos = Vec3.atCenterOf(block.getBlockPos());
            world.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, false, pos.x, pos.y + .45, pos.z,
                    8, .26, .12, .26, .03);
            player.displayClientMessage(Component.translatable("message.frieren_magic.mimic.real_chest", mimics.size()), true);
        } else if (mimics.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.frieren_magic.mimic.none", radius), true);
        } else {
            for (var mimic : mimics.subList(0, Math.min(6, mimics.size()))) highlight(world, player, mimic);
            player.displayClientMessage(Component.translatable("message.frieren_magic.mimic.nearby",
                    mimics.size(), Math.round(player.distanceTo(mimics.getFirst()))), true);
        }
    }

    private static void highlight(ServerLevel world, ServerPlayer player, MimicEntity mimic) {
        var marker = mimic.getType() == ModEntities.ARCHIVE_MIMIC.get()
                ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
        world.sendParticles(player, marker, false, mimic.getX(), mimic.getY() + .66, mimic.getZ(),
                12, .25, .22, .25, .012);
        world.sendParticles(player, ParticleTypes.CRIT, false, mimic.getX(), mimic.getY() + .44, mimic.getZ(),
                7, .24, .12, .24, .035);
    }
}
