package com.mutantrework.client.skeleton;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Ropa del cazador: sigue los huesos del esqueleto y mueve la capa. */
final class ClothesModel {
    /** Tinte del acero cuando es de netherite. */
    static final int NETHERITE = 0xFF6B5A66;

    final SkeletonRig rig;
    private final ModelPart root;
    private final ModelPart cape;
    private final ModelPart tail;
    final ModelPart eye;
    private boolean steel;

    ClothesModel(EntityModelSet models) {
        this.root = models.bakeLayer(HunterModels.CLOTHES.layer);
        this.rig = new SkeletonRig(this.root.getChild("base"));
        this.cape = this.rig.spine[2].getChild("cape");
        this.tail = this.cape.getChild("tail");
        this.eye = this.rig.skull.getChild("eye");
    }

    /** Primera etapa: solo cinturon, bandolera, carcaj y brazales; el resto es el esqueleto de siempre. */
    void setAccessories(boolean only) {
        this.root.getAllParts().forEach(part -> part.skipDraw = only);
        if (!only) return;
        this.rig.pelvis.skipDraw = this.rig.spine[1].skipDraw = this.rig.spine[2].getChild("quiver").skipDraw = false;
        this.rig.forearm[0].skipDraw = this.rig.forearm[1].skipDraw = false;
    }

    /** Ultima etapa: otra textura y ademas hombreras y rodilleras. */
    void setSteel(boolean steel) {
        this.steel = steel;
        for (int i = 0; i < 2; i++) {
            this.rig.shoulder[i].getChild("steel").visible = this.rig.shin[i].getChild("steel").visible = steel;
        }
    }

    private boolean pauldrons;
    private boolean knees;

    /** Hombreras y rodilleras de netherite que le trajeron. */
    void setGifts(boolean pauldrons, boolean knees, boolean boots) {
        this.pauldrons = pauldrons;
        this.knees = knees;
        for (int i = 0; i < 2; i++) {
            this.rig.shoulder[i].getChild("steel").visible &= !pauldrons;
            this.rig.shin[i].getChild("steel").visible &= !knees;
            this.rig.shin[i].getChild("boots").visible = boots;
        }
    }

    private void gift(ModelPart[] chain, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        pose.pushPose();
        for (ModelPart part : chain) part.translateAndRotate(pose);
        pose.scale(1.14F, 1.14F, 1.14F);
        ModelPart plate = chain[chain.length - 1].getChild("steel");
        plate.visible = true;
        plate.render(pose, buffer, light, overlay, NETHERITE);
        plate.visible = false;
        pose.popPose();
    }

    void pose(SkeletonRig body, float speed, float age, float eye) {
        this.rig.copyFrom(body);
        float lean = body.pelvis.xRot + body.waist.xRot + body.spine[0].xRot + body.spine[1].xRot + body.spine[2].xRot;
        float wave = Mth.sin(age * 0.09F) * 0.04F + Mth.sin(age * 0.6F) * 0.07F * speed;
        // Cuelga recta aunque el cuerpo se incline, y se levanta al correr
        this.cape.xRot = Math.max(-0.3F, 0.08F - lean + 0.55F * speed + wave);
        this.tail.xRot = 0.05F + 0.25F * speed + wave * 1.5F;
        this.eye.visible = eye > 0.0F;
        this.eye.xScale = this.eye.yScale = eye;
    }

    void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        this.root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(this.steel))), light, overlay);
        if (this.pauldrons || this.knees) {
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(true)));
            for (int i = 0; i < 2; i++) {
                if (this.pauldrons) this.gift(this.rig.shoulderChain(i), pose, buffer, light, overlay);
                if (this.knees) this.gift(this.rig.shinChain(i), pose, buffer, light, overlay);
            }
        }
        if (this.eye.visible) {
            this.root.render(pose, Camouflage.raw(buffers).getBuffer(RenderType.eyes(HunterModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }
}
