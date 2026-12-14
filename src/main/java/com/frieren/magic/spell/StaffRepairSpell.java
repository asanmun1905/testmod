package com.frieren.magic.spell;

import com.frieren.magic.item.StaffItem;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class StaffRepairSpell implements Spell {
    @Override public String getId() { return "staff_repair"; }
    @Override public Component getDisplayName() { return Component.translatable("spell.frieren_magic." + getId()); }
    @Override public float getManaCost() { return 16.0f; }
    @Override public int getMinChargeTicks() { return 12; }
    @Override public int getMaxChargeTicks() { return 30; }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel world)) return;
        int mastery = player.getData(ModAttachments.PROFILE).getSpellMasteryLevel(getId());
        float charge = Mth.clamp((chargeTicks - getMinChargeTicks())
                / (float) (getMaxChargeTicks() - getMinChargeTicks()), 0.0f, 1.0f);
        int durabilityPerItem = 12 * mastery + Math.round(18 * charge);
        Inventory inventory = player.getInventory();
        int restored = repair(player.getOffhandItem(), durabilityPerItem);
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            restored += repair(inventory.getItem(slot), durabilityPerItem);
        }

        if (restored == 0) {
            player.displayClientMessage(Component.translatable("message.frieren_magic.staff_repair.none"), true);
            return;
        }

        inventory.setChanged();
        Vec3 point = player.getEyePosition().add(player.getLookAngle().scale(0.9)).subtract(0, 0.35, 0);
        ModNetworking.sendSpellVfx(world, getId(), point, point, 0.66f, 25);
        world.sendParticles(ParticleTypes.WAX_ON, point.x, point.y, point.z, 14, 0.21, 0.13, 0.21, 0.035);
        world.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.85f, 0.9f);
        player.displayClientMessage(Component.translatable("message.frieren_magic.staff_repair.restored", restored), true);
    }

    private static int repair(ItemStack stack, int durability) {
        if (!stack.isDamageableItem() || !stack.isDamaged()) return 0;
        var item = stack.getItem();
        if (!(item instanceof StaffItem) && !(item instanceof TieredItem tool && tool.getTier() == Tiers.WOOD)
                && !stack.is(Items.BOW) && !stack.is(Items.CROSSBOW) && !stack.is(Items.SHIELD)
                && !stack.is(Items.FISHING_ROD)) return 0;

        int restored = Math.min(stack.getDamageValue(), durability);
        stack.setDamageValue(stack.getDamageValue() - restored);
        return restored;
    }
}
