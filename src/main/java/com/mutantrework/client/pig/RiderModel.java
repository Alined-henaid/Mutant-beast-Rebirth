package com.mutantrework.client.pig;

import com.mutantrework.entity.PigHunter;
import com.mutantrework.pig.PigAction;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.pig.RiderRole;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Jinete esqueleto. Las piezas de cada oficio solo se ven en el suyo. */
public final class RiderModel extends EntityModel<PigHunter> {
    final ModelPart root;
    final ModelPart body;
    final ModelPart head;
    final ModelPart rightArm;
    final ModelPart leftArm;
    private final ModelPart[] legs;
    private final ModelPart[] shins;

    RiderModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = root.getChild("head");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.legs = new ModelPart[]{root.getChild("right_leg"), root.getChild("left_leg")};
        this.shins = new ModelPart[]{this.legs[0].getChild("shin"), this.legs[1].getChild("shin")};
    }

    @Override
    public void setupAnim(PigHunter rider, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.root.getAllParts().forEach(ModelPart::resetPose);
        RiderRole role = rider.role();
        this.body.getChild("quiver").visible = role == RiderRole.LANCER;
        this.body.getChild("big_quiver").visible = role == RiderRole.SHOOTER;
        this.body.getChild("trapper").visible = role == RiderRole.TRAPPER;
        this.body.getChild("lancer").visible = role == RiderRole.LANCER;
        boolean steel = rider.isSteel();
        this.body.getChild("steel").visible = steel && role != RiderRole.LANCER;
        this.rightArm.getChild("steel").visible = this.leftArm.getChild("steel").visible = steel;
        for (ModelPart shin : this.shins) shin.getChild("steel").visible = steel;
        // Una sola hombrera, menos el embestidor
        this.leftArm.getChild("pad").visible = role == RiderRole.LANCER;
        float yaw = netHeadYaw * Mth.DEG_TO_RAD;
        float pitch = headPitch * Mth.DEG_TO_RAD;
        this.head.yRot = yaw;
        this.head.xRot = pitch;
        float wave = Mth.sin(ageInTicks * 0.09F) * 0.06F;
        this.body.getChild("cloth0").xRot = this.riding ? -1.1F : -0.05F + wave - 0.5F * limbSwingAmount;
        this.body.getChild("cloth1").xRot = this.riding ? 0.7F + wave : 0.1F + wave + 0.6F * limbSwingAmount;

        PigAction action = PigAction.NONE;
        float t = 0.0F;
        if (rider.getVehicle() instanceof SpiderPig pig) {
            ReworkedPig state = ReworkedPig.of(pig);
            action = state.mutantrework$action();
            t = state.mutantrework$actionTick() + Mth.clamp(ageInTicks - rider.tickCount, 0.0F, 1.0F);
        }
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1.0F : -1.0F;
            if (this.riding) {
                this.legs[i].xRot = -1.05F;
                this.legs[i].yRot = 0.75F * side;
                this.shins[i].xRot = 1.25F;
            } else {
                float step = Mth.cos(limbSwing * 0.66F + i * Mth.PI) * limbSwingAmount;
                this.legs[i].xRot = 1.3F * step;
                this.shins[i].xRot = Math.max(0.0F, -step) * 1.2F;
            }
        }
        if (this.riding) {
            PigPoses.rider(this, role, action, t, yaw, pitch, ageInTicks);
            return;
        }
        // A pie huye con los brazos por delante
        this.rightArm.xRot = -0.9F + Mth.cos(limbSwing * 0.66F) * 0.5F * limbSwingAmount;
        this.leftArm.xRot = -0.4F - Mth.cos(limbSwing * 0.66F) * limbSwingAmount;
        this.body.xRot = 0.15F * limbSwingAmount;
    }

    /** Lleva el dibujo a su mano derecha, con -z a lo largo del brazo. */
    void toHand(PoseStack pose) {
        this.root.translateAndRotate(pose);
        this.rightArm.translateAndRotate(pose);
        pose.translate(0.0F, 0.6F, -0.06F);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F));
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        this.root.render(pose, buffer, light, overlay, color);
    }
}
