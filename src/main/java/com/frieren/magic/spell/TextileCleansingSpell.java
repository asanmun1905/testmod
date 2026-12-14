package com.frieren.magic.spell;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.Level;

/** Fern's mundane magic, adapted to the conditions and dyes Minecraft tracks. */
public class TextileCleansingSpell implements Spell {
    @Override public String getId() { return "textile_cleansing"; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.textile_cleansing");
    }

    @Override public float getManaCost() { return 7.0f; }
    @Override public int getMinChargeTicks() { return 3; }
    @Override public int getMaxChargeTicks() { return 12; }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel world)) return;

        player.clearFire();
        player.setTicksFrozen(0);
        var garment = player.getOffhandItem();
        boolean dyeRemoved = player.isCrouching() && garment.getItem() instanceof ArmorItem
                && garment.remove(DataComponents.DYED_COLOR) != null;

        var pos = player.position();
        com.frieren.magic.network.ModNetworking.sendSpellVfx(world, getId(), pos, pos, 0.72f, 18);
        world.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + .85, pos.z, 7, .35, .29, .35, .012);
        world.sendParticles(ParticleTypes.CHERRY_LEAVES, pos.x, pos.y + 1.15, pos.z, 10, .45, .35, .45, .012);
        world.playSound(null, player.blockPosition(), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, .65f, 1.1f);
        player.displayClientMessage(Component.translatable(dyeRemoved
                ? "message.frieren_magic.textile.dye_removed" : "message.frieren_magic.textile.clean"), true);
    }
}
