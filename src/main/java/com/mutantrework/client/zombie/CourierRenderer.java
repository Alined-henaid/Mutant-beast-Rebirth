package com.mutantrework.client.zombie;

import com.mutantrework.client.skeleton.GiftModel;
import com.mutantrework.entity.Courier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Zombie mensajero con la mejora sobre la cabeza. */
public class CourierRenderer extends MobRenderer<Courier, CourierRenderer.Model> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");

    public CourierRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        this.addLayer(new Load(this, context.getModelSet()));
    }

    @Override
    public Vec3 getRenderOffset(Courier courier, float partialTick) {
        float left = 1.0F - Mth.clamp((courier.tickCount + partialTick) / Courier.RISE_TICKS, 0.0F, 1.0F);
        return new Vec3(0.0, -3.2 * left * left, 0.0);
    }

    @Override
    public ResourceLocation getTextureLocation(Courier courier) {
        return TEXTURE;
    }

    static final class Model extends ZombieModel<Courier> {
        Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(Courier courier, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(courier, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            this.rightArm.xRot = this.leftArm.xRot = -Mth.PI + Mth.sin(limbSwing * 0.66F) * limbSwingAmount * 0.12F;
            this.rightArm.yRot = this.leftArm.yRot = 0.0F;
            this.rightArm.zRot = -0.12F;
            this.leftArm.zRot = 0.12F;
        }
    }

    private static final class Load extends RenderLayer<Courier, Model> {
        private final GiftModel gifts;

        Load(RenderLayerParent<Courier, Model> parent, EntityModelSet models) {
            super(parent);
            this.gifts = new GiftModel(models);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Courier courier, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            pose.pushPose();
            pose.translate(0.0F, -10.5F / 16.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotation(Mth.sin(limbSwing * 0.66F) * limbSwingAmount * 0.08F));
            this.gifts.render(courier.cargo(), pose, buffers, light);
            pose.popPose();
        }
    }
}
