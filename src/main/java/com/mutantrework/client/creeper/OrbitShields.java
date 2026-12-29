package com.mutantrework.client.creeper;

import com.mutantrework.MutantRework;
import com.mutantrework.creeper.CreeperAction;
import com.mutantrework.creeper.Orbit;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Escudos con cara de creeper. El grosor sale de repetir la silueta, como hace el juego con los objetos. */
public final class OrbitShields {
    private static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/creeper_shield.png");
    private static final ResourceLocation GLOW = MutantRework.id("textures/entity/creeper_shield_glow.png");
    private static final float HALF = 0.68F;
    private static final float THICK = 0.055F;
    private static final int SLICES = 6;
    /** Escala del modelo en el renderer del original. */
    private static final float BODY_SCALE = 1.2F;

    private OrbitShields() {
    }

    /** @param pose la del modelo del creeper, que mira hacia donde mira su cuerpo */
    static void render(PoseStack pose, MultiBufferSource buffers, int light, MutantCreeper mob, float partialTick) {
        ReworkedCreeper creeper = ReworkedCreeper.of(mob);
        int count = creeper.mutantrework$shields();
        if (count <= 0) return;
        // Salen del pecho al plantarse
        float grown = creeper.mutantrework$action() == CreeperAction.GUNS
                ? Mth.clamp((creeper.mutantrework$actionTick() + partialTick - 2.0F) / 12.0F, 0.0F, 1.0F) : 1.0F;
        grown = 1.0F - (1.0F - grown) * (1.0F - grown);
        if (grown <= 0.0F) return;
        double time = mob.level().getGameTime() + (double) partialTick;
        pose.pushPose();
        // Vuelve a los ejes del mundo, con el origen en sus pies
        pose.translate(0.0F, 1.501F, 0.0F);
        pose.scale(-1.0F / BODY_SCALE, -1.0F / BODY_SCALE, 1.0F / BODY_SCALE);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot) - 180.0F));
        for (int i = 0; i < count; i++) {
            double angle = Orbit.angle(time, i);
            double radius = Orbit.RADIUS * grown;
            pose.pushPose();
            pose.translate(Math.cos(angle) * radius, Orbit.HEIGHT + 0.1 * Math.sin(time * 0.12 + i * 1.7), Math.sin(angle) * radius);
            pose.mulPose(Axis.YP.rotation((float) (Math.PI * 0.5 - angle)));
            pose.scale(grown, grown, grown);
            draw(pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Un escudo centrado en el origen, con la cara hacia +z. */
    public static void draw(PoseStack pose, MultiBufferSource buffers, int light) {
        PoseStack.Pose last = pose.last();
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int i = 0; i <= SLICES; i++) {
            face(last, solid, Mth.lerp((float) i / SLICES, -THICK, THICK), i == SLICES, light, i == SLICES ? 1.0F : -1.0F);
        }
        VertexConsumer glow = buffers.getBuffer(RenderType.eyes(GLOW));
        face(last, glow, THICK + 0.003F, true, LightTexture.FULL_BRIGHT, 1.0F);
        face(last, glow, -THICK - 0.003F, false, LightTexture.FULL_BRIGHT, -1.0F);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float z, boolean front, int light, float normal) {
        float u = front ? 0.0F : 0.5F;
        corner(pose, buffer, -HALF, -HALF, z, u, 1.0F, light, normal);
        corner(pose, buffer, HALF, -HALF, z, u + 0.5F, 1.0F, light, normal);
        corner(pose, buffer, HALF, HALF, z, u + 0.5F, 0.0F, light, normal);
        corner(pose, buffer, -HALF, HALF, z, u, 0.0F, light, normal);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float normal) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, 0.0F, 0.0F, normal);
    }
}
