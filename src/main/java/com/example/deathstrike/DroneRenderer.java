package com.example.deathstrike;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.slf4j.Logger;

public class DroneRenderer extends EntityRenderer<DroneEntity> {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Белая текстура 16×16: цвет берётся из вершин модели. */
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(DeathStrikeMod.MOD_ID, "textures/entity/drone_white.png");

    /** Размер дрона в игре: исходная модель длиной ~1.0, здесь она становится ~3.4 блока. */
    private static final float SCALE = 3.4f;

    private DroneMesh mesh;

    public DroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        try {
            this.mesh = DroneMesh.load(context.getResourceManager());
        } catch (Exception e) {
            LOGGER.error("Не удалось загрузить модель дрона {}", DroneMesh.ID, e);
        }
    }

    @Override
    public void render(DroneEntity drone, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        float yaw = Mth.rotLerp(partialTick, drone.yRotO, drone.getYRot());
        float pitch = Mth.lerp(partialTick, drone.xRotO, drone.getXRot());

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw)); // нос по направлению полёта
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.scale(SCALE, SCALE, SCALE);

        if (mesh != null) {
            VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            PoseStack.Pose last = poseStack.last();
            Matrix4f pose = last.pose();
            Matrix3f normal = last.normal();
            for (int f = 0; f < mesh.faceCount; f++) {
                for (int k = 0; k < 3; k++) {
                    int v = (mesh.idx[f * 3 + k] & 0xFFFF) * 3;
                    vc.vertex(pose, mesh.pos[v], mesh.pos[v + 1], mesh.pos[v + 2])
                            .color(mesh.col[v] & 0xFF, mesh.col[v + 1] & 0xFF, mesh.col[v + 2] & 0xFF, 255)
                            .uv(0.5f, 0.5f)
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(packedLight)
                            .normal(normal, mesh.nrm[v], mesh.nrm[v + 1], mesh.nrm[v + 2])
                            .endVertex();
                }
            }
        }
        poseStack.popPose();

        super.render(drone, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(DroneEntity drone) {
        return TEXTURE;
    }
}
