package com.mutantrework.client.skeleton;

import com.mutantrework.client.creeper.CreeperModels;
import com.mutantrework.coop.Boon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Las mejoras que llevan los mensajeros, apoyadas en las manos: el origen es la palma y arriba es -y. */
public final class GiftModel {
    private final SkeletonRig clothes;
    private final ModelPart bolt;
    private final ModelPart helmet;
    private final ModelPart knee;

    public GiftModel(EntityModelSet models) {
        this.clothes = new SkeletonRig(models.bakeLayer(HunterModels.CLOTHES.layer).getChild("base"));
        this.bolt = models.bakeLayer(HunterModels.BOLT.layer);
        this.bolt.getChild("charge").visible = false;
        this.helmet = models.bakeLayer(CreeperModels.HEAVY_HELMET.layer);
        this.knee = models.bakeLayer(CreeperModels.HEAVY_KNEE.layer);
    }

    public void render(Boon cargo, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(true)));
        switch (cargo) {
            case PAULDRONS -> this.pair(this.clothes.shoulder, 0.42F, -0.05F, pose, buffer, light);
            case KNEES -> this.pair(this.clothes.shin, 0.3F, -0.65F, pose, buffer, light);
            case ARROWS -> {
                for (int i = 0; i < 5; i++) {
                    pose.pushPose();
                    pose.translate((i - 2) * 0.09F, -0.08F - (i % 2) * 0.1F, 0.0F);
                    pose.mulPose(Axis.YP.rotationDegrees(90.0F + (i - 2) * 4.0F));
                    this.bolt.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, ClothesModel.NETHERITE);
                    pose.popPose();
                }
            }
            case HELMET -> {
                pose.pushPose();
                pose.translate(0.0F, -0.4F, 0.0F);
                // En la cabeza del creeper +z es arriba
                pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                this.helmet.render(pose, creeper(buffers), light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            case GREAVES -> {
                for (int i = 0; i < 2; i++) {
                    pose.pushPose();
                    pose.translate(i == 0 ? -0.32F : 0.32F, -0.35F, 0.0F);
                    this.knee.render(pose, creeper(buffers), light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
            }
            default -> {
            }
        }
    }

    private static VertexConsumer creeper(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityCutoutNoCull(CreeperModels.texture(true)));
    }

    private void pair(ModelPart[] parts, float side, float up, PoseStack pose, VertexConsumer buffer, int light) {
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.translate(i == 0 ? -side : side, up, 0.0F);
            parts[i].getChild("steel").render(pose, buffer, light, OverlayTexture.NO_OVERLAY, ClothesModel.NETHERITE);
            pose.popPose();
        }
    }
}
