package com.frieren.magic.item;

import com.frieren.magic.mana.ManaData;
import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.mana.SpellCasting;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.spell.Spell;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

public class StaffItem extends Item {
    private final float castSpeedModifier;
    private final float manaEfficiencyModifier;
    private final float projectileVelocityModifier;

    public StaffItem(Properties properties, float castSpeedModifier, float manaEfficiencyModifier) {
        this(properties, castSpeedModifier, manaEfficiencyModifier, 1.0f);
    }

    public StaffItem(Properties properties, float castSpeedModifier, float manaEfficiencyModifier, float projectileVelocityModifier) {
        super(properties);
        this.castSpeedModifier = castSpeedModifier;
        this.manaEfficiencyModifier = manaEfficiencyModifier;
        this.projectileVelocityModifier = projectileVelocityModifier;
    }

    public float getCastSpeedModifier() {
        return castSpeedModifier;
    }

    public float getManaEfficiencyModifier() {
        return manaEfficiencyModifier;
    }

    public float getProjectileVelocityModifier() {
        return projectileVelocityModifier;
    }

    /**
     * Returns the StaffItem held in main hand or off hand, or null if none is held.
     */
    public static StaffItem getHeldStaff(Player player) {
        if (player.getMainHandItem().getItem() instanceof StaffItem mainStaff) {
            return mainStaff;
        }
        if (player.getOffhandItem().getItem() instanceof StaffItem offStaff) {
            return offStaff;
        }
        return null;
    }

    public static float getHeldProjectileVelocityModifier(Player player) {
        StaffItem staff = getHeldStaff(player);
        return staff != null ? staff.getProjectileVelocityModifier() : 1.0f;
    }

    public static float getHeldManaEfficiencyModifier(Player player) {
        StaffItem staff = getHeldStaff(player);
        return staff != null ? staff.getManaEfficiencyModifier() : 1.0f;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000; // Permite canalizar continuamente
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW; // Pose de canalización / apuntado con el báculo
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer && SpellCasting.beginStaff(serverPlayer, hand) == null) {
            return InteractionResultHolder.fail(itemstack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(itemstack);
    }

    protected int computeEffectiveChargeTicks(int duration) {
        return (int) (duration * castSpeedModifier);
    }

    public int effectiveChargeTicks(int duration) {
        return computeEffectiveChargeTicks(Math.max(0, duration));
    }

    public int realChargeTicks(int effectiveTicks) {
        return effectiveTicks <= computeEffectiveChargeTicks(0) ? 0
                : (int) Math.ceil(effectiveTicks / (double) castSpeedModifier);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(entity instanceof ServerPlayer player)) return;
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var cast = session.staff;
        if (cast == null || cast.item.stack() != stack || !SpellCasting.stillHolding(player, cast.item)
                || !SpellCasting.canCast(player, cast.spell)
                || !cast.spell.getId().equals(player.getData(ModAttachments.PROFILE).getSelectedSpell())) return;
        Spell spell = cast.spell;
        int elapsed = (int) (SpellCasting.clock(player) - cast.startedAt);
        if (!spell.isSustained() || effectiveChargeTicks(elapsed) < spell.getMinChargeTicks()) return;

        var profile = player.getData(ModAttachments.PROFILE);
        if ("catastravia".equals(spell.getId()) && profile.getRank()
                != com.frieren.magic.mana.WizardProfileData.MageRank.GREAT_MAGE) {
            player.stopUsingItem();
            player.displayClientMessage(Component.literal("Catastravia requiere el rango Gran Mago de la Era Mítica."), true);
            return;
        }
        ManaData mana = player.getData(ModAttachments.MANA);
        float cost = SpellCasting.effectiveCost(spell.getManaCostPerTick(), this, profile.getRace());
        if (!mana.consumeMana(cost)) {
            player.stopUsingItem();
            player.displayClientMessage(Component.literal("Maná insuficiente para mantener el hechizo."), true);
            return;
        }

        int activeTicks = cast.activeTicks++;
        MagicPractice.recordCast(player, spell, cost, elapsed);
        spell.tickSustained(player, level, activeTicks);
        if (activeTicks % 8 == 0 && !"zoltraak".equals(spell.getId())) {
            ModNetworking.syncSustainedCast(player, spell.getId(), true);
        }
        if (activeTicks % 4 == 0) {
            int xp = Math.max(1, Math.round(2 * profile.getRace().getXpGainMultiplier()));
            profile.addSpellXp(spell.getId(), xp);
            ModNetworking.syncManaToPlayer(player);
            ModNetworking.syncProfileToPlayer(player);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeRemaining) {
        if (!(entity instanceof ServerPlayer player)) return;
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var cast = session.staff;
        if (cast == null || cast.item.stack() != stack) return;
        session.staff = null;
        boolean valid = SpellCasting.stillHolding(player, cast.item) && SpellCasting.canCast(player, cast.spell)
                && cast.spell.getId().equals(player.getData(ModAttachments.PROFILE).getSelectedSpell());
        if (cast.activeTicks > 0) {
            SpellCasting.finishSustained(player, cast, valid);
            return;
        }
        if (!valid) return;
        int elapsed = (int) (SpellCasting.clock(player) - cast.startedAt);
        int charge = effectiveChargeTicks(elapsed);
        if (charge < cast.spell.getMinChargeTicks() && !cast.spell.isSustained()) return;
        if ("catastravia".equals(cast.spell.getId())) return;
        SpellCasting.castOnce(player, cast.spell, this, charge, elapsed);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        appendStaffDescription(tooltipComponents);
        tooltipComponents.add(Component.literal("§7Canalización: §a+" + Math.round((castSpeedModifier - 1.0f) * 100) + "%"));
        tooltipComponents.add(Component.literal("§7Eficiencia de Maná: §b+" + Math.round((1.0f - manaEfficiencyModifier) * 100) + "%"));
        if (projectileVelocityModifier > 1.0f) {
            tooltipComponents.add(Component.literal("§7Velocidad de Proyectil: §e+" + Math.round((projectileVelocityModifier - 1.0f) * 100) + "%"));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    protected void appendStaffDescription(List<Component> tooltipComponents) {
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.staff.desc"));
    }
}
