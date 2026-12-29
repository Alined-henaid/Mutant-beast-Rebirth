package com.mutantrework.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.function.IntUnaryOperator;

/** Formas sueltas. Todas las posiciones son relativas a la camara. */
public final class Shapes {
    private static final int RINGS = 12;
    private static final int SLICES = 24;

    private Shapes() {
    }

    /** Franja que mira a la camara. {@code u} va de 0 en {@code from} a 1 en {@code to}. */
    public static void beam(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, float startWidth, float endWidth, int start, int end) {
        Vec3 side = to.subtract(from).cross(from);
        double length = side.length();
        if (length < 1.0E-4) return;
        Vec3 a = side.scale(startWidth * 0.5 / length);
        Vec3 b = side.scale(endWidth * 0.5 / length);
        corner(pose, buffer, from.subtract(a), 0.0F, 0.0F, start);
        corner(pose, buffer, from.add(a), 0.0F, 1.0F, start);
        corner(pose, buffer, to.add(b), 1.0F, 1.0F, end);
        corner(pose, buffer, to.subtract(b), 1.0F, 0.0F, end);
    }

    /** Rayo quebrado con halo. La misma semilla da el mismo rayo. */
    public static void bolt(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, float width, int rgb, float alpha, long seed) {
        RandomSource random = RandomSource.create(seed);
        Vec3 way = to.subtract(from);
        double jag = Math.min(0.5, way.length() * 0.09);
        int steps = Mth.clamp((int) (way.length() * 2.0), 3, 10);
        Vec3 last = from;
        for (int i = 1; i <= steps; i++) {
            Vec3 next = from.add(way.scale((double) i / steps));
            if (i < steps) next = next.add((random.nextDouble() - 0.5) * 2.0 * jag, (random.nextDouble() - 0.5) * 2.0 * jag, (random.nextDouble() - 0.5) * 2.0 * jag);
            int halo = VfxDraw.color(rgb, alpha * 0.55F);
            int core = VfxDraw.color(VfxDraw.mix(rgb, 0xFFFFFF, 0.75F), alpha);
            beam(pose, buffer, last, next, width * 2.6F, width * 2.6F, halo, halo);
            beam(pose, buffer, last, next, width, width, core, core);
            last = next;
        }
    }

    /** Cuadrado centrado con esos dos semiejes. */
    public static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vec3 x, Vec3 y, int argb) {
        corner(pose, buffer, center.subtract(x).subtract(y), 0.0F, 0.0F, argb);
        corner(pose, buffer, center.subtract(x).add(y), 0.0F, 1.0F, argb);
        corner(pose, buffer, center.add(x).add(y), 1.0F, 1.0F, argb);
        corner(pose, buffer, center.add(x).subtract(y), 1.0F, 0.0F, argb);
    }

    /** Cuadrado perpendicular a {@code normal}, que tiene que ser unitaria. */
    public static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vec3 normal, double radius, int argb) {
        Vec3 side = normal.cross(Math.abs(normal.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
        quad(pose, buffer, center, side.scale(radius), side.cross(normal).scale(radius), argb);
    }

    /** Esfera mas opaca en el borde que se ve que en el centro. */
    public static void sphere(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float radius, int rgb, float inside, float rim) {
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SLICES; j++) {
                sphereCorner(pose, buffer, center, radius, i, j, rgb, inside, rim);
                sphereCorner(pose, buffer, center, radius, i + 1, j, rgb, inside, rim);
                sphereCorner(pose, buffer, center, radius, i + 1, j + 1, rgb, inside, rim);
                sphereCorner(pose, buffer, center, radius, i, j + 1, rgb, inside, rim);
            }
        }
    }

    private static void sphereCorner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float radius, int ring, int slice,
                                     int rgb, float inside, float rim) {
        float tilt = ring * Mth.PI / RINGS;
        float turn = slice * Mth.TWO_PI / SLICES;
        double nx = Mth.sin(tilt) * Mth.cos(turn);
        double ny = Mth.cos(tilt);
        double nz = Mth.sin(tilt) * Mth.sin(turn);
        double x = center.x + nx * radius;
        double y = center.y + ny * radius;
        double z = center.z + nz * radius;
        double facing = Math.abs(nx * x + ny * y + nz * z) / Math.max(1.0E-4, Math.sqrt(x * x + y * y + z * z));
        float edge = (float) (1.0 - facing);
        VfxDraw.vertex(pose, buffer, (float) x, (float) y, (float) z, (float) slice / SLICES, (float) ring / RINGS,
                VfxDraw.color(rgb, inside + (rim - inside) * edge * edge * edge));
    }

    public static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int argb) {
        VfxDraw.vertex(pose, buffer, (float) at.x, (float) at.y, (float) at.z, u, v, argb);
    }

    /** Esfera de malla: solo lineas. Mas visible en el borde. */
    public static void mesh(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float radius, float turn, int rgb, float inside, float rim) {
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SLICES; j++) {
                meshCorner(pose, buffer, center, radius, turn, i, j, 0, 0, rgb, inside, rim);
                meshCorner(pose, buffer, center, radius, turn, i, j, 1, 0, rgb, inside, rim);
                meshCorner(pose, buffer, center, radius, turn, i, j, 1, 1, rgb, inside, rim);
                meshCorner(pose, buffer, center, radius, turn, i, j, 0, 1, rgb, inside, rim);
            }
        }
    }

    private static void meshCorner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float radius, float turn, int ring, int slice,
                                   int u, int v, int rgb, float inside, float rim) {
        float tilt = (ring + u) * Mth.PI / RINGS;
        float around = turn + (slice + v) * Mth.TWO_PI / SLICES;
        Vec3 out = new Vec3(Mth.sin(tilt) * Mth.cos(around), Mth.cos(tilt), Mth.sin(tilt) * Mth.sin(around));
        Vec3 at = center.add(out.scale(radius));
        float edge = (float) (1.0 - Math.abs(out.dot(at)) / Math.max(1.0E-4, at.length()));
        corner(pose, buffer, at, u * 2.0F, v * 2.0F, VfxDraw.color(rgb, inside + (rim - inside) * edge * edge));
    }

    /**
     * Agujero al vacio: ovalo de borde irregular con estrellas que se mueven segun el angulo. {@code x} e {@code y} son sus semiejes.
     */
    public static void hole(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 center, Vec3 x, Vec3 y, float time, float seed, int rgb, float alpha) {
        double wide = x.length();
        double tall = y.length();
        if (wide < 0.01 || tall < 0.01) return;
        Vec3[] edge = new Vec3[SLICES + 1];
        for (int i = 0; i < SLICES; i++) {
            float a = i * Mth.TWO_PI / SLICES;
            double wave = 1.0 + 0.09 * Mth.sin(a * 3.0F + seed + time * 0.12F) + 0.06 * Mth.sin(a * 7.0F - seed * 2.0F - time * 0.2F);
            edge[i] = x.scale(Mth.cos(a) * wave).add(y.scale(Mth.sin(a) * wave));
        }
        edge[SLICES] = edge[0];
        Vec3 right = x.scale(1.0 / wide);
        Vec3 up = y.scale(1.0 / tall);
        VertexConsumer stars = buffers.getBuffer(VfxDraw.STARS);
        int white = VfxDraw.color(0xFFFFFF, alpha);
        for (int i = 0; i < SLICES; i++) {
            star(pose, stars, center, right, up, seed, white);
            star(pose, stars, center.add(edge[i]), right, up, seed, white);
            star(pose, stars, center.add(edge[i + 1]), right, up, seed, white);
            star(pose, stars, center.add(edge[i + 1]), right, up, seed, white);
        }
        VertexConsumer solid = buffers.getBuffer(VfxDraw.SOLID);
        rim(pose, solid, center, edge, 1.0, 1.0 + 0.1 / Math.max(0.35, wide), VfxDraw.color(VfxDraw.mix(rgb, 0xFFFFFF, 0.55F), alpha), VfxDraw.color(rgb, alpha));
        rim(pose, solid, center, edge, 1.0 + 0.1 / Math.max(0.35, wide), 1.0 + 0.3 / Math.max(0.35, wide), VfxDraw.color(rgb, alpha * 0.7F), VfxDraw.color(rgb, 0.0F));
        rim(pose, solid, center, edge, 0.8, 1.0, VfxDraw.color(rgb, 0.0F), VfxDraw.color(rgb, alpha * 0.6F));
    }

    private static void rim(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vec3[] edge, double from, double to, int near, int far) {
        for (int i = 0; i < SLICES; i++) {
            corner(pose, buffer, center.add(edge[i].scale(from)), 0.5F, 0.5F, near);
            corner(pose, buffer, center.add(edge[i].scale(to)), 0.5F, 0.5F, far);
            corner(pose, buffer, center.add(edge[i + 1].scale(to)), 0.5F, 0.5F, far);
            corner(pose, buffer, center.add(edge[i + 1].scale(from)), 0.5F, 0.5F, near);
        }
    }

    private static void star(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 right, Vec3 up, float seed, int argb) {
        double length = Math.max(1.0E-4, at.length());
        corner(pose, buffer, at, (float) (at.dot(right) / length * 1.3 + seed), (float) (at.dot(up) / length * 1.3), argb);
    }

    private static final float[] SHADES = {0.45F, 1.0F, 0.72F, 0.72F, 0.58F, 0.58F};

    /** Caja centrada con esos tres semiejes. Cada cara toma un tono entre los dos colores. */
    public static void box(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 x, Vec3 y, Vec3 z, int dark, int bright, float alpha) {
        Vec3[] out = {y.scale(-1.0), y, z, z.scale(-1.0), x, x.scale(-1.0)};
        for (int i = 0; i < 6; i++) {
            Vec3 u = i < 4 ? x : y;
            Vec3 v = i < 2 ? z : i < 4 ? y : z;
            quad(pose, buffer, at.add(out[i]), u, v, VfxDraw.color(VfxDraw.mix(dark, bright, SHADES[i]), alpha));
        }
    }

    /** Aro plano de esos radios. {@code shade}: color de cada trozo segun su angulo; 0 lo salta. */
    public static void band(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vec3 x, Vec3 y, double inner, double outer, int steps, IntUnaryOperator shade) {
        for (int i = 0; i < steps; i++) {
            int argb = shade.applyAsInt(i);
            if (argb >>> 24 < 4) continue;
            float a = i * Mth.TWO_PI / steps;
            float b = (i + 1) * Mth.TWO_PI / steps;
            Vec3 from = x.scale(Mth.cos(a)).add(y.scale(Mth.sin(a)));
            Vec3 to = x.scale(Mth.cos(b)).add(y.scale(Mth.sin(b)));
            corner(pose, buffer, center.add(from.scale(inner)), 0.0F, 0.0F, argb);
            corner(pose, buffer, center.add(from.scale(outer)), 0.0F, 1.0F, argb);
            corner(pose, buffer, center.add(to.scale(outer)), 1.0F, 1.0F, argb);
            corner(pose, buffer, center.add(to.scale(inner)), 1.0F, 0.0F, argb);
        }
    }
}
