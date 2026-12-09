package com.frieren.magic.mana;

import com.frieren.magic.item.StaffItem;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.spell.Spell;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

public final class SpellCasting {
    private static final int QUICK_CHARGE = 25;

    private SpellCasting() {}

    public static long clock(ServerPlayer player) {
        return player.getServer().overworld().getGameTime();
    }

    public static PlayerMagicSession.HeldItem heldItem(ServerPlayer player, InteractionHand hand) {
        return new PlayerMagicSession.HeldItem(hand, player.getItemInHand(hand), player.level().dimension());
    }

    public static boolean stillHolding(ServerPlayer player, PlayerMagicSession.HeldItem item) {
        return player.isAlive() && !player.isSpectator() && item.dimension().equals(player.level().dimension())
                && !item.stack().isEmpty() && player.getItemInHand(item.hand()) == item.stack();
    }

    public static float effectiveCost(float base, StaffItem staff, WizardProfileData.Race race) {
        return base * (staff == null ? 1.0f : staff.getManaEfficiencyModifier()) * race.getManaCostMultiplier();
    }

    public static boolean canCast(ServerPlayer player, Spell spell) {
        var profile = player.getData(ModAttachments.PROFILE);
        return player.isAlive() && !player.isSpectator() && profile.hasUnlockedSpell(spell.getId())
                && profile.getEquippedSpells().contains(spell.getId());
    }

    public static Spell beginStaff(ServerPlayer player, InteractionHand hand) {
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var profile = player.getData(ModAttachments.PROFILE);
        Spell spell = ModSpells.getSpell(profile.getSelectedSpell()).orElse(null);
        if (spell == null || !canCast(player, spell) || session.staff != null || player.isUsingItem()) return null;
        session.quick = null;
        session.staff = new PlayerMagicSession.StaffCast(spell, heldItem(player, hand), clock(player));
        return spell;
    }

    public static void queueQuick(ServerPlayer player, int slot) {
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var equipped = player.getData(ModAttachments.PROFILE).getEquippedSpells();
        if (slot < 0 || slot >= 3 || slot >= equipped.size() || session.quick != null
                || session.staff != null || session.study != null || player.isUsingItem()) return;

        StaffItem staff = StaffItem.getHeldStaff(player);
        if (staff == null) {
            player.displayClientMessage(Component.literal("Sujeta un bastón para lanzar un hechizo rápido."), true);
            return;
        }

        Spell spell = ModSpells.getSpell(equipped.get(slot)).orElse(null);
        if (spell == null || !canCast(player, spell)) return;
        if ("catastravia".equals(spell.getId())) {
            player.displayClientMessage(Component.literal("Mantén el clic derecho para canalizar Catastravia."), true);
            return;
        }

        InteractionHand hand = player.getMainHandItem().getItem() instanceof StaffItem
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        int target = clampCharge(spell, Math.max(QUICK_CHARGE, spell.getMinChargeTicks()));
        int requiredTicks = Math.max(1, staff.realChargeTicks(target));
        session.quick = new PlayerMagicSession.QuickCast(spell, heldItem(player, hand), clock(player), requiredTicks);
        player.displayClientMessage(Component.literal("Preparando ").append(spell.getDisplayName()), true);
    }

    public static void tick(ServerPlayer player) {
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var using = session.staff;
        if (using != null && (!stillHolding(player, using.item) || !player.isUsingItem()
                || player.getUseItem() != using.item.stack() || !canCast(player, using.spell)
                || !using.spell.getId().equals(player.getData(ModAttachments.PROFILE).getSelectedSpell()))) {
            session.staff = null;
            finishSustained(player, using, false);
            if (player.isUsingItem() && player.getUseItem() == using.item.stack()) player.stopUsingItem();
        }

        var quick = session.quick;
        if (quick == null) return;
        if (!stillHolding(player, quick.item()) || !canCast(player, quick.spell()) || player.isUsingItem()) {
            session.quick = null;
            return;
        }
        int elapsed = (int) (clock(player) - quick.startedAt());
        if (elapsed < quick.requiredTicks()) return;

        session.quick = null;
        StaffItem staff = (StaffItem) quick.item().stack().getItem();
        castOnce(player, quick.spell(), staff, staff.effectiveChargeTicks(elapsed), elapsed);
    }

    public static void castOnce(ServerPlayer player, Spell spell, StaffItem staff, int effectiveTicks, int elapsed) {
        var profile = player.getData(ModAttachments.PROFILE);
        var mana = player.getData(ModAttachments.MANA);
        float cost = effectiveCost(spell.getManaCost(), staff, profile.getRace());
        if (!mana.consumeMana(cost)) {
            player.displayClientMessage(Component.literal("Maná insuficiente."), true);
            return;
        }

        MagicPractice.recordCast(player, spell, cost, elapsed);
        spell.cast(player, player.serverLevel(), clampCharge(spell, effectiveTicks));
        profile.addSpellXp(spell.getId(), Math.max(1, Math.round(5 * profile.getRace().getXpGainMultiplier())));
        ModNetworking.syncManaToPlayer(player);
        ModNetworking.syncProfileToPlayer(player);
    }

    private static int clampCharge(Spell spell, int effectiveTicks) {
        return Math.clamp(effectiveTicks, 0, Math.max(spell.getMinChargeTicks(), spell.getMaxChargeTicks()));
    }

    public static void finishSustained(ServerPlayer player, PlayerMagicSession.StaffCast cast, boolean released) {
        if (cast.activeTicks == 0) return;
        if (released) cast.spell.onReleaseSustained(player, player.level(), cast.activeTicks - 1);
        else cast.spell.onCancelSustained(player, player.level(), cast.activeTicks - 1);
        ModNetworking.syncSustainedCast(player, cast.spell.getId(), false);
        ModNetworking.syncManaToPlayer(player);
        ModNetworking.syncProfileToPlayer(player);
        MagicPractice.recordCast(player, cast.spell, 0.0f, (int) (clock(player) - cast.startedAt));
    }
}
