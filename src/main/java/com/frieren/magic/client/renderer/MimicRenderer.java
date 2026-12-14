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
    private final net.minecraft.client.model.geom.ModelPart disguise;
    private final net.minecraft.client.resources.model.Material material;
    static final ResourceLocation ARCHIVE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/archive_mimic.png");

    public MimicRenderer(EntityRendererProvider.Context context) {
        super(context, new MimicModel<>(context.bakeLayer(MimicModel.LAYER_LOCATION)), 0.45f);
        disguise = context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.CHEST);
        var date = java.time.LocalDate.now();
        material = date.getMonthValue() == 12 && date.getDayOfMonth() >= 24 && date.getDayOfMonth() <= 26
                ? net.minecraft.client.renderer.Sheets.CHEST_XMAS_LOCATION
                : net.minecraft.client.renderer.Sheets.CHEST_LOCATION;
    }

    @Override
    protected float getShadowRadius(MimicEntity entity) {
        return entity.isAwakened() ? super.getShadowRadius(entity) : 0;
    }

    @Override
    public void render(MimicEntity entity, float yaw, float partialTick, PoseStack pose,
                       net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        if (entity.isAwakened() || entity.getType() == ModEntities.ARCHIVE_MIMIC.get() || entity.isInvisible()) {
            super.render(entity, yaw, partialTick, pose, buffers, light);
            return;
        }
        // Use the actual chest atlas, including resource packs and the seasonal variant.
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90f * Math.round(entity.getYRot() / 90f)));
        pose.translate(-.5, 0, -.5);
        disguise.render(pose, material.buffer(buffers, net.minecraft.client.renderer.RenderType::entityCutout),
                light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        pose.popPose();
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
