package com.mutantrework.client.enderman;

import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Pantalla del Enderman mutante: tunel del secuestro, rugido y silencio. Sin sombreadores ni destellos de pantalla completa. */
public final class EndermanOverlay {
    private static final int CLOSE = 20;
    private static final int[] SPLIT = {0xFF3048, 0x30FF70, 0x3870FF};

    private static float tunnelStart = -1.0F;
    private static int tunnelTicks;

    private EndermanOverlay() {
    }

    /** Tunel de estrellas durante esos ticks. */
    public static void tunnel(int duration) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        tunnelStart = minecraft.player.tickCount;
        tunnelTicks = duration;
    }

    public static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        float time = minecraft.player.tickCount + partialTick;
        float silence = Mth.lerp(partialTick, EndermanSenses.silenceO, EndermanSenses.silence);
        int roar = EndermanSenses.roarTick();
        float power = EndermanSenses.roarPower();
        boolean tunnel = tunnelStart >= 0.0F && time >= tunnelStart && time - tunnelStart < tunnelTicks;
        if (silence < 0.01F && EndermanSenses.jump == 0 && (roar < 0 || power <= 0.0F) && !tunnel) return;
        graphics.drawManaged(() -> {
            if (silence > 0.01F) edges(graphics, 0x6A6A70, 0.45F * silence, 0.3F);
            if (EndermanSenses.jump > 0) slices(graphics, (int) time, 7, 0.22F);
            if (roar >= 0 && power > 0.0F) roar(graphics, roar + partialTick, power);
            if (tunnel) tunnel(graphics, (time - tunnelStart) / tunnelTicks);
        });
    }

    /** Borde de color que se desvanece hacia el centro. */
    public static void edges(GuiGraphics graphics, int rgb, float alpha, float part) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int depth = (int) (height * part);
        int edge = VfxDraw.color(rgb, alpha);
        graphics.fillGradient(0, 0, width, depth, edge, rgb & 0xFFFFFF);
        graphics.fillGradient(0, height - depth, width, height, rgb & 0xFFFFFF, edge);
        int strips = 12;
        for (int i = 0; i < strips; i++) {
            int from = depth * i / strips;
            int to = depth * (i + 1) / strips;
            int color = VfxDraw.color(rgb, alpha * (1.0F - (i + 0.5F) / strips));
            graphics.fill(from, 0, to, height, color);
            graphics.fill(width - to, 0, width - from, height, color);
        }
    }

    /** Franjas corridas en rojo, verde y azul, pegadas a los lados. */
    private static void slices(GuiGraphics graphics, int seed, int count, float alpha) {
        RandomSource random = RandomSource.create(seed * 7919L);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (int i = 0; i < count; i++) {
            int y = random.nextInt(height);
            int tall = 1 + random.nextInt(4);
            int wide = (int) (width * (0.06F + random.nextFloat() * 0.16F));
            int x = random.nextBoolean() ? 0 : width - wide;
            for (int c = 0; c < 3; c++) graphics.fill(x + (c - 1) * 3, y + c, x + wide + (c - 1) * 3, y + c + tall, VfxDraw.color(SPLIT[c], alpha));
        }
    }

    private static void roar(GuiGraphics graphics, float t, float power) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // Al coger aire la luz baja un poco
        if (t < EndermanAction.ROAR_SCREAM) {
            edges(graphics, 0x08000E, 0.55F * power * Mth.clamp(t / 16.0F, 0.0F, 1.0F), 0.35F);
            return;
        }
        float closing = Mth.clamp((t - EndermanAction.ROAR_END) / CLOSE, 0.0F, 1.0F);
        float scream = t - EndermanAction.ROAR_SCREAM;
        if (closing < 1.0F && power >= 1.0F) cracks(graphics, Math.min(3, 1 + (int) (scream / EndermanAction.ROAR_WAVE)), closing);
        if (closing > 0.0F) return;

        float wave = 1.0F - Mth.clamp(scream % EndermanAction.ROAR_WAVE / 12.0F, 0.0F, 1.0F);
        edges(graphics, 0x5A0A90, (0.5F + 0.25F * wave) * power, 0.2F + 0.08F * wave);
        if (VfxConfig.FLASHES.get()) {
            int step = (int) (t / 2.0F);
            slices(graphics, step, (int) (6 * power) + (int) (5 * wave), 0.2F * power);
            grain(graphics, step, (int) (70 * power));
        }
        // Flechas que giran: los controles estan al reves
        float beat = 0.7F + 0.3F * Mth.sin(t * 0.3F);
        int color = VfxDraw.color(Vfx.VOID, beat);
        float inset = height * 0.09F;
        arrow(graphics, width * 0.5F, inset, t * 6.0F, color);
        arrow(graphics, width * 0.5F - height * 0.45F, height - inset * 2.6F, t * 6.0F, color);
        arrow(graphics, width * 0.5F + height * 0.45F, height - inset * 2.6F, t * 6.0F, color);
        arrow(graphics, inset, height * 0.5F, t * 6.0F, color);
        arrow(graphics, width - inset, height * 0.5F, t * 6.0F, color);
    }

    /** Estatica fina. El centro queda limpio para poder moverse. */
    private static void grain(GuiGraphics graphics, int seed, int count) {
        RandomSource random = RandomSource.create(seed * 104729L);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (int i = 0; i < count; i++) {
            float x = random.nextFloat() * 2.0F - 1.0F;
            float y = random.nextFloat() * 2.0F - 1.0F;
            if (Math.max(Math.abs(x), Math.abs(y)) < 0.62F) continue;
            int px = (int) ((x + 1.0F) * 0.5F * width);
            int py = (int) ((y + 1.0F) * 0.5F * height);
            int shade = random.nextInt(3) == 0 ? Vfx.VOID : 0xC8C8D0;
            graphics.fill(px, py, px + 1 + random.nextInt(3), py + 1, VfxDraw.color(shade, 0.35F));
        }
    }

    /** Dos puntas opuestas girando alrededor de un centro. */
    private static void arrow(GuiGraphics graphics, float x, float y, float degrees, int color) {
        PoseStack pose = graphics.pose();
        for (int half = 0; half < 2; half++) {
            pose.pushPose();
            pose.translate(x, y, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(degrees + half * 180.0F));
            for (int i = 0; i < 5; i++) {
                pose.pushPose();
                pose.mulPose(Axis.ZP.rotationDegrees(i * 26.0F));
                graphics.fill(-2, -9, 3, -7, color);
                pose.popPose();
            }
            pose.mulPose(Axis.ZP.rotationDegrees(5 * 26.0F - 4.0F));
            for (int i = 0; i < 4; i++) graphics.fill(-1 + i, -8 - (4 - i), i, -8 + (4 - i), color);
            pose.popPose();
        }
    }

    /** Grietas de vidrio que entran desde el borde. Al cerrarse el rugido caen. */
    private static void cracks(GuiGraphics graphics, int waves, float closing) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        RandomSource random = RandomSource.create(4177L);
        PoseStack pose = graphics.pose();
        float alpha = 0.75F * (1.0F - closing);
        for (int i = 0; i < waves * 6; i++) {
            boolean side = i % 2 == 0;
            float x = side ? (i % 4 == 0 ? 0.0F : width) : random.nextFloat() * width;
            float y = side ? random.nextFloat() * height : i % 4 == 1 ? 0.0F : height;
            double way = Mth.atan2(height * 0.5 - y, width * 0.5 - x) + (random.nextFloat() - 0.5F) * 0.9F;
            float fall = closing * closing * height * (0.5F + random.nextFloat() * 0.6F);
            for (int step = 0; step < 4; step++) {
                float length = height * (0.035F + random.nextFloat() * 0.05F);
                pose.pushPose();
                pose.translate(x, y + fall, 0.0F);
                pose.mulPose(Axis.ZP.rotation((float) way + closing * (random.nextFloat() - 0.5F) * 2.0F));
                graphics.fill(0, 0, (int) length + 1, 1, VfxDraw.color(0xF4E4FF, alpha * (1.0F - step * 0.2F)));
                graphics.fill(0, 1, (int) length + 1, 2, VfxDraw.color(0x16001F, alpha * 0.8F));
                if (step % 2 == 1) {
                    pose.mulPose(Axis.ZP.rotation(0.9F));
                    graphics.fill(0, 0, (int) (length * 0.6F), 1, VfxDraw.color(Vfx.VOID, alpha * 0.7F));
                }
                pose.popPose();
                x += Mth.cos((float) way) * length;
                y += Mth.sin((float) way) * length;
                way += (random.nextFloat() - 0.5F) * 1.3F;
            }
        }
    }

    private static void tunnel(GuiGraphics graphics, float progress) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // Entra y sale con suavidad
        float alpha = Math.min(1.0F, Math.min(progress, 1.0F - progress) * 5.0F);
        graphics.fill(0, 0, width, height, VfxDraw.color(0x0C0014, alpha));
        PoseStack pose = graphics.pose();
        RandomSource random = RandomSource.create(977L);
        float reach = Mth.sqrt(width * width + height * height) * 0.55F;
        for (int i = 0; i < 90; i++) {
            float angle = random.nextFloat() * 360.0F + progress * 40.0F;
            float depth = (random.nextFloat() + progress * 1.6F) % 1.0F;
            float near = depth * depth;
            pose.pushPose();
            pose.translate(width * 0.5F, height * 0.5F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            int from = (int) (near * reach);
            int color = random.nextInt(4) == 0 ? 0xFFFFFF : random.nextBoolean() ? Vfx.VOID : Vfx.ENDERMAN;
            graphics.fill(from, 0, from + 2 + (int) (near * 46.0F), 1 + (int) (near * 2.0F), VfxDraw.color(color, alpha * (0.2F + 0.8F * depth)));
            pose.popPose();
        }
    }
}
