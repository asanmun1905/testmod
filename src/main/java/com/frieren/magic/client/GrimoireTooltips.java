package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.item.GrimoireItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public final class GrimoireTooltips {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (event.getEntity() == null || !(event.getItemStack().getItem() instanceof GrimoireItem book)) return;
        boolean known = ClientWizardData.getUnlockedSpells().contains(book.getSpellId());
        event.getToolTip().add(Component.translatable(known
                ? "tooltip.frieren_magic.grimoire.known" : "tooltip.frieren_magic.grimoire.new")
                .withStyle(known ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        if (known) event.getToolTip().add(ClientWizardData.masteryText(book.getSpellId()).copy()
                .withStyle(ChatFormatting.AQUA));
    }
}
