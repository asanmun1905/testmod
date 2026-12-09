package com.frieren.magic.item;

import com.frieren.magic.client.ClientAccess;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Grimorio / Códice ilustrado de AonDor (Fase H):
 * permite consultar todos los Aones, su dibujo, significado, efecto e historia.
 */
public class AonGrimoireItem extends Item {

    public AonGrimoireItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            ClientAccess.openAonGrimoireScreen();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
