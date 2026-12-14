package com.frieren.magic.mana;

import com.frieren.magic.item.GrimoireItem;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.network.StudySpellPacket;
import com.frieren.magic.network.SyncGrimoireStudyPacket;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModSpells;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

public final class GrimoireStudy {
    private GrimoireStudy() {}

    public static void handle(ServerPlayer player, StudySpellPacket packet) {
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var hand = packet.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (!packet.start()) {
            if (session.study != null && session.study.spellId().equals(packet.spellId())
                    && session.study.item().hand() == hand) session.study = null;
            return;
        }

        var item = SpellCasting.heldItem(player, hand);
        var profile = player.getData(ModAttachments.PROFILE);
        if (!SpellCasting.stillHolding(player, item) || player.isUsingItem() || session.quick != null
                || !(item.stack().getItem() instanceof GrimoireItem grimoire)
                || !grimoire.getSpellId().equals(packet.spellId()) || ModSpells.getSpell(packet.spellId()).isEmpty()) {
            sync(player, packet.spellId(), -1);
            return;
        }

        if (profile.hasUnlockedSpell(packet.spellId())) {
            sync(player, packet.spellId(), 100);
            return;
        }
        if (session.study != null && session.study.item().equals(item)) return;

        boolean bookmarked = GrimoireItem.hasBookmark(player, hand);
        session.study = new PlayerMagicSession.Study(packet.spellId(), item, SpellCasting.clock(player),
                StudyTiming.duration(grimoire.getStudyTicksRequired(), bookmarked), bookmarked);
        sync(player, packet.spellId(), 0);
    }

    public static void tick(ServerPlayer player) {
        var session = player.getData(ModAttachments.MAGIC_SESSION);
        var study = session.study;
        if (study == null) return;
        if (!SpellCasting.stillHolding(player, study.item()) || player.isUsingItem()
                || (study.bookmarked() && !GrimoireItem.hasBookmark(player, study.item().hand()))) {
            session.study = null;
            sync(player, study.spellId(), -1);
            return;
        }

        long elapsed = SpellCasting.clock(player) - study.startedAt();
        if (elapsed < study.requiredTicks()) {
            if (elapsed % 5 == 0) sync(player, study.spellId(), (int) (100 * elapsed / study.requiredTicks()));
            return;
        }

        session.study = null;
        var profile = player.getData(ModAttachments.PROFILE);
        if (profile.completeGrimoireStudy(study.spellId())) {
            com.frieren.magic.event.FrierenJourney.onStudyCompleted(player);
            ModNetworking.syncProfileToPlayer(player);
        }
        sync(player, study.spellId(), 100);
    }

    private static void sync(ServerPlayer player, String spellId, int percent) {
        PacketDistributor.sendToPlayer(player, new SyncGrimoireStudyPacket(spellId, percent));
    }
}
