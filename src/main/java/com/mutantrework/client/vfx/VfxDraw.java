package com.mutantrework.client.vfx;

import com.mutantrework.MutantRework;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Utilidades de dibujo. Solo RenderType vanilla, para que Iris y los shaders los reconozcan. */
public final class VfxDraw {
    public static final RenderType RING = texture("ring");
    public static final RenderType WARNING = texture("warning");
    public static final RenderType LANE = texture("lane");
    public static final RenderType CRACK = texture("crack");
    public static final RenderType TRAIL = texture("trail");
    public static final RenderType FISSURE = texture("fissure");
    public static final RenderType SLASH = texture("slash");
    public static final RenderType HEX = texture("hex");
    public static final RenderType MARK = texture("mark");
    public static final RenderType CIRCUIT = texture("circuit");
    public static final RenderType CROSSHAIR = texture("crosshair");
    public static final RenderType SCORCH = texture("scorch");
    public static final RenderType SPLAT = texture("splat");
    public static final RenderType CROSS = texture("cross");
    /** Luz redonda y suave. */
    public static final RenderType HALO = texture("halo");
    /** Con sus propios colores: se dibujan en blanco. */
    public static final RenderType STARS = RenderType.entityCutoutNoCull(MutantRework.id("textures/vfx/stars.png"));
    public static final RenderType VOID_CRACK = RenderType.entityTranslucent(MutantRework.id("textures/vfx/void_crack.png"));
    /** Una celda de malla por unidad de uv. */
    public static final RenderType MESH = texture("mesh");
    /** Blanca entera. */
    public static final RenderType SOLID = texture("solid");
    /** Opaca en el centro de v y transparente en los bordes. */
    public static final RenderType BEAM = texture("beam");
    /** Colores oscuros, opaco. Con shaders lo emisivo suma luz: ahi el negro seria invisible y lo claro, blanco. */
    public static final RenderType DARK = RenderType.entityCutoutNoCull(MutantRework.id("textures/vfx/solid.png"));
    /** Igual, pero deja ver a traves. */
    public static final RenderType SHADOW = RenderType.entityTranslucent(MutantRework.id("textures/vfx/solid.png"));
    /** Se ve a traves de las paredes. */
    public static final RenderType SEE_THROUGH = RenderType.textSeeThrough(MutantRework.id("textures/vfx/solid.png"));

    private VfxDraw() {
    }

    private static RenderType texture(String name) {
        return RenderType.entityTranslucentEmissive(MutantRework.id("textures/vfx/" + name + ".png"));
    }

    public static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int argb) {
        buffer.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    public static int color(int rgb, float alpha) {
        return Mth.clamp((int) (alpha * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    public static int mix(int from, int to, float amount) {
        float t = Mth.clamp(amount, 0.0F, 1.0F);
        int r = (int) Mth.lerp(t, from >> 16 & 255, to >> 16 & 255);
        int g = (int) Mth.lerp(t, from >> 8 & 255, to >> 8 & 255);
        int b = (int) Mth.lerp(t, from & 255, to & 255);
        return r << 16 | g << 8 | b;
    }
}
