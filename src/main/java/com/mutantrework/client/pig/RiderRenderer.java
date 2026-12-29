package com.mutantrework.client.pig;

import com.mutantrework.entity.PigHunter;
import com.mutantrework.pig.RiderRole;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class RiderRenderer extends MobRenderer<PigHunter, RiderModel> {
    public RiderRenderer(EntityRendererProvider.Context context) {
        super(context, new RiderModel(context.bakeLayer(PigModels.RIDER.layer)), 0.4F);
        this.addLayer(new Gear(this, context.bakeLayer(PigModels.CROSSBOW.layer).getChild("crossbow")));
    }

    @Override
    public ResourceLocation getTextureLocation(PigHunter rider) {
        return PigModels.TEXTURE;
    }

    /** Ballesta en la mano y luces del visor, la radio y la mira. */
    private static final class Gear extends RenderLayer<PigHunter, RiderModel> {
        private final ModelPart crossbow;

        Gear(RenderLayerParent<PigHunter, RiderModel> parent, ModelPart crossbow) {
            super(parent);
            this.crossbow = crossbow;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, PigHunter rider, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (rider.isInvisible()) return;
            RiderRole role = rider.role();
            this.crossbow.getChild("scope").visible = role == RiderRole.SHOOTER;
            this.crossbow.getChild("sight").visible = role != RiderRole.SHOOTER;
            this.crossbow.getChild("lance").visible = role == RiderRole.LANCER;
            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(rider.hurtTime > 0 || rider.deathTime > 0));
            pose.pushPose();
            this.getParentModel().toHand(pose);
            this.crossbow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PigModels.TEXTURE)), light, overlay);
            this.crossbow.render(pose, buffers.getBuffer(RenderType.eyes(PigModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            this.getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(PigModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
