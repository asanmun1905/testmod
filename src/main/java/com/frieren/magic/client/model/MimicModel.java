package com.frieren.magic.client.model;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.entity.MimicEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class MimicModel<T extends MimicEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "mimic"), "main");

    private final ModelPart root;
    private final ModelPart lid;
    private final ModelPart upperMouth;
    private final ModelPart lowerMouth;
    private final ModelPart tongue;

    public MimicModel(ModelPart root) {
        this.root = root.getChild("root");
        ModelPart base = this.root.getChild("base");
        this.lowerMouth = base.getChild("lower_mouth");
        this.tongue = base.getChild("tongue");
        this.lid = this.root.getChild("lid");
        this.upperMouth = this.lid.getChild("upper_mouth");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition root = partdefinition.addOrReplaceChild("root",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Base del cofre (14x10x14, apoyada en y=24)
        PartDefinition base = root.addOrReplaceChild("base",
                CubeListBuilder.create()
                        .texOffs(0, 19)
                        .addBox(-7.0F, 14.0F, -7.0F, 14.0F, 10.0F, 14.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Dientes inferiores dentro del borde de la base
        base.addOrReplaceChild("lower_mouth",
                CubeListBuilder.create()
                        // Colmillos delanteros
                        .texOffs(56, 10).addBox(-5.0F, 11.5F, -6.0F, 2.0F, 3.0F, 1.0F)
                        .texOffs(56, 6).addBox(-2.0F, 12.0F, -6.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(1.0F, 12.0F, -6.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 10).addBox(3.0F, 11.5F, -6.0F, 2.0F, 3.0F, 1.0F)
                        // Dientes laterales
                        .texOffs(56, 6).addBox(-6.0F, 12.0F, -3.5F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(-6.0F, 12.0F, -0.5F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(5.0F, 12.0F, -3.5F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(5.0F, 12.0F, -0.5F, 1.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Lengua monstruosa dentro de la cavidad
        base.addOrReplaceChild("tongue",
                CubeListBuilder.create()
                        .texOffs(0, 44)
                        .addBox(-3.0F, -1.0F, -5.0F, 6.0F, 2.0F, 8.0F),
                PartPose.offset(0.0F, 13.5F, 0.0F));

        // Tapa con bisagra trasera (z = +7, y = 14) + cerradura frontal
        PartDefinition lid = root.addOrReplaceChild("lid",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-7.0F, -5.0F, -14.0F, 14.0F, 5.0F, 14.0F)
                        .texOffs(56, 0)
                        .addBox(-1.0F, -2.0F, -15.0F, 2.0F, 4.0F, 1.0F),
                PartPose.offset(0.0F, 14.0F, 7.0F));

        // Dientes superiores y ojos amenazantes ocultos bajo la tapa
        lid.addOrReplaceChild("upper_mouth",
                CubeListBuilder.create()
                        // Dientes superiores frontales
                        .texOffs(56, 6).addBox(-6.0F, -0.2F, -13.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 10).addBox(-3.5F, -0.2F, -13.0F, 2.0F, 3.0F, 1.0F)
                        .texOffs(56, 6).addBox(-0.5F, -0.2F, -13.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 10).addBox(1.5F, -0.2F, -13.0F, 2.0F, 3.0F, 1.0F)
                        .texOffs(56, 6).addBox(5.0F, -0.2F, -13.0F, 1.0F, 2.0F, 1.0F)
                        // Dientes superiores laterales
                        .texOffs(56, 6).addBox(-6.0F, -0.2F, -10.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(-6.0F, -0.2F, -7.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(5.0F, -0.2F, -10.0F, 1.0F, 2.0F, 1.0F)
                        .texOffs(56, 6).addBox(5.0F, -0.2F, -7.0F, 1.0F, 2.0F, 1.0F)
                        // Ojos brillantes dentro de las sombras de la tapa
                        .texOffs(56, 15).addBox(-4.5F, -0.2F, -9.0F, 2.0F, 2.0F, 1.0F)
                        .texOffs(56, 15).addBox(2.5F, -0.2F, -9.0F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public void prepareMobModel(T entity, float limbSwing, float limbSwingAmount, float partialTick) {
        super.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
        setLid(entity.getLidOpenAmount(partialTick), true);
    }

    public void setLid(float open, boolean monster) {
        this.lid.xRot = -open * 1.35F;

        boolean mouthVisible = monster && open > 0.16F;
        this.upperMouth.visible = mouthVisible;
        this.lowerMouth.visible = mouthVisible;
        this.tongue.visible = mouthVisible;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isAwakened() && limbSwingAmount > 0.02F) {
            this.root.y = -Math.abs(Mth.sin(limbSwing * 1.2F)) * limbSwingAmount * 3.5F;
            this.root.zRot = Mth.cos(limbSwing * 1.2F) * limbSwingAmount * 0.12F;
        } else {
            this.root.y = 0.0F;
            this.root.zRot = 0.0F;
        }

        if (this.tongue.visible) {
            this.tongue.z = -3.0F - 1.4F * Mth.sin(ageInTicks * 0.28F);
            this.tongue.xRot = 0.10F + 0.12F * Mth.sin(ageInTicks * 0.35F);
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
