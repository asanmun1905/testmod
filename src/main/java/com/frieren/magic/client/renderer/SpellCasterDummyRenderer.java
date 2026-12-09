package com.frieren.magic.client.renderer;

import com.frieren.magic.entity.SpellCasterDummyEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Renderer humanoide estándar para los mobs de demostración de hechizos.
 */
@OnlyIn(Dist.CLIENT)
public class SpellCasterDummyRenderer extends HumanoidMobRenderer<SpellCasterDummyEntity, HumanoidModel<SpellCasterDummyEntity>> {

    private static final ResourceLocation STEVE_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public SpellCasterDummyRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(SpellCasterDummyEntity entity) {
        return STEVE_TEX;
    }
}
