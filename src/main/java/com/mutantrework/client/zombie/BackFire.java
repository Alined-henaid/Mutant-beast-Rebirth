package com.mutantrework.client.zombie;

import com.mutantrework.MutantRework;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Llamaradas moradas que salen de la espalda de la armadura del End. */
final class BackFire {
    private static final ResourceLocation FLAME = MutantRework.id("textures/entity/zombie_flame.png");
    private static final int FRAMES = 8;
    /** Boca de cada llama en pixeles del pecho (x, y, z), alto y cuanto se abre hacia su lado. */
    private static final float[][] MOUTHS = {
            {0.0F, -9.0F, 11.0F, 3.4F, 0.0F},
            {-7.5F, -8.0F, 11.0F, 2.8F, -0.6F}, {7.5F, -8.0F, 11.0F, 2.8F, 0.6F},
            {-4.5F, -3.0F, 11.0F, 1.9F, -0.4F}, {4.5F, -3.0F, 11.0F, 1.9F, 0.4F}};

    private BackFire() {
    }

    /** Cada llama mira a la camara, sube, y se tumba hacia atras cuando el zombie avanza. */
    static void draw(PoseStack pose, MultiBufferSource buffers, MutantZombie zombie, ZombieRig body, float age) {
        pose.pushPose();
        body.pelvis().translateAndRotate(pose);
        body.waist().translateAndRotate(pose);
        body.chest().translateAndRotate(pose);
        Vector3f back = pose.last().pose().transformDirection(new Vector3f(0.0F, 0.0F, 1.0F));
        back.y = 0.0F;
        if (back.lengthSquared() > 1.0E-4F) back.normalize();
        Vector3f side = pose.last().pose().transformDirection(new Vector3f(1.0F, 0.0F, 0.0F));
        if (side.lengthSquared() > 1.0E-4F) side.normalize();
        Vec3 motion = zombie.getDeltaMovement();
        Vector3f view = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation().transform(new Vector3f(0.0F, 0.0F, 1.0F));
        PoseStack.Pose flat = new PoseStack().last();
        VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(FLAME));
        for (int i = 0; i < MOUTHS.length; i++) {
            float[] mouth = MOUTHS[i];
            Vector3f at = pose.last().pose().transformPosition(new Vector3f(mouth[0] / 16.0F, mouth[1] / 16.0F, mouth[2] / 16.0F));
            float height = mouth[3] * (0.94F + 0.1F * Mth.sin(age * 0.45F + i * 1.7F));
            Vector3f up = new Vector3f(0.0F, height, 0.0F).add(new Vector3f(back).mul(height * 0.35F)).add(new Vector3f(side).mul(mouth[4]))
                    .sub((float) motion.x * 2.0F, 0.0F, (float) motion.z * 2.0F);
            // De ancho, siempre de cara: perpendicular a la llama y a la mirada
            Vector3f wide = new Vector3f(up).cross(view);
            if (wide.lengthSquared() < 1.0E-4F) continue;
            wide.normalize(height * 0.33F);
            // Cada una va en otro cuadro, para que no ardan a la vez
            float u = (float) Math.floorMod(Mth.floor(age * 0.6F) + i * 3, FRAMES) / FRAMES;
            Vector3f base = new Vector3f(at).sub(new Vector3f(up).mul(0.08F));
            corner(flat, buffer, base, wide, -1.0F, u, 1.0F);
            corner(flat, buffer, base, wide, 1.0F, u + 1.0F / FRAMES, 1.0F);
            base.add(up);
            corner(flat, buffer, base, wide, 1.0F, u + 1.0F / FRAMES, 0.0F);
            corner(flat, buffer, base, wide, -1.0F, u, 0.0F);
        }
        pose.popPose();
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, Vector3f wide, float side, float u, float v) {
        buffer.addVertex(pose, at.x + wide.x * side, at.y + wide.y * side, at.z + wide.z * side).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
