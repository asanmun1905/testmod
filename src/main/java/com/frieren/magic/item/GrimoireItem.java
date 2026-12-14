package com.frieren.magic.item;

import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.registry.ModItems;
import com.frieren.magic.mana.StudyTiming;
import com.frieren.magic.spell.Spell;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.math.BigDecimal;
import java.util.List;

public class GrimoireItem extends Item {
    private final String spellId;
    private final int studyTicksRequired;

    public GrimoireItem(Properties properties, String spellId, int studyTicksRequired) {
        super(properties);
        this.spellId = spellId;
        this.studyTicksRequired = studyTicksRequired;
    }

    public String getSpellId() {
        return spellId;
    }

    public int getStudyTicksRequired() {
        return studyTicksRequired;
    }

    public static boolean hasBookmark(Player player, InteractionHand bookHand) {
        InteractionHand other = bookHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return player.getItemInHand(other).is(ModItems.LUNAR_BOOKMARK.get());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        if (level.isClientSide) {
            com.frieren.magic.client.ClientAccess.openGrimoireScreen(spellId, hand == InteractionHand.OFF_HAND,
                    StudyTiming.duration(studyTicksRequired, hasBookmark(player, hand)));
        }
        return InteractionResultHolder.sidedSuccess(itemStack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        Component spell = ModSpells.getSpell(spellId).map(Spell::getDisplayName)
                .orElse(Component.literal(spellId));
        String seconds = BigDecimal.valueOf(studyTicksRequired).divide(BigDecimal.valueOf(20))
                .stripTrailingZeros().toPlainString();
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.grimoire.spell", spell));
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.grimoire.study_time", seconds)
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.grimoire.desc"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
