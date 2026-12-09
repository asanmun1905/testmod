package com.frieren.magic.event;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.registry.ModItems;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

import java.util.Optional;

@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public final class FolkloreTrades {
    private FolkloreTrades() {}

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() == VillagerProfession.LIBRARIAN) {
            event.getTrades().get(2).add((trader, random) -> grimoire(ModItems.GRIMOIRE_FLOWER_BED.get().getDefaultInstance(), 9));
            event.getTrades().get(3).add((trader, random) -> grimoire(ModItems.GRIMOIRE_MIMIC_DETECTION.get().getDefaultInstance(), 15));
        }
    }

    private static MerchantOffer grimoire(ItemStack result, int emeralds) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, emeralds),
                Optional.of(new ItemCost(Items.BOOK)), result, 2, 10, .05f);
    }
}
