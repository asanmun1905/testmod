package com.frieren.magic.entity;

import com.frieren.magic.registry.ModEntities;
import com.frieren.magic.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.HashSet;
import java.util.Set;

/**
 * Thrown splash projectile for Frieren's Clothes-Dissolving Potion.
 * Deals zero health damage, emits harmless splash particles, plays comedic sounds,
 * and significantly damages & unequips worn armor.
 */
public class ClothesDissolvingPotionEntity extends ThrowableItemProjectile {
    private static final double SPLASH_RADIUS = 3.5;
    private static final int POTION_SPLASH_COLOR = 0xE879F9;
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public ClothesDissolvingPotionEntity(EntityType<? extends ThrowableItemProjectile> entityType, Level level) {
        super(entityType, level);
    }

    public ClothesDissolvingPotionEntity(Level level, LivingEntity shooter) {
        super(ModEntities.CLOTHES_DISSOLVING_POTION_PROJECTILE.get(), shooter, level);
    }

    public ClothesDissolvingPotionEntity(Level level, double x, double y, double z) {
        super(ModEntities.CLOTHES_DISSOLVING_POTION_PROJECTILE.get(), x, y, z, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.CLOTHES_DISSOLVING_POTION.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            spawnSplashEffects(serverLevel);

            Set<LivingEntity> targets = new HashSet<>(
                    serverLevel.getEntitiesOfClass(
                            LivingEntity.class,
                            this.getBoundingBox().inflate(SPLASH_RADIUS, 2.0, SPLASH_RADIUS),
                            entity -> entity.isAlive() && entity.distanceToSqr(this) <= SPLASH_RADIUS * SPLASH_RADIUS
                    )
            );
            if (result instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity directTarget && directTarget.isAlive()) {
                targets.add(directTarget);
            }

            for (LivingEntity target : targets) {
                dissolveClothes(target, serverLevel);
            }

            this.discard();
        }
    }

    private void spawnSplashEffects(ServerLevel serverLevel) {
        // Vanilla splash potion burst particles + sound
        serverLevel.levelEvent(2002, this.blockPosition(), POTION_SPLASH_COLOR);

        // Harmless comedic cloud and bubble particles
        serverLevel.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.4, this.getZ(), 18, 0.9, 0.5, 0.9, 0.04);
        serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, this.getX(), this.getY() + 0.4, this.getZ(), 20, 0.9, 0.5, 0.9, 0.06);

        // Comedic cloth-dissolving sound combo
        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1.2F, 1.4F);
        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 1.2F, 1.5F);
    }

    private void dissolveClothes(LivingEntity target, ServerLevel serverLevel) {
        boolean dissolvedAny = false;

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armor = target.getItemBySlot(slot);
            if (armor.isEmpty()) {
                continue;
            }

            ItemStack affectedArmor = armor.copy();
            if (affectedArmor.isDamageableItem()) {
                int durabilityLoss = Math.max(15, affectedArmor.getMaxDamage() / 4);
                int maxAllowedDamage = Math.max(0, affectedArmor.getMaxDamage() - 1);
                affectedArmor.setDamageValue(Math.min(maxAllowedDamage, affectedArmor.getDamageValue() + durabilityLoss));
            }

            target.setItemSlot(slot, ItemStack.EMPTY);
            if (target instanceof Player player) {
                if (!player.getInventory().add(affectedArmor)) {
                    player.drop(affectedArmor, false);
                }
            } else {
                target.spawnAtLocation(affectedArmor);
            }
            dissolvedAny = true;
        }

        if (dissolvedAny) {
            serverLevel.sendParticles(
                    ParticleTypes.POOF,
                    target.getX(),
                    target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(),
                    14,
                    0.35,
                    0.45,
                    0.35,
                    0.04
            );
            serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F, 1.6F);

            if (target instanceof Player targetPlayer) {
                targetPlayer.displayClientMessage(Component.translatable("message.frieren_magic.clothes_dissolved"), false);
            }
        }
    }
}
