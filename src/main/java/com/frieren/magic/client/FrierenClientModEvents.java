package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.model.MimicModel;
import com.frieren.magic.client.renderer.ManaWrenRenderer;
import com.frieren.magic.client.renderer.VollzanbelRenderer;
import com.frieren.magic.client.renderer.ZoltraakRenderer;
import com.frieren.magic.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public class FrierenClientModEvents {

    public static void initClient(IEventBus modEventBus) {
        modEventBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class,
                event -> event.registerLayerDefinition(MimicModel.LAYER_LOCATION, MimicModel::createBodyLayer));
        modEventBus.addListener(FrierenShaders::onRegisterShaders);
        modEventBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            event.register(ModKeyBindings.CAST_DEFENSIVE_BARRIER);
            event.register(ModKeyBindings.CYCLE_SPELL);
            event.register(ModKeyBindings.QUICK_SPELL_1);
            event.register(ModKeyBindings.QUICK_SPELL_2);
            event.register(ModKeyBindings.QUICK_SPELL_3);
            event.register(ModKeyBindings.TOGGLE_CONCEALMENT);
            event.register(ModKeyBindings.OPEN_WIZARD_MENU);
            event.register(ModKeyBindings.TOGGLE_FLIGHT);
            event.register(ModKeyBindings.AON_DRAW_MODE);
        });

        modEventBus.addListener(RegisterGuiLayersEvent.class, event -> {
            event.registerAbove(VanillaGuiLayers.PLAYER_HEALTH,
                    ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "mana_overlay"),
                    ManaOverlayRenderer::renderManaOverlay);
        });

        // Registrar Renderers de Proyectiles y Entidades Mágicas
        modEventBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
            event.registerEntityRenderer(ModEntities.ZOLTRAAK_PROJECTILE.get(),
                    ZoltraakRenderer::new);
            event.registerEntityRenderer(ModEntities.VOLLZANBEL_PROJECTILE.get(),
                    VollzanbelRenderer::new);
            event.registerEntityRenderer(ModEntities.CLOTHES_DISSOLVING_POTION_PROJECTILE.get(),
                    ThrownItemRenderer::new);
            event.registerBlockEntityRenderer(com.frieren.magic.registry.ModBlocks.ARCHIVE_STORAGE.get(),
                    com.frieren.magic.client.renderer.ArchiveChestRenderer::new);
            event.registerEntityRenderer(ModEntities.MANA_WREN.get(), ManaWrenRenderer::new);
            event.registerEntityRenderer(ModEntities.MIMIC.get(),
                    com.frieren.magic.client.renderer.MimicRenderer::new);
            event.registerEntityRenderer(ModEntities.ARCHIVE_MIMIC.get(),
                    com.frieren.magic.client.renderer.MimicRenderer::new);
            event.registerEntityRenderer(ModEntities.ZOLTRAAK_SINGLE_CASTER.get(),
                    com.frieren.magic.client.renderer.SpellCasterDummyRenderer::new);
            event.registerEntityRenderer(ModEntities.ZOLTRAAK_RAPID_CASTER.get(),
                    com.frieren.magic.client.renderer.SpellCasterDummyRenderer::new);
            event.registerEntityRenderer(ModEntities.ZOLTRAAK_LARGE_CASTER.get(),
                    com.frieren.magic.client.renderer.SpellCasterDummyRenderer::new);
            event.registerEntityRenderer(ModEntities.VOLLZANBEL_CASTER.get(),
                    com.frieren.magic.client.renderer.SpellCasterDummyRenderer::new);
            event.registerEntityRenderer(ModEntities.DEFENSIVE_BARRIER_CASTER.get(),
                    com.frieren.magic.client.renderer.SpellCasterDummyRenderer::new);
            event.registerEntityRenderer(ModEntities.PERMANENT_BARRIER_CASTER.get(),
                    com.frieren.magic.client.renderer.SpellCasterDummyRenderer::new);
        });
    }
}
