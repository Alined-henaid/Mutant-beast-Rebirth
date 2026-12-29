package com.mutantrework.client.zombie;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.zombie.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;

/** Hacha en vuelo: gira sobre si misma en la direccion en la que avanza. De bumeran la siguen copias que se desvanecen. */
public class AxeRenderer extends EntityRenderer<ThrownAxe> {
    private static final float SCALE = 1.3F;
    /** Grados por tick. */
    private static final float TURN = 48.0F;

    private final ZombieGearModel model;

    public AxeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new ZombieGearModel(context.getModelSet(), Gear.AXE);
    }

    @Override
    public void render(ThrownAxe axe, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int look = axe.look();
        this.model.setLook(look);
        ResourceLocation hot = ZombieGearModel.glow(look);
        float turn = (axe.tickCount + partialTick) * TURN;
        this.draw(axe, pose, partialTick, turn, buffers.getBuffer(RenderType.entityCutoutNoCull(this.getTextureLocation(axe))), light, -1);
        if (hot != null) this.draw(axe, pose, partialTick, turn, buffers.getBuffer(RenderType.eyes(hot)), LightTexture.FULL_BRIGHT, -1);
        if (!ShaderCompat.isShadowPass()) {
            Vec3 here = axe.getPosition(partialTick);
            for (int i = 1; i <= ThrownAxe.COPIES; i++) {
                Vec3 echo = axe.echo(i, partialTick);
                if (echo == null) break;
                float alpha = 0.62F - 0.13F * i;
                float before = turn - i * ThrownAxe.GAP * TURN;
                pose.pushPose();
                pose.translate(echo.x - here.x, echo.y - here.y, echo.z - here.z);
                this.draw(axe, pose, partialTick, before, buffers.getBuffer(RenderType.entityTranslucent(this.getTextureLocation(axe))), light,
                        FastColor.ARGB32.colorFromFloat(alpha, 1.0F, 1.0F, 1.0F));
                // El brillo se suma a lo que hay detras: se apaga con el color, no con la opacidad
                if (hot != null) this.draw(axe, pose, partialTick, before, buffers.getBuffer(RenderType.eyes(hot)), LightTexture.FULL_BRIGHT,
                        FastColor.ARGB32.colorFromFloat(1.0F, alpha, alpha, alpha));
                pose.popPose();
            }
        }
        super.render(axe, yaw, partialTick, pose, buffers, light);
    }

    private void draw(ThrownAxe axe, PoseStack pose, float partialTick, float turn, VertexConsumer buffer, int light, int color) {
        pose.pushPose();
        pose.translate(0.0F, 0.6F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(axe.getViewYRot(partialTick)));
        pose.mulPose(Axis.XP.rotationDegrees(turn));
        // Los modelos de entidad tienen la y hacia abajo y el frente en -z
        pose.scale(-SCALE, -SCALE, SCALE);
        // El origen del hacha es el puno: la centra en el punto de equilibrio, cerca de la cabeza
        pose.translate(0.0F, -14.0F / 16.0F, 18.0F / 16.0F);
        this.model.renderAxe(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownAxe axe) {
        return ZombieGearModel.texture(axe.look());
    }
}
