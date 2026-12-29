package com.mutantrework.client.skeleton;

import com.mutantrework.client.WitheredTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.client.init.ClientModRegistry;
import fuzs.mutantmonsters.client.renderer.entity.MutantSkeletonRenderer;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Quaternionf;

/** Brazo derecho suelto, con su manga y su ballesta. El origen es el hombro y la mano cae hacia +y. */
public final class ArmModel {
    private final SkeletonRig bones;
    private final SkeletonRig clothes;
    private final CrossbowModel crossbow;
    private boolean steel;

    public ArmModel(EntityModelSet models) {
        this.bones = new SkeletonRig(models.bakeLayer(ClientModRegistry.MUTANT_SKELETON).getChild("base"));
        this.clothes = new SkeletonRig(models.bakeLayer(HunterModels.CLOTHES.layer).getChild("base"));
        this.crossbow = new CrossbowModel(models.bakeLayer(HunterModels.CROSSBOW.layer));
    }

    public void setSteel(boolean steel) {
        this.steel = steel;
        this.crossbow.steel = steel;
    }

    public void pose(float elbow, float draw, boolean loaded) {
        for (SkeletonRig rig : new SkeletonRig[]{this.bones, this.clothes}) {
            rig.arm[0].setPos(0.0F, 0.0F, 0.0F);
            rig.elbow[0].xRot = elbow;
        }
        this.crossbow.pose(draw, loaded);
    }

    private ModelPart[] chain() {
        return new ModelPart[]{this.bones.arm[0], this.bones.upperArm[0], this.bones.elbow[0], this.bones.forearm[0]};
    }

    /** Giro para que la ballesta mire al frente aunque el brazo este del reves. {@code base} es el giro dado al brazo entero. */
    public Quaternionf aimed(Quaternionf base, float pitch) {
        Quaternionf hand = new Quaternionf(base);
        for (ModelPart part : this.chain()) hand.mul(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        return hand.invert().mul(new Quaternionf().rotationX(pitch));
    }

    public void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, Quaternionf weapon) {
        this.bones.arm[0].render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(this.steel ? WitheredTexture.get() : MutantSkeletonRenderer.TEXTURE_LOCATION)), light, overlay);
        this.clothes.arm[0].render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(this.steel))), light, overlay);
        this.crossbow.renderInHand(pose, buffers, light, overlay, this.chain(), weapon, -1, false);
    }
}
