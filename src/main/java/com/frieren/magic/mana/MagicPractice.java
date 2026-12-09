package com.frieren.magic.mana;

import com.frieren.magic.entity.SpellCasterDummyEntity;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.spell.Spell;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;
import java.util.UUID;

public final class MagicPractice {
    public static final String TARGET_TAG = "frieren_practice_target";

    private float damage;
    private float mana;
    private int chargeTicks;
    private Component lastSpell = Component.literal("—");
    private boolean dirty;

    public static int setActive(ServerPlayer player, boolean active) {
        player.getData(ModAttachments.MAGIC_SESSION).practice = active ? new MagicPractice() : null;
        player.displayClientMessage(Component.literal(active
                ? "Práctica activada. Lanza hechizos al muñeco para medir el daño."
                : "Práctica desactivada."), false);
        return 1;
    }

    public static boolean isTarget(Entity entity) {
        return entity instanceof SpellCasterDummyEntity && entity.getTags().contains(TARGET_TAG);
    }

    public static void recordCast(ServerPlayer player, Spell spell, float cost, int chargeTicks) {
        MagicPractice practice = player.getData(ModAttachments.MAGIC_SESSION).practice;
        if (practice == null) return;
        practice.mana += cost;
        practice.chargeTicks = chargeTicks;
        practice.lastSpell = spell.getDisplayName();
        practice.dirty = true;
    }

    public static boolean hit(Entity caster, LivingEntity target, DamageSource source, float amount) {
        if (!(caster instanceof ServerPlayer player) || !isTarget(target)) return target.hurt(source, amount);
        MagicPractice practice = player.getData(ModAttachments.MAGIC_SESSION).practice;
        if (practice == null) return target.hurt(source, amount);

        float before = target.getHealth();
        boolean applied = target.hurt(source, amount);
        float damage = before - target.getHealth();
        if (applied && damage > 0) {
            practice.damage += damage;
            practice.dirty = true;
        }
        return applied;
    }

    public static boolean hit(ServerLevel level, UUID owner, LivingEntity target, DamageSource source, float amount) {
        if (!isTarget(target)) return target.hurt(source, amount);
        return hit(level.getServer().getPlayerList().getPlayer(owner), target, source, amount);
    }

    public static void tick(ServerPlayer player) {
        MagicPractice practice = player.getData(ModAttachments.MAGIC_SESSION).practice;
        if (practice != null && practice.dirty && player.tickCount % 10 == 0) show(player);
    }

    public static int show(ServerPlayer player) {
        MagicPractice practice = player.getData(ModAttachments.MAGIC_SESSION).practice;
        if (practice == null) {
            player.displayClientMessage(Component.literal("Activa la práctica con /frieren practice start."), false);
            return 0;
        }
        practice.dirty = false;
        player.displayClientMessage(practice.lastSpell.copy().append(Component.literal(String.format(Locale.ROOT,
                "  |  %.1f daño total  ·  %.1f MP totales  ·  %.2f s última canalización",
                practice.damage, practice.mana, practice.chargeTicks / 20.0))), true);
        return 1;
    }
}
