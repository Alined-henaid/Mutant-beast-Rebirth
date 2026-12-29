package com.mutantrework.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Cristal de hielo: prisma de cinco caras acabado en punta. */
public final class IceShapes {
    private static final int SIDES = 5;
    private static final float[] SHADES = {0.95F, 0.6F, 0.3F, 0.5F, 0.8F};

    private IceShapes() {
    }

    public interface Painter {
        void paint(VertexConsumer buffer, float alpha);
    }

    /** Dos pasadas: el cuerpo y encima un brillo suave. Con shaders la luz calida deja gris el hielo que no brilla. */
    public static void frost(MultiBufferSource buffers, Painter painter) {
        painter.paint(buffers.getBuffer(VfxDraw.SHADOW), 1.0F);
        if (!ShaderCompat.isShadowPass()) painter.paint(buffers.getBuffer(VfxDraw.SOLID), 0.4F);
    }

    /** @param base centro del pie; {@code dir} unitario hacia la punta; {@code width}: radio */
    public static void crystal(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, Vec3 dir, double length, double width, float turn, int rgb, float alpha) {
        if (length < 0.02) return;
        Vec3 side = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 over = side.cross(dir);
        Vec3 tip = base.add(dir.scale(length));
        Vec3 neck = base.add(dir.scale(length * 0.6));
        int dark = VfxDraw.mix(rgb, 0x1C4F80, 0.7F);
        for (int i = 0; i < SIDES; i++) {
            Vec3 a = around(side, over, turn + i * Mth.TWO_PI / SIDES).scale(width);
            Vec3 b = around(side, over, turn + (i + 1) * Mth.TWO_PI / SIDES).scale(width);
            int low = VfxDraw.color(VfxDraw.mix(dark, rgb, SHADES[i]), alpha * 0.8F);
            int high = VfxDraw.color(VfxDraw.mix(rgb, 0xFFFFFF, SHADES[i]), alpha);
            Shapes.corner(pose, buffer, base.add(a), 0.0F, 0.0F, low);
            Shapes.corner(pose, buffer, base.add(b), 1.0F, 0.0F, low);
            Shapes.corner(pose, buffer, neck.add(b.scale(0.7)), 1.0F, 1.0F, high);
            Shapes.corner(pose, buffer, neck.add(a.scale(0.7)), 0.0F, 1.0F, high);
            Shapes.corner(pose, buffer, neck.add(a.scale(0.7)), 0.0F, 0.0F, high);
            Shapes.corner(pose, buffer, neck.add(b.scale(0.7)), 1.0F, 0.0F, high);
            Shapes.corner(pose, buffer, tip, 1.0F, 1.0F, high);
            Shapes.corner(pose, buffer, tip, 0.0F, 1.0F, high);
        }
    }

    private static Vec3 around(Vec3 side, Vec3 over, float angle) {
        return side.scale(Mth.cos(angle)).add(over.scale(Mth.sin(angle)));
    }
}
