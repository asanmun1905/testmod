package com.frieren.magic.mana;

import com.frieren.magic.spell.Spell;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** In-flight server activity. Saved profiles contain only completed progression. */
public final class PlayerMagicSession {
    public record HeldItem(InteractionHand hand, ItemStack stack, ResourceKey<Level> dimension) {}
    public record QuickCast(Spell spell, HeldItem item, long startedAt, int requiredTicks) {}
    public record Study(String spellId, HeldItem item, long startedAt, int requiredTicks, boolean bookmarked) {}

    public static final class StaffCast {
        public final Spell spell;
        public final HeldItem item;
        public final long startedAt;
        public int activeTicks;
        public String beamVariant;
        public int variantStartedAt;

        public StaffCast(Spell spell, HeldItem item, long startedAt) {
            this.spell = spell;
            this.item = item;
            this.startedAt = startedAt;
        }
    }

    public StaffCast staff;
    public QuickCast quick;
    public Study study;
    public long racePreviewUntil;
    public MagicPractice practice;
}
