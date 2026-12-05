package com.example.deathstrike;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Простая модель дельтакрыла: фюзеляж, нос, крыло ступенями, шайбы на концах, винт. Нос смотрит в +Z. */
public class DroneModel extends EntityModel<DroneEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(DeathStrikeMod.MOD_ID, "drone"), "main");

    private final ModelPart root;

    public DroneModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();

        // y в модели направлен вниз, поэтому «вверх» = минус
        p.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-2f, -2f, -22f, 4f, 4f, 44f), PartPose.ZERO);
        p.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-1f, -1f, 22f, 2f, 2f, 8f), PartPose.ZERO);

        // крыло-дельта: ступени от широкого заднего края к узкому носу
        p.addOrReplaceChild("wing1", CubeListBuilder.create().texOffs(0, 32)
                .addBox(-22f, -0.5f, -22f, 44f, 1f, 12f), PartPose.ZERO);
        p.addOrReplaceChild("wing2", CubeListBuilder.create().texOffs(0, 48)
                .addBox(-16f, -0.5f, -10f, 32f, 1f, 9f), PartPose.ZERO);
        p.addOrReplaceChild("wing3", CubeListBuilder.create().texOffs(0, 64)
                .addBox(-10f, -0.5f, -1f, 20f, 1f, 9f), PartPose.ZERO);
        p.addOrReplaceChild("wing4", CubeListBuilder.create().texOffs(0, 80)
                .addBox(-4f, -0.5f, 8f, 8f, 1f, 8f), PartPose.ZERO);

        // шайбы на концах крыла
        p.addOrReplaceChild("fin_r", CubeListBuilder.create().texOffs(64, 32)
                .addBox(21.5f, -8f, -22f, 1f, 16f, 7f), PartPose.ZERO);
        p.addOrReplaceChild("fin_l", CubeListBuilder.create().texOffs(64, 56)
                .addBox(-22.5f, -8f, -22f, 1f, 16f, 7f), PartPose.ZERO);

        // винт сзади
        p.addOrReplaceChild("prop_v", CubeListBuilder.create().texOffs(64, 80)
                .addBox(-0.5f, -8f, -24f, 1f, 16f, 1f), PartPose.ZERO);
        p.addOrReplaceChild("prop_h", CubeListBuilder.create().texOffs(64, 100)
                .addBox(-8f, -0.5f, -24f, 16f, 1f, 1f), PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(DroneEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float r, float g, float b, float a) {
        root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
