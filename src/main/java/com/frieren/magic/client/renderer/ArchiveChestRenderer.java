package com.frieren.magic.client.renderer;

import com.frieren.magic.block.ArchiveChest;
import com.frieren.magic.client.model.MimicModel;
import com.frieren.magic.entity.MimicEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.ChestBlock;

public final class ArchiveChestRenderer implements BlockEntityRenderer<ArchiveChest.Storage> {
    private final MimicModel<MimicEntity> model;

    public ArchiveChestRenderer(BlockEntityRendererProvider.Context context) {
        model = new MimicModel<>(context.bakeLayer(MimicModel.LAYER_LOCATION));
    }

    @Override
    public void render(ArchiveChest.Storage chest, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        float yaw = chest.getBlockState().getValue(ChestBlock.FACING).toYRot();
        float closed = 1 - chest.getOpenNess(partialTick);
        model.setLid(1 - closed * closed * closed, false);
        pose.pushPose();
        pose.translate(.5, 1.501, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-1, -1, 1);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MimicRenderer.ARCHIVE)),
                light, overlay, -1);
        pose.popPose();
    }
}
