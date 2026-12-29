package com.mutantrework.client.zombie;

import com.mutantrework.stage.Stage;
import com.mutantrework.entity.ArmorBearer;
import com.mutantrework.zombie.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;

/** Zombie que sale del suelo con una pieza sostenida sobre la cabeza. */
public class BearerRenderer extends MobRenderer<ArmorBearer, BearerRenderer.Model> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");

    public BearerRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        this.addLayer(new Load(this, context.getModelSet()));
    }

    @Override
    public Vec3 getRenderOffset(ArmorBearer bearer, float partialTick) {
        float left = 1.0F - Mth.clamp((bearer.tickCount + partialTick) / ArmorBearer.RISE_TICKS, 0.0F, 1.0F);
        return new Vec3(0.0, -3.2 * left * left, 0.0);
    }

    @Override
    public ResourceLocation getTextureLocation(ArmorBearer bearer) {
        return TEXTURE;
    }

    static final class Model extends ZombieModel<ArmorBearer> {
        Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(ArmorBearer bearer, float limbSwing, float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            super.setupAnim(bearer, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            float sway = Mth.sin(limbSwing * 0.66F) * limbSwingAmount * 0.12F;
            this.rightArm.xRot = this.leftArm.xRot = -Mth.PI + sway;
            this.rightArm.yRot = this.leftArm.yRot = 0.0F;
            this.rightArm.zRot = -0.12F;
            this.leftArm.zRot = 0.12F;
        }
    }

    private static final class Load extends RenderLayer<ArmorBearer, Model> {
        private static final float SCALE = 0.75F;
        private final Map<Gear, ZombieGearModel> models = new EnumMap<>(Gear.class);

        Load(RenderLayerParent<ArmorBearer, Model> parent, EntityModelSet models) {
            super(parent);
            for (Gear gear : Gear.values()) this.models.put(gear, new ZombieGearModel(models, gear));
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, ArmorBearer bearer, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            Gear gear = bearer.piece();
            ZombieGearModel model = this.models.get(gear);
            Stage stage = bearer.stage();
            model.setStage(stage);
            pose.pushPose();
            // Las manos levantadas quedan 10 unidades por encima de los hombros
            pose.translate(0.0F, -10.5F / 16.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotation(Mth.sin(limbSwing * 0.66F) * limbSwingAmount * 0.08F));
            pose.scale(SCALE, SCALE, SCALE);
            for (int pass = 0; pass < 2; pass++) {
                boolean glow = pass == 1;
                if (glow && ZombieGearModel.glow(stage) == null) break;
                RenderType type = glow ? RenderType.eyes(ZombieGearModel.glow(stage)) : RenderType.entityCutoutNoCull(ZombieGearModel.texture(stage));
                pose.pushPose();
                if (gear == Gear.AXE) {
                    // Atravesada sobre la cabeza, con el filo hacia atras
                    pose.mulPose(Axis.YP.rotationDegrees(90.0F));
                    pose.mulPose(Axis.ZP.rotationDegrees(90.0F));
                    pose.translate(0.0F, -14.0F / 16.0F, 12.0F / 16.0F);
                    model.renderAxe(pose, buffers.getBuffer(type), glow ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY, -1);
                } else {
                    // Apoya el borde de abajo de la pieza en las manos
                    float bottom = switch (gear) {
                        case HELMET -> -12.0F;
                        case CHEST -> 10.0F;
                        case LEGS -> 22.0F;
                        default -> 26.0F;
                    };
                    float center = gear == Gear.HELMET ? 2.0F : 6.0F;
                    pose.translate(0.0F, -bottom / 16.0F, -center / 16.0F);
                    model.render(pose, buffers.getBuffer(type), glow ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY, -1);
                }
                pose.popPose();
            }
            pose.popPose();
        }
    }
}
