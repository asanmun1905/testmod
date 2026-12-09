package com.frieren.magic.item;

import com.frieren.magic.entity.ClothesDissolvingPotionEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Frieren's iconic folk magic potion ("The potion that dissolves only clothes").
 * Throwable splash potion that harmlessly strips/damages worn armor on hit.
 */
public class ClothesDissolvingPotionItem extends Item implements ProjectileItem {

    public ClothesDissolvingPotionItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);

        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.SPLASH_POTION_THROW,
                SoundSource.PLAYERS,
                0.5F,
                0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F)
        );

        if (!level.isClientSide) {
            ClothesDissolvingPotionEntity potionEntity = new ClothesDissolvingPotionEntity(level, player);
            potionEntity.setItem(itemStack);
            potionEntity.shootFromRotation(player, player.getXRot(), player.getYRot(), -20.0F, 0.55F, 1.0F);
            level.addFreshEntity(potionEntity);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            itemStack.shrink(1);
        }

        return InteractionResultHolder.sidedSuccess(itemStack, level.isClientSide());
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        ClothesDissolvingPotionEntity potionEntity = new ClothesDissolvingPotionEntity(level, pos.x(), pos.y(), pos.z());
        potionEntity.setItem(stack);
        return potionEntity;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.clothes_dissolving_potion.desc"));
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.clothes_dissolving_potion.effect"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
