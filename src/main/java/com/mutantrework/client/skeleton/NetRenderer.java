package com.mutantrework.client.skeleton;

import com.mutantrework.MutantRework;
import com.mutantrework.entity.NetTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Red tensada sobre el jugador y sujeta al suelo o a la pared. Se sacude mas cuanto menos le falta para romperse. */
public class NetRenderer extends EntityRenderer<NetTrap> {
    private static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/hunter_net.png");

    public NetRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(NetTrap net, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        Entity victim = net.victim();
        float height = victim == null ? 1.8F : victim.getBbHeight();
        float age = net.tickCount + partialTick;
        float open = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float shake = 0.02F + 0.06F * net.progress();
        pose.pushPose();
        if (victim != null) {
            Vec3 offset = victim.getPosition(partialTick).subtract(net.getPosition(partialTick));
            pose.translate(offset.x, offset.y, offset.z);
        }
        Direction face = net.face();
        boolean ground = face == Direction.UP;
        float depth;
        float baseX;
        float baseZ;
        float topX;
        float topZ;
        if (ground) {
            depth = height + 0.12F;
            baseX = baseZ = 0.45F + 0.6F * open;
            topX = topZ = 0.4F;
        } else {
            // La base es la pared, que tiene justo detras
            pose.translate(-face.getStepX() * 0.3F, height * 0.5F, -face.getStepZ() * 0.3F);
            pose.mulPose(face.getRotation());
            depth = 0.72F;
            baseX = 0.45F + 0.5F * open;
            baseZ = height * 0.5F + 0.45F * open;
            topX = 0.42F;
            topZ = height * 0.5F + 0.05F;
        }
        float swayX = Mth.sin(age * 1.7F) * shake;
        float swayZ = Mth.cos(age * 2.1F) * shake;
        Vec3[] base = {new Vec3(-baseX, 0.02, -baseZ), new Vec3(baseX, 0.02, -baseZ), new Vec3(baseX, 0.02, baseZ), new Vec3(-baseX, 0.02, baseZ)};
        Vec3[] top = {new Vec3(-topX + swayX, depth, -topZ + swayZ), new Vec3(topX + swayX, depth, -topZ + swayZ),
                new Vec3(topX + swayX, depth, topZ + swayZ), new Vec3(-topX + swayX, depth, topZ + swayZ)};
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose last = pose.last();
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            quad(last, buffer, light, base[i], base[next], top[next], top[i]);
        }
        quad(last, buffer, light, top[0], top[1], top[2], top[3]);
        pose.popPose();
        super.render(net, yaw, partialTick, pose, buffers, light);
    }

    /** La malla mantiene su tamano: las coordenadas salen de la longitud de los lados. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        float low = (float) a.distanceTo(b);
        float high = (float) d.distanceTo(c);
        float tall = (float) a.distanceTo(d);
        Vec3 normal = b.subtract(a).cross(d.subtract(a));
        normal = normal.lengthSqr() > 1.0E-4 ? normal.normalize() : new Vec3(0.0, 1.0, 0.0);
        vertex(pose, buffer, light, a, normal, -low * 0.5F, tall);
        vertex(pose, buffer, light, b, normal, low * 0.5F, tall);
        vertex(pose, buffer, light, c, normal, high * 0.5F, 0.0F);
        vertex(pose, buffer, light, d, normal, -high * 0.5F, 0.0F);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, Vec3 at, Vec3 normal, float u, float v) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    @Override
    public ResourceLocation getTextureLocation(NetTrap net) {
        return TEXTURE;
    }
}
