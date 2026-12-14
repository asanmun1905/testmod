package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.model.MimicModel;
import com.frieren.magic.entity.MimicEntity;
import com.frieren.magic.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class MimicRenderer extends MobRenderer<MimicEntity, MimicModel<MimicEntity>> {
    private static final ResourceLocation CHEST =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/mimic.png");
    private static final ResourceLocation ARCHIVE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/archive_mimic.png");

    public MimicRenderer(EntityRendererProvider.Context context) {
        super(context, new MimicModel<>(context.bakeLayer(MimicModel.LAYER_LOCATION)), 0.45f);
    }

    @Override
    public ResourceLocation getTextureLocation(MimicEntity entity) {
        return entity.getType() == ModEntities.ARCHIVE_MIMIC.get() ? ARCHIVE : CHEST;
    }

    @Override
    protected void setupRotations(MimicEntity entity, PoseStack pose, float bob, float yaw,
                                  float partialTick, float scale) {
        float facing = entity.isAwakened() ? yaw : Math.round(entity.getYRot() / 90f) * 90f;
        super.setupRotations(entity, pose, bob, facing, partialTick, scale);
    }
}
