package com.frieren.magic.event;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.mana.SpellCasting;
import com.frieren.magic.mana.GrimoireStudy;
import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.mana.WizardProfileData;
import com.frieren.magic.network.OpenRaceSelectionPacket;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class ManaServerEvents {
    private static final ResourceLocation RACE_HEALTH_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "race_health_bonus");

    @SubscribeEvent
    public static void onPlayerTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ManaData mana = player.getData(ModAttachments.MANA);
            var profile = player.getData(ModAttachments.PROFILE);

            SpellCasting.tick(player);
            GrimoireStudy.tick(player);
            MagicPractice.tick(player);

            // Actualizar maná máximo según rango y raza
            float targetMaxMana = profile.calculateMaxMana();
            if (Math.abs(mana.getMaxMana() - targetMaxMana) > 0.1f) {
                mana.setMaxMana(targetMaxMana);
                com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);
            }

            if (profile.checkRankUnlocks()) {
                com.frieren.magic.network.ModNetworking.syncProfileToPlayer(player);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "§b✦ ¡Has alcanzado §6" + profile.getRank().getTitle() + " §by has aprendido la §eMagia de Vuelo §b[V]!"), false);
            }

            // Determinar si el jugador se está moviendo (para bonificación de meditación)
            double motion = player.getDeltaMovement().horizontalDistanceSqr();
            boolean isMoving = motion > 0.001;

            // Regenerar maná rápido escalado con raza y rango
            mana.tickRegen(isMoving, profile.getEffectiveManaRegenMultiplier());

            // Sincronización periódica cada 10 ticks (0.5s) o cuando se requiera
            if (player.tickCount % 10 == 0) {
                com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);
            }
        }
    }

    @SubscribeEvent
    public static void onMobTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player) {
            ManaData mana = player.getData(ModAttachments.MANA);
            // Si el jugador oculta su maná, los mobs pierden su presencia mágica a más de 5 bloques
            if (mana.isSuppressing()) {
                double distSq = event.getEntity().distanceToSqr(player);
                if (distSq > 25.0) { // Mayor a 5 bloques de distancia
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDamageRace(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)
                    && !event.getSource().is(DamageTypeTags.WITCH_RESISTANT_TO)) {
                var profile = player.getData(ModAttachments.PROFILE);
                float mult = profile.getRace().getPhysicalDamageTakenMultiplier();
                if (Math.abs(mult - 1.0f) > 0.01f) {
                    event.setNewDamage(event.getNewDamage() * mult);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ManaData mana = player.getData(ModAttachments.MANA);
            var profile = player.getData(ModAttachments.PROFILE);
            profile.checkRankUnlocks();
            applyRaceAttributes(player, profile);
            float targetMaxMana = profile.calculateMaxMana();
            if (Math.abs(mana.getMaxMana() - targetMaxMana) > 0.1f) {
                mana.setMaxMana(targetMaxMana);
            }
            com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);
            com.frieren.magic.network.ModNetworking.syncProfileToPlayer(player);
            if (!profile.hasChosenRace()) {
                PacketDistributor.sendToPlayer(player, new OpenRaceSelectionPacket());
            }
            FrierenMagic.LOGGER.info("Player {} connected with Mana: {}/{} (Rank: {})",
                    player.getName().getString(), mana.getCurrentMana(), mana.getMaxMana(), profile.getRank().getTitle());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var profile = player.getData(ModAttachments.PROFILE);
            applyRaceAttributes(player, profile);
            player.getData(ModAttachments.MANA).setMaxMana(profile.calculateMaxMana());
            com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);
            com.frieren.magic.network.ModNetworking.syncProfileToPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var session = player.getData(ModAttachments.MAGIC_SESSION);
            var active = session.staff;
            session.staff = null;
            if (active != null && active.activeTicks > 0) {
                active.spell.onCancelSustained(player, player.level(), active.activeTicks - 1);
                com.frieren.magic.network.ModNetworking.syncSustainedCast(player, active.spell.getId(), false);
            }
        }
    }

    public static void applyRaceAttributes(ServerPlayer player, WizardProfileData profile) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.removeModifier(RACE_HEALTH_MODIFIER_ID);
            float bonus = profile.getRace().getBonusMaxHealth();
            if (bonus > 0.0f) {
                maxHealth.addPermanentModifier(new AttributeModifier(
                        RACE_HEALTH_MODIFIER_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
            }
            if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
        }
    }
}
