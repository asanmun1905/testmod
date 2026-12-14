package com.frieren.magic.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class RustCleanSpell implements Spell {
    @Override
    public String getId() {
        return "rust_clean";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.rust_clean");
    }

    @Override
    public float getManaCost() {
        return 20.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 10;
    }

    @Override
    public int getMaxChargeTicks() {
        return 30;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean didAction = false;

        // 1. Pulir y reparar herramientas/armas/armaduras en la mano izquierda u otra mano
        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
        ItemStack mainhand = player.getItemInHand(InteractionHand.MAIN_HAND);

        if (offhand.isDamageableItem() && offhand.isDamaged()) {
            int restore = Math.min(offhand.getDamageValue(), 75);
            offhand.setDamageValue(offhand.getDamageValue() - restore);
            didAction = true;
        } else if (mainhand.isDamageableItem() && mainhand.isDamaged()) {
            int restore = Math.min(mainhand.getDamageValue(), 75);
            mainhand.setDamageValue(mainhand.getDamageValue() - restore);
            didAction = true;
        }

        // 2. Restaurar bloques de cobre oxidado a cobre pulido brillante
        Vec3 eyePos = player.getEyePosition();
        Vec3 reach = eyePos.add(player.getLookAngle().scale(6.0));
        BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

        if (hit.getType() != HitResult.Type.MISS) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = serverLevel.getBlockState(pos);

            // Si es un bloque de cobre oxidado, restaurar su estado original
            if (state.getBlock() instanceof WeatheringCopper && player.mayBuild() && level.mayInteract(player, pos)) {
                BlockState clean = WeatheringCopper.getFirst(state);
                if (clean != state) didAction |= serverLevel.setBlockAndUpdate(pos, clean);
            }
        }

        // 3. Reparar Golems de Hierro dañados
        AABB reachArea = new AABB(player.blockPosition()).inflate(5.0);
        List<IronGolem> golems = serverLevel.getEntitiesOfClass(IronGolem.class, reachArea);
        for (IronGolem golem : golems) {
            if (golem.getHealth() < golem.getMaxHealth()) {
                golem.heal(25.0f);
                didAction = true;
            }
        }

        // Efectos de partículas de pulido dorado y chispas + VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "rust_clean", player.position(), player.position(), 5.0f, 14
        );
        Vec3 effectPos = player.getEyePosition().add(player.getLookAngle().scale(1.2));
        serverLevel.sendParticles(ParticleTypes.WAX_ON, effectPos.x, effectPos.y, effectPos.z, 15, 0.3, 0.3, 0.3, 0.05);
        serverLevel.sendParticles(ParticleTypes.SCRAPE, effectPos.x, effectPos.y, effectPos.z, 8, 0.2, 0.2, 0.2, 0.05);

        // Sonidos de pulido metálico
        serverLevel.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 1.8f);
        serverLevel.playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 1.0f, 1.4f);

        String msg = didAction ? "§6✦ 'Magia para limpiar el óxido': ¡Metal pulido y restaurado!" : "§7✦ 'Magia para limpiar el óxido': Sin óxido detectado en manos.";
        player.displayClientMessage(Component.literal(msg), true);
    }
}
