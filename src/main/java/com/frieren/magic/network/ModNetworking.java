package com.frieren.magic.network;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.ClientManaData;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetworking {

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        // Paquete de Servidor -> Cliente (Sincronización de Maná)
        registrar.playToClient(
                SyncManaPacket.TYPE,
                SyncManaPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        ClientManaData.update(packet.currentMana(), packet.maxMana(), packet.suppressing());
                    });
                }
        );

        // Paquete de Servidor -> Cliente (Sincronización de Perfil y Hechizos)
        registrar.playToClient(
                SyncProfilePacket.TYPE,
                SyncProfilePacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        com.frieren.magic.client.ClientWizardData.update(
                                packet.race(), packet.totalXp(), packet.rank(), packet.unlockedSpells(), packet.equippedSpells(), packet.selectedSpell(), packet.maxSlots()
                        );
                    });
                }
        );

        // Paquete de Servidor -> Cliente (Sincronización de estado de barrera)
        registrar.playToClient(
                SyncBarrierPacket.TYPE,
                SyncBarrierPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        com.frieren.magic.spell.DefensiveBarrierSpell.setClientBarrierActive(packet.playerId(), packet.active());
                    });
                }
        );

        // Paquete de Servidor -> Cliente (Efectos visuales 3D de hechizos)
        registrar.playToClient(
                SpawnSpellVfxPacket.TYPE,
                SpawnSpellVfxPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        com.frieren.magic.client.ClientAccess.spawnSpellVfx(
                                packet.spellId(),
                                packet.startX(), packet.startY(), packet.startZ(),
                                packet.endX(), packet.endY(), packet.endZ(),
                                packet.radius(), packet.durationTicks()
                        );
                    });
                }
        );

        // Paquete de Servidor -> Cliente (Abrir pantalla de selección de raza)
        registrar.playToClient(
                OpenRaceSelectionPacket.TYPE,
                OpenRaceSelectionPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(com.frieren.magic.client.ClientAccess::openRaceSelectionScreen)
        );

        // Paquete de Servidor -> Cliente (Sincronizar hechizo continuo mantenido)
        registrar.playToClient(
                SyncSustainedCastPacket.TYPE,
                SyncSustainedCastPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.setSustainedCast(
                                packet.playerId(), packet.spellId(), packet.active()
                        ))
        );

        // Paquete de Servidor -> Cliente (Sincronizar agujeros negros lanzados y supernova)
        registrar.playToClient(
                SyncBlackHolePacket.TYPE,
                SyncBlackHolePacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.syncBlackHole(
                                packet.id(), packet.x(), packet.y(), packet.z(),
                                packet.rs(), packet.supernovaProgress(), packet.remove()
                        ))
        );

        // Paquete de Servidor -> Cliente (Sincronizar cataclismo Doom)
        registrar.playToClient(
                SyncDoomPacket.TYPE,
                SyncDoomPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.syncDoom(packet))
        );

        // Paquete de Servidor -> Cliente (Sincronizar fases de Catastravia)
        registrar.playToClient(
                SyncCatastraviaPacket.TYPE,
                SyncCatastraviaPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.syncCatastravia(packet))
        );

        // Paquete de Servidor -> Cliente (Lote único por tick de disparos de agujas de Catastravia)
        registrar.playToClient(
                SyncCatastraviaShotsPacket.TYPE,
                SyncCatastraviaShotsPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.onCatastraviaShots(packet))
        );

        // Paquete de Servidor -> Cliente (Sincronizar tornados en el suelo de Waldgose y Daosdorg)
        registrar.playToClient(
                SyncWaldgosePacket.TYPE,
                SyncWaldgosePacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.syncWaldgose(packet))
        );

        // Paquete de Servidor -> Cliente (Sincronizar lanzas de hielo flotantes de Nephtear)
        registrar.playToClient(
                SyncNephtearPacket.TYPE,
                SyncNephtearPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.syncNephtear(packet))
        );

        // Paquete de Servidor -> Cliente (Sincronizar estado de Magia de Vuelo)
        registrar.playToClient(
                SyncFlightPacket.TYPE,
                SyncFlightPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.ClientAccess.setPlayerFlying(packet.playerId(), packet.active()))
        );

        // Paquete de Servidor -> Cliente (Sincronizar trazos y fallos de AonDor)
        registrar.playToClient(
                SyncAonStrokesPacket.TYPE,
                SyncAonStrokesPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.aondor.AonClientDrafts.onSyncPacket(packet))
        );

        // Paquete de Servidor -> Cliente (Sincronizar GameRule aonEasyMode y debugMode)
        registrar.playToClient(
                SyncAonEasyModePacket.TYPE,
                SyncAonEasyModePacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    com.frieren.magic.client.aondor.AonDrawSession.setGameRuleEasyMode(packet.easyMode());
                    com.frieren.magic.client.aondor.AonDrawSession.setDebugMode(packet.debugMode());
                })
        );

        // Paquete de Servidor -> Cliente (Efectos persistentes de AonDor: Ehe, Edo, Ashe)
        registrar.playToClient(
                SyncAonEffectPacket.TYPE,
                SyncAonEffectPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.aondor.AonClientDrafts.onEffectPacket(packet))
        );

        // Paquete de Servidor -> Cliente (Niveles de maestría AonDor)
        registrar.playToClient(
                SyncAonMasteryPacket.TYPE,
                SyncAonMasteryPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() ->
                        com.frieren.magic.client.aondor.AonDrawSession.setMasteryMap(packet.levels()))
        );

        // Paquete de Cliente -> Servidor (Trazos y activación de AonDor)
        registrar.playToServer(
                DrawAonPacket.TYPE,
                DrawAonPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        com.frieren.magic.aondor.AonServerManager.handleDrawPacket(serverPlayer, packet);
                    }
                })
        );

        // Paquete de Cliente -> Servidor (Alternar Magia de Vuelo [V])
        registrar.playToServer(
                ToggleFlightPacket.TYPE,
                ToggleFlightPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        com.frieren.magic.spell.FlightManager.toggleFlight(serverPlayer);
                    }
                })
        );

        // Paquete de Cliente -> Servidor (Activar/Desactivar Magia Defensiva — hold to sustain)
        registrar.playToServer(
                CastDefensiveBarrierPacket.TYPE,
                CastDefensiveBarrierPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            com.frieren.magic.spell.DefensiveBarrierSpell.setBarrierActive(serverPlayer, packet.active());
                            if (packet.active()) {
                                syncManaToPlayer(serverPlayer);
                            }
                        }
                    });
                }
        );

        // Paquete de Cliente -> Servidor (Lanzar Hechizo Canalizado)
        registrar.playToServer(
                CastSpellPacket.TYPE,
                CastSpellPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            com.frieren.magic.registry.ModSpells.getSpell(packet.spellId()).ifPresent(spell -> {
                                ManaData mana = serverPlayer.getData(ModAttachments.MANA);
                                var profile = serverPlayer.getData(ModAttachments.PROFILE);
                                float effectiveManaCost = spell.getManaCost()
                                        * com.frieren.magic.item.StaffItem.getHeldManaEfficiencyModifier(serverPlayer)
                                        * profile.getRace().getManaCostMultiplier();
                                if (mana.getCurrentMana() >= effectiveManaCost) {
                                    mana.consumeMana(effectiveManaCost);
                                    spell.cast(serverPlayer, serverPlayer.serverLevel(), packet.chargedTicks());
                                    // Ganar XP de maestría con el hechizo (Humanos aprenden más rápido)
                                    int gainedXp = Math.max(1, Math.round(5 * profile.getRace().getXpGainMultiplier()));
                                    profile.addSpellXp(spell.getId(), gainedXp);
                                    syncManaToPlayer(serverPlayer);
                                    syncProfileToPlayer(serverPlayer);
                                } else {
                                    serverPlayer.displayClientMessage(Component.literal("§c[Maná insuficiente]"), true);
                                }
                            });
                        }
                    });
                }
        );

        // Paquete de Cliente -> Servidor (Comprender Grimorio)
        registrar.playToServer(
                StudySpellPacket.TYPE,
                StudySpellPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            var profile = serverPlayer.getData(ModAttachments.PROFILE);
                            profile.unlockSpell(packet.spellId());
                            profile.addSpellXp(packet.spellId(), 50); // Bonificación de estudio
                            syncProfileToPlayer(serverPlayer);
                        }
                    });
                }
        );

        // Paquete de Cliente -> Servidor (Seleccionar Hechizo Activo)
        registrar.playToServer(
                SelectSpellPacket.TYPE,
                SelectSpellPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            var profile = serverPlayer.getData(ModAttachments.PROFILE);
                            profile.setSelectedSpell(packet.spellId());
                            syncProfileToPlayer(serverPlayer);
                        }
                    });
                }
        );

        // Paquete de Cliente -> Servidor (Alternar Supresión de Maná)
        registrar.playToServer(
                ToggleSuppressionPacket.TYPE,
                ToggleSuppressionPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            ManaData mana = serverPlayer.getData(ModAttachments.MANA);
                            mana.toggleSuppressing();
                            
                            String statusMsg = mana.isSuppressing() 
                                    ? "§7[Ocultación de Maná: §aACTIVA§7] (Tu presencia mágica desaparece)" 
                                    : "§7[Ocultación de Maná: §cDESACTIVADA§7] (Flujo liberado)";
                            serverPlayer.displayClientMessage(Component.literal(statusMsg), true);

                            // Sincronizar de vuelta al cliente
                            PacketDistributor.sendToPlayer(serverPlayer, new SyncManaPacket(
                                    mana.getCurrentMana(),
                                    mana.getMaxMana(),
                                    mana.isSuppressing()
                            ));
                        }
                    });
                }
        );

        // Paquete de Cliente -> Servidor (Equipar / Desequipar Hechizo en Ranura)
        registrar.playToServer(
                EquipSpellPacket.TYPE,
                EquipSpellPacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            var profile = serverPlayer.getData(ModAttachments.PROFILE);
                            if (packet.equip()) {
                                profile.equipSpell(packet.spellId());
                            } else {
                                profile.unequipSpell(packet.spellId());
                            }
                            syncProfileToPlayer(serverPlayer);
                        }
                    });
                }
        );

        // Paquete de Cliente -> Servidor (Elegir Raza Inicial)
        registrar.playToServer(
                ChooseRacePacket.TYPE,
                ChooseRacePacket.STREAM_CODEC,
                (packet, context) -> {
                    context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer serverPlayer) {
                            try {
                                var race = com.frieren.magic.mana.WizardProfileData.Race.valueOf(packet.raceName().toUpperCase());
                                var profile = serverPlayer.getData(ModAttachments.PROFILE);
                                profile.setRace(race);
                                profile.setHasChosenRace(true);

                                ManaData mana = serverPlayer.getData(ModAttachments.MANA);
                                mana.setMaxMana(profile.calculateMaxMana());
                                mana.addMana(mana.getMaxMana());

                                com.frieren.magic.event.ManaServerEvents.applyRaceAttributes(serverPlayer, profile);
                                syncManaToPlayer(serverPlayer);
                                syncProfileToPlayer(serverPlayer);
                                serverPlayer.displayClientMessage(
                                        Component.literal("§b[Raza elegida: §e" + race.getDisplayName() + "§b]"), true);
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    });
                }
        );
    }

    public static void syncManaToPlayer(ServerPlayer player) {
        ManaData mana = player.getData(ModAttachments.MANA);
        PacketDistributor.sendToPlayer(player, new SyncManaPacket(
                mana.getCurrentMana(),
                mana.getMaxMana(),
                mana.isSuppressing()
        ));
    }

    public static void syncProfileToPlayer(ServerPlayer player) {
        var profile = player.getData(ModAttachments.PROFILE);
        PacketDistributor.sendToPlayer(player, new SyncProfilePacket(
                profile.getRace().getDisplayName(),
                profile.getTotalMagicXp(),
                profile.getRank().getTitle(),
                profile.getUnlockedSpellsList(),
                profile.getEquippedSpells(),
                profile.getSelectedSpell(),
                profile.getMaxSpellSlots()
        ));
    }

    public static void sendSpellVfx(net.minecraft.server.level.ServerLevel level, String spellId,
                                    net.minecraft.world.phys.Vec3 start, net.minecraft.world.phys.Vec3 end,
                                    float radius, int durationTicks) {
        PacketDistributor.sendToPlayersNear(
                level, null, start.x, start.y, start.z, 96.0,
                new SpawnSpellVfxPacket(spellId, start.x, start.y, start.z, end.x, end.y, end.z, radius, durationTicks)
        );
    }

    public static void syncSustainedCast(ServerPlayer player, String spellId, boolean active) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player, new SyncSustainedCastPacket(player.getUUID(), spellId, active)
        );
    }

    public static void syncAonMastery(ServerPlayer player) {
        var kd = player.getData(ModAttachments.AON_KNOWLEDGE);
        PacketDistributor.sendToPlayer(player, new SyncAonMasteryPacket(kd.getMasteryLevels()));
    }
}
