package com.mutantrework.client.skeleton;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Cable de acero entre dos puntos, con el mismo RenderType que las correas. */
final class Cable {
    private Cable() {
    }

    /** @param links tramos claros y oscuros alternos  @param sag cuanto cuelga el centro */
    static void draw(PoseStack pose, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, float sag, int links, int light) {
        Vec3 way = to.subtract(from);
        if (way.lengthSqr() < 1.0E-4) return;
        Vec3 side = way.cross(Math.abs(way.normalize().y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = side.cross(way).normalize();
        for (Vec3 across : new Vec3[]{side.scale(width * 0.5), up.scale(width * 0.5)}) {
            VertexConsumer buffer = buffers.getBuffer(RenderType.leash());
            for (int i = 0; i <= links; i++) {
                float t = (float) i / links;
                Vec3 at = from.add(way.scale(t)).subtract(0.0, sag * Mth.sin(t * Mth.PI), 0.0);
                float shade = i % 2 == 0 ? 0.42F : 0.24F;
                buffer.addVertex(pose.last(), (float) (at.x - across.x), (float) (at.y - across.y), (float) (at.z - across.z))
                        .setColor(shade, shade, shade * 1.08F, 1.0F).setLight(light);
                buffer.addVertex(pose.last(), (float) (at.x + across.x), (float) (at.y + across.y), (float) (at.z + across.z))
                        .setColor(shade, shade, shade * 1.08F, 1.0F).setLight(light);
            }
        }
    }
}
