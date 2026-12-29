package com.mutantrework.client.skeleton;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** Ballesta compuesta con la cuerda movil. */
public final class CrossbowModel {
    /** Poleas y punto de reposo de la cuerda, en coordenadas de la ballesta. */
    private static final float CAM_X = 18.5F;
    private static final float CAM_Z = -11.5F;
    private static final float STRING_Y = -4.4F;
    private static final float DRAWN_Z = -1.0F;

    private final ModelPart root;
    private final ModelPart bow;
    private final ModelPart arrow;
    private final ModelPart[] strings = new ModelPart[2];
    boolean steel;

    public void setSteel(boolean steel) {
        this.steel = steel;
    }

    public CrossbowModel(ModelPart root) {
        this.root = root;
        this.bow = root.getChild("bow");
        this.arrow = this.bow.getChild("arrow");
        this.strings[0] = this.bow.getChild("string1");
        this.strings[1] = this.bow.getChild("string2");
    }

    /** @param draw cuerda tensada, de 0 a 1 */
    public void pose(float draw, boolean loaded) {
        this.arrow.visible = loaded;
        float z = Mth.lerp(draw, CAM_Z + 1.5F, DRAWN_Z);
        this.arrow.z = Mth.lerp(draw, -6.0F, 0.0F);
        for (int i = 0; i < 2; i++) {
            ModelPart string = this.strings[i];
            float side = i == 0 ? -1.0F : 1.0F;
            string.setPos(-0.5F + CAM_X * side, STRING_Y, CAM_Z);
            float x = -CAM_X * side;
            float back = z - CAM_Z;
            string.yRot = (float) Math.atan2(-back, x);
            string.xScale = Mth.sqrt(x * x + back * back);
        }
    }

    /** @param arrowColor tinte de la flecha; con {@code arrowGlow} ademas brilla */
    public void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int arrowColor, boolean arrowGlow) {
        boolean loaded = this.arrow.visible;
        this.arrow.visible = false;
        this.root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(this.steel))), light, overlay);
        this.root.render(pose, buffers.getBuffer(RenderType.eyes(HunterModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        this.arrow.visible = loaded;
        if (!loaded) return;
        pose.pushPose();
        this.bow.translateAndRotate(pose);
        this.arrow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(this.steel))),
                arrowGlow ? LightTexture.FULL_BRIGHT : light, overlay, arrowColor);
        pose.popPose();
    }

    /** La dibuja en la mano que hay al final de {@code chain}. */
    void renderInHand(PoseStack pose, MultiBufferSource buffers, int light, int overlay, ModelPart[] chain, Quaternionf turn,
                      int arrowColor, boolean arrowGlow) {
        pose.pushPose();
        for (ModelPart part : chain) part.translateAndRotate(pose);
        pose.translate(0.0F, ArmReach.FORE / 16.0F, 0.0F);
        pose.mulPose(turn);
        pose.scale(SkeletonPoses.WEAPON, SkeletonPoses.WEAPON, SkeletonPoses.WEAPON);
        pose.translate(-SkeletonPoses.GRIP.x / 16.0F, -SkeletonPoses.GRIP.y / 16.0F, -SkeletonPoses.GRIP.z / 16.0F);
        this.render(pose, buffers, light, overlay, arrowColor, arrowGlow);
        pose.popPose();
    }
}
