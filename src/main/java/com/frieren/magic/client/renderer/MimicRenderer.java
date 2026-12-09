package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.entity.MimicEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Renders the Mimic entity as a chest with an animated hinged lid (jaw).
 * Dormant = perfectly still closed chest. Awakened = lid swings open revealing jagged teeth.
 */
@OnlyIn(Dist.CLIENT)
public class MimicRenderer extends EntityRenderer<MimicEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/mimic.png");

    // Model parts baked at construction time from the LayerDefinition
    private final ModelPart body;
    private final ModelPart lid;
    private final ModelPart teeth;

    public MimicRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5f;

        // Build the model inline (LayerDefinition approach without full GeomRegistry wiring)
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Body (bottom half of chest, 14×14×14 like a vanilla chest)
        PartDefinition bodyPart = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 19).addBox(-7.0F, 0.0F, -7.0F, 14.0F, 10.0F, 14.0F),
                PartPose.ZERO);

        // Lid (top half, pivot at the back top edge of body so it swings like a real lid)
        PartDefinition lidPart = root.addOrReplaceChild("lid",
                CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -5.0F, -14.0F, 14.0F, 5.0F, 14.0F),
                PartPose.offset(0.0F, 9.0F, 7.0F));

        // Simple jagged teeth rows along inner lip of lid (decorative quads)
        // We'll represent them as small cubes inside the lid
        lidPart.addOrReplaceChild("teeth",
                CubeListBuilder.create().texOffs(56, 0).addBox(-6.0F, -1.5F, -13.5F, 12.0F, 2.0F, 1.0F),
                PartPose.ZERO);

        LayerDefinition layerDef = LayerDefinition.create(mesh, 128, 64);
        ModelPart rootPart = layerDef.bakeRoot();

        this.body  = rootPart.getChild("body");
        this.lid   = rootPart.getChild("lid");
        this.teeth = this.lid.getChild("teeth");
    }

    @Override
    public ResourceLocation getTextureLocation(MimicEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(MimicEntity entity, net.minecraft.core.BlockPos pos) {
        return entity.isAwakened() ? Math.max(super.getBlockLightLevel(entity, pos), 7) : super.getBlockLightLevel(entity, pos);
    }

    @Override
    public void render(MimicEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {

        poseStack.pushPose();

        // Snap rotation to nearest 90° when dormant; allow free yaw when awakened
        float yaw = entity.isAwakened()
                ? Mth.lerp(partialTick, entity.yBodyRotO, entity.yBodyRot)
                : Math.round(entity.getYRot() / 90.0F) * 90.0F;

        poseStack.translate(0.0, 0.01, 0.0); // tiny lift to avoid z-fighting with floor
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.scale(1.0F, 1.0F, 1.0F);

        // Animate the lid hinge angle
        float lidAngle = entity.getLidOpenAmount(partialTick);
        float lidRotX = -(lidAngle * Mth.PI * 0.75F); // max ~135° open

        this.lid.xRot = lidRotX;

        // Render body and lid using the chest texture
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutout(TEXTURE));

        int light = entity.isAwakened() ? LightTexture.FULL_BRIGHT : packedLight;
        this.body.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);
        this.lid.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }
}
