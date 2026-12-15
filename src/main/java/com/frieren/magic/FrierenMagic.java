package com.frieren.magic;

import com.frieren.magic.entity.ManaWrenEntity;
import com.frieren.magic.entity.MimicEntity;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModBlocks;
import com.frieren.magic.registry.ModCreativeTabs;
import com.frieren.magic.registry.ModEntities;
import com.frieren.magic.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import org.slf4j.Logger;

@Mod(FrierenMagic.MOD_ID)
public class FrierenMagic {
    public static final String MOD_ID = "frieren_magic";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FrierenMagic(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Initializing Frieren Magic - Visualization & Mana System");
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, ModConfig.SPEC);

        // Registrar Attachment Types de NeoForge (Maná persistente)
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);

        // Registrar Bloques (Minerales, cristal y flor de la luna azul)
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.STORAGE.register(modEventBus);

        // Registrar Items (Báculos, grimorios, gemas y BlockItems)
        ModItems.ITEMS.register(modEventBus);

        // Registrar Entidades (Proyectiles mágicos y mobs)
        ModEntities.ENTITIES.register(modEventBus);

        // Registrar Atributos y Spawn Placements de Entidades (Mímico y otros mobs personalizados)
        modEventBus.addListener(FrierenMagic::registerEntityAttributes);
        modEventBus.addListener(FrierenMagic::registerSpawnPlacements);

        // Registrar Red de paquetes C2S / S2C
        modEventBus.addListener(com.frieren.magic.network.ModNetworking::registerPayloads);
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) ->
                e.enqueueWork(com.frieren.magic.aondor.AonGameRules::register));

        // Registrar Pestaña del modo Creativo
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        // Registrar Eventos del Cliente (Overlay de Maná y Keybinds)
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            com.frieren.magic.client.FrierenClientModEvents.initClient(modEventBus);
        }
    }

    private static void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.MANA_WREN.get(), ManaWrenEntity.createAttributes().build());
        event.put(ModEntities.MIMIC.get(), MimicEntity.createAttributes().build());
        event.put(ModEntities.ARCHIVE_MIMIC.get(), MimicEntity.createAttributes().build());
        event.put(ModEntities.ZOLTRAAK_SINGLE_CASTER.get(), com.frieren.magic.entity.SpellCasterDummyEntity.createAttributes().build());
        event.put(ModEntities.ZOLTRAAK_RAPID_CASTER.get(), com.frieren.magic.entity.SpellCasterDummyEntity.createAttributes().build());
        event.put(ModEntities.ZOLTRAAK_LARGE_CASTER.get(), com.frieren.magic.entity.SpellCasterDummyEntity.createAttributes().build());
        event.put(ModEntities.VOLLZANBEL_CASTER.get(), com.frieren.magic.entity.SpellCasterDummyEntity.createAttributes().build());
        event.put(ModEntities.DEFENSIVE_BARRIER_CASTER.get(), com.frieren.magic.entity.SpellCasterDummyEntity.createAttributes().build());
        event.put(ModEntities.PERMANENT_BARRIER_CASTER.get(), com.frieren.magic.entity.SpellCasterDummyEntity.createAttributes().build());
    }

    private static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                ModEntities.MANA_WREN.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
                ModEntities.MIMIC.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        pos.getY() < 45 && Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
                ModEntities.ARCHIVE_MIMIC.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entityType, level, spawnType, pos, random) ->
                        pos.getY() < 45 && Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
    }
}
