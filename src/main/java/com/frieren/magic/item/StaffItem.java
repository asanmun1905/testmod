package com.frieren.magic.item;

import com.frieren.magic.mana.ManaData;
import com.frieren.magic.network.CastSpellPacket;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.network.SyncSustainedCastPacket;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModSpells;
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
import net.neoforged.neoforge.network.PacketDistributor;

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
        ManaData mana = player.getData(ModAttachments.MANA);

        if (mana.getCurrentMana() < 5.0f) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.literal("§c[Maná insuficiente para visualizar el hechizo]"), true);
            }
            return InteractionResultHolder.fail(itemstack);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(itemstack);
    }

    protected int computeEffectiveChargeTicks(int duration) {
        return (int) (duration * castSpeedModifier);
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(livingEntity instanceof ServerPlayer serverPlayer)) {
            return;
        }

        int duration = this.getUseDuration(stack, livingEntity) - remainingUseDuration;
        int effectiveTicks = computeEffectiveChargeTicks(duration);

        var profile = serverPlayer.getData(ModAttachments.PROFILE);
        String selectedId = profile.getSelectedSpell();
        Spell spell = ModSpells.getSpell(selectedId).orElse(null);
        if (spell == null || !spell.isSustained()) {
            return;
        }

        if (effectiveTicks < spell.getMinChargeTicks()) {
            return;
        }

        ManaData mana = serverPlayer.getData(ModAttachments.MANA);
        float costPerTick = spell.getManaCostPerTick()
                * this.manaEfficiencyModifier
                * profile.getRace().getManaCostMultiplier();

        if (mana.getCurrentMana() < costPerTick) {
            serverPlayer.stopUsingItem();
            ModNetworking.syncSustainedCast(serverPlayer, selectedId, false);
            serverPlayer.displayClientMessage(Component.literal("§c[Maná insuficiente para mantener el hechizo]"), true);
            return;
        }

        mana.consumeMana(costPerTick);
        int activeTicks = Math.max(0, duration - Math.max(1, (int) Math.ceil(spell.getMinChargeTicks() / Math.max(0.1f, castSpeedModifier))));
        spell.tickSustained(serverPlayer, level, activeTicks);

        if ((activeTicks == 0 || activeTicks % 8 == 0) && !"zoltraak".equals(selectedId)) {
            ModNetworking.syncSustainedCast(serverPlayer, selectedId, true);
        }

        if (duration % 4 == 0) {
            int gainedXp = Math.max(1, Math.round(2 * profile.getRace().getXpGainMultiplier()));
            profile.addSpellXp(selectedId, gainedXp);
            ModNetworking.syncManaToPlayer(serverPlayer);
            ModNetworking.syncProfileToPlayer(serverPlayer);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeCharged) {
        if (livingEntity instanceof Player player) {
            int duration = this.getUseDuration(stack, livingEntity) - timeCharged;
            int effectiveTicks = computeEffectiveChargeTicks(duration);

            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                var profile = serverPlayer.getData(ModAttachments.PROFILE);
                String selectedId = profile.getSelectedSpell();
                Spell spell = ModSpells.getSpell(selectedId).orElse(null);
                if (spell != null && spell.isSustained()) {
                    int activeTicks = Math.max(0, duration - Math.max(1, (int) Math.ceil(spell.getMinChargeTicks() / Math.max(0.1f, castSpeedModifier))));
                    if (effectiveTicks >= spell.getMinChargeTicks()) {
                        spell.onReleaseSustained(serverPlayer, level, activeTicks);
                    }
                    ModNetworking.syncSustainedCast(serverPlayer, selectedId, false);
                    ModNetworking.syncManaToPlayer(serverPlayer);
                    ModNetworking.syncProfileToPlayer(serverPlayer);
                }
            }

            if (level.isClientSide) {
                // Notificar al servidor el lanzamiento solo si el hechizo NO es continuo (o si fue un toque rápido)
                String selected = com.frieren.magic.client.ClientWizardData.getSelectedSpell();
                Spell spell = ModSpells.getSpell(selected).orElse(null);
                if (spell == null || !spell.isSustained() || effectiveTicks < spell.getMinChargeTicks()) {
                    PacketDistributor.sendToServer(new CastSpellPacket(selected, effectiveTicks));
                }
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        appendStaffDescription(tooltipComponents);
        tooltipComponents.add(Component.literal("§7Canalización: §a+" + (int)((castSpeedModifier - 1.0f) * 100) + "%"));
        tooltipComponents.add(Component.literal("§7Eficiencia de Maná: §b+" + (int)((1.0f - manaEfficiencyModifier) * 100) + "%"));
        if (projectileVelocityModifier > 1.0f) {
            tooltipComponents.add(Component.literal("§7Velocidad de Proyectil: §e+" + (int)((projectileVelocityModifier - 1.0f) * 100) + "%"));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    protected void appendStaffDescription(List<Component> tooltipComponents) {
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.staff.desc"));
    }
}
