package com.mutantrework.client.enderman;

import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.entity.EnderDecoy;
import com.mutantrework.entity.Impostor;
import com.mutantrework.entity.KinesisHold;
import com.mutantrework.entity.Rift;
import com.mutantrework.entity.VoidArm;
import com.mutantrework.entity.VoidBlocks;
import com.mutantrework.entity.VoidChains;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Renderers de lo que invoca el Enderman mutante. */
public final class EndermanRenderers {
    private static final int DARK = 0x0A0010;
    private static final int SHADE = 0x24103A;
    private static final int METAL = 0x3A1C58;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final RenderType PIXELS = RenderType.entityTranslucentEmissive(MutantRework.id("textures/entity/enderman_pixels.png"));

    private EndermanRenderers() {
    }

    /** Dos direcciones perpendiculares a esa. */
    private static Vec3 across(Vec3 way) {
        Vec3 side = way.cross(Math.abs(way.y) > 0.95 * way.length() ? new Vec3(1.0, 0.0, 0.0) : UP);
        return side.normalize();
    }

    private abstract static class Base<T extends Entity> extends EntityRenderer<T> {
        Base(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return InventoryMenu.BLOCK_ATLAS;
        }

        @Override
        public final void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            if (!ShaderCompat.isShadowPass()) {
                Vec3 at = entity.getPosition(partialTick).subtract(this.entityRenderDispatcher.camera.getPosition());
                this.draw(entity, at, partialTick, new PoseStack().last(), pose, buffers, light);
            }
            super.render(entity, yaw, partialTick, pose, buffers, light);
        }

        /** @param at posicion respecto a la camara, para dibujar con {@code world}; {@code pose} parte de la entidad */
        abstract void draw(T entity, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light);
    }

    public static final class RiftRenderer extends Base<Rift> {
        private static final int[] EYE = {0xE079FA, 0xCC00FA, 0xE079FA};
        private static final int[] SPLIT = {0xFF3048, 0x30FF70, 0x3870FF};

        public RiftRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        void draw(Rift rift, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light) {
            if (at.lengthSqr() < 0.01) return;
            float time = rift.tickCount + partialTick;
            float gaze = rift.gaze(partialTick);
            float open = rift.isOpen() ? rift.openTicks() + partialTick : -1.0F;
            float radius = Mth.lerp(gaze, 0.15F, 2.0F) * Mth.clamp((Rift.OPEN - open) / 8.0F, 0.0F, 1.0F);
            if (open < 0.0F) radius *= 1.0F + 0.03F * Mth.sin(time * 0.35F);
            if (radius < 0.02F) return;
            Vec3 toEye = at.normalize().scale(-1.0);
            Vec3 right = across(toEye);
            Vec3 up = right.cross(toEye);
            if (gaze < 0.35F && open < 0.0F) this.glitch(world, buffers, at, right, up, time, 1.0F - gaze / 0.35F, radius);

            float angle = Mth.lerp(partialTick, rift.angleO, rift.angle);
            float light1 = (0.25F + 0.75F * rift.spin) * Mth.clamp(gaze * 5.0F, 0.0F, 1.0F);
            if (open >= 0.0F) {
                // Abierto es un disco: el cuerpo sale por delante
                Shapes.hole(world, buffers, at.subtract(toEye.scale(0.8)), right.scale(radius), up.scale(radius), time, 3.0F, Vfx.ENDERMAN, 1.0F);
            } else {
                Shapes.sphere(world, buffers.getBuffer(VfxDraw.DARK), at, radius, 0x000000, 1.0F, 1.0F);
            }
            if (light1 > 0.02F) this.ring(world, buffers, at, right, up, radius, angle, light1);
            if (gaze > Rift.EYE_AT) this.eye(rift, world, buffers, at, radius, partialTick, open);
        }

        /** Cuadros desplazados con bordes de color que saltan 3 veces por segundo. */
        private void glitch(PoseStack.Pose world, MultiBufferSource buffers, Vec3 at, Vec3 right, Vec3 up, float time, float alpha, float radius) {
            net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create((long) (time / 6.67F) * 31337L);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            Vec3[] centers = new Vec3[9];
            double[] sizes = new double[9];
            for (int i = 0; i < 9; i++) {
                double size = 0.03 + random.nextDouble() * 0.07;
                Vec3 center = at.add(right.scale((random.nextDouble() - 0.5) * (0.7 + radius * 2.0))).add(up.scale((random.nextDouble() - 0.5) * (0.7 + radius * 2.0)));
                for (int c = 0; c < 3; c++) {
                    Shapes.quad(world, buffer, center.add(right.scale((c - 1) * 0.025)).add(up.scale((c - 1) * 0.012)), right.scale(size), up.scale(size * 0.7),
                            VfxDraw.color(SPLIT[c], 0.55F * alpha));
                }
                centers[i] = center.scale(0.999);
                sizes[i] = size;
            }
            VertexConsumer shadow = buffers.getBuffer(VfxDraw.SHADOW);
            for (int i = 0; i < centers.length; i++) {
                Shapes.quad(world, shadow, centers[i], right.scale(sizes[i] * 0.85), up.scale(sizes[i] * 0.55), VfxDraw.color(i % 2 == 0 ? DARK : 0x3A2A4A, 0.9F * alpha));
            }
        }

        /** Un lado viene hacia el que mira y brilla mas. */
        private void ring(PoseStack.Pose world, MultiBufferSource buffers, Vec3 at, Vec3 right, Vec3 up, float radius, float angle, float power) {
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
            int steps = 48;
            for (int layer = 0; layer < 3; layer++) {
                Vec3 x = right;
                Vec3 y = up;
                if (layer == 2) {
                    // Disco casi de canto que cruza por delante
                    x = new Vec3(right.x, 0.12, right.z);
                    y = right.cross(UP).add(0.0, 0.22, 0.0);
                }
                double inner = radius * (layer == 0 ? 0.98 : layer == 1 ? 1.12 : 1.15);
                double outer = radius * (layer == 0 ? 1.22 : layer == 1 ? 1.75 : 2.3);
                float dim = layer == 0 ? 1.0F : layer == 1 ? 0.5F : 0.75F;
                Shapes.band(world, buffer, at, x, y, inner, outer, steps, i -> {
                    float a = i * Mth.TWO_PI / steps;
                    float side = 0.35F + 0.65F * (0.5F + 0.5F * Mth.cos(a - 0.4F));
                    float streak = 0.7F + 0.3F * Mth.sin(a * 6.0F - angle * 5.0F) * Mth.sin(a * 2.0F - angle * 2.0F);
                    return VfxDraw.color(VfxDraw.mix(Vfx.ENDERMAN, 0xFFFFFF, side * side * 0.8F), dim * power * side * streak);
                });
            }
        }

        /** El ojo del enderman, de un pixel de grosor. */
        private void eye(Rift rift, PoseStack.Pose world, MultiBufferSource buffers, Vec3 at, float radius, float partialTick, float open) {
            float t = rift.eyeTicks + partialTick;
            Entity watcher = rift.watcher();
            Vec3 way = watcher == null ? at.scale(-1.0)
                    : watcher.getEyePosition(partialTick).subtract(rift.position());
            if (way.lengthSqr() < 1.0E-4) return;
            way = way.normalize();
            // Busca un segundo y luego se clava
            float search = 1.0F - Mth.clamp((t - 20.0F) / 4.0F, 0.0F, 1.0F);
            way = way.yRot(0.55F * search * Mth.sin(t * 0.5F));
            Vec3 x = across(way);
            Vec3 y = x.cross(way);
            float tall = Mth.clamp((t - 2.0F) / 6.0F, 0.04F, 1.0F);
            float torn = open < 0.0F ? 0.0F : Mth.clamp(open / 14.0F, 0.0F, 1.0F);
            if (torn >= 1.0F) return;
            double pixel = 2.0 / 3.0 * 0.5 * Math.min(1.0, radius / 1.3);
            Vec3 center = at.add(way.scale(radius * 0.95));
            VertexConsumer buffer = buffers.getBuffer(torn > 0.0F ? VfxDraw.SHADOW : VfxDraw.DARK);
            for (int half = 0; half < 2; half++) {
                double sign = half == 0 ? 1.0 : -1.0;
                Vec3 shift = y.scale(sign * (pixel * tall * 0.5 + torn * 1.1));
                for (int i = 0; i < 3; i++) {
                    Vec3 spot = center.add(shift).add(x.scale((i - 1) * pixel * 2.0));
                    Shapes.box(world, buffer, spot, x.scale(pixel), y.scale(pixel * tall * 0.5), way.scale(0.16),
                            VfxDraw.mix(EYE[i], 0x000000, i == 1 ? 0.6F : 0.2F), i == 1 ? 0x9A00D0 : 0xF3B8FF, 1.0F - torn);
                }
            }
        }
    }

    public static final class ArmRenderer extends Base<VoidArm> {
        public ArmRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        void draw(VoidArm arm, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light) {
            float out = arm.extension(partialTick);
            float t = arm.tickCount + partialTick;
            Vec3 normal = arm.normal();
            Vec3 tip = arm.tip();
            boolean crack = arm.kind() == VoidArm.CRACK;
            float peek = Mth.clamp((t - arm.strikeAt() + 9.0F) / 6.0F, 0.0F, 1.0F);
            if (t > arm.strikeAt() + VoidArm.REACH) peek = 0.0F;
            Vec3 way = tip.lengthSqr() < 0.01 ? normal : tip;
            double length = Math.max(tip.length() * out, 0.4 * peek);
            if (length < 0.05) return;
            way = way.normalize();
            // Antes de golpear los dedos tiemblan en el borde
            if (out <= 0.0F) way = way.add(across(way).scale(0.06 * Mth.sin(t * 1.9F))).normalize();
            Vec3 side = across(way);
            Vec3 over = side.cross(way);
            Vec3 hand = at.add(way.scale(length));
            double slack = 0.22 * length * (1.0 - out);
            float size = crack ? 0.8F : arm.kind() == VoidArm.KIDNAP ? 1.35F : 1.1F;
            float alpha = crack ? 0.85F : 1.0F;
            if (out > 0.0F) {
                VertexConsumer beam = buffers.getBuffer(VfxDraw.BEAM);
                float wide = crack ? 0.35F : 0.6F;
                Shapes.beam(world, beam, at, hand, wide * 0.3F, wide, VfxDraw.color(Vfx.ENDERMAN, 0.0F), VfxDraw.color(Vfx.ENDERMAN, 0.6F * out));
            }
            int links = Math.max(2, (int) Math.round(length / (0.2 * size)));
            // Primero el metal y luego la luz: cada material se llena entero
            for (int pass = 0; pass < 2; pass++) {
                VertexConsumer buffer = buffers.getBuffer(pass == 1 ? VfxDraw.SOLID : crack ? VfxDraw.SHADOW : VfxDraw.DARK);
                for (int link = 0; link < links; link++) {
                    Vec3 from = along(at, hand, side, over, slack, t, (double) link / links);
                    Vec3 to = along(at, hand, side, over, slack, t, (link + 1.0) / links);
                    Vec3 half = to.subtract(from).scale(0.5);
                    if (half.lengthSqr() < 1.0E-6) continue;
                    Vec3 center = from.add(half);
                    Vec3 wide = link % 2 == 0 ? side : over;
                    Vec3 thin = link % 2 == 0 ? over : side;
                    if (pass == 0) {
                        for (int bar = -1; bar <= 1; bar += 2) {
                            Shapes.box(world, buffer, center.add(wide.scale(bar * 0.07 * size)), wide.scale(0.026 * size), thin.scale(0.032 * size), half.scale(1.2), DARK, METAL, alpha);
                            Shapes.box(world, buffer, center.add(half.scale(bar)), wide.scale(0.09 * size), thin.scale(0.032 * size), way.scale(0.026 * size), DARK, METAL, alpha);
                        }
                    } else {
                        Shapes.box(world, buffer, center, wide.scale(0.04 * size), thin.scale(0.016 * size), half.scale(0.8), Vfx.ENDERMAN, Vfx.VOID, 0.45F + 0.45F * out);
                    }
                }
                hook(world, buffer, hand, way, side, over, size, out >= 1.0F ? 0.4 : 0.9, pass == 0, alpha);
            }
        }

        /** Punto de la cadena: cuelga floja y ondula hasta que se tensa. */
        private static Vec3 along(Vec3 from, Vec3 to, Vec3 side, Vec3 over, double slack, float t, double share) {
            double bend = Math.sin(share * Math.PI) * slack;
            return from.lerp(to, share).add(over.scale(-bend)).add(side.scale(bend * 0.6 * Mth.sin(t * 1.1F + (float) share * 7.0F)));
        }

        /** Garfio de cuatro puntas con el nucleo encendido. {@code open}: cuanto se separan las puntas. */
        private static void hook(PoseStack.Pose world, VertexConsumer buffer, Vec3 at, Vec3 way, Vec3 side, Vec3 over, float size,
                                 double open, boolean metal, float alpha) {
            if (!metal) {
                Shapes.box(world, buffer, at.add(way.scale(0.02)), side.scale(0.075 * size), over.scale(0.075 * size), way.scale(0.05 * size), Vfx.ENDERMAN, 0xF6E0FF, 1.0F);
                return;
            }
            Shapes.box(world, buffer, at.add(way.scale(-0.08 * size)), side.scale(0.06 * size), over.scale(0.06 * size), way.scale(0.07 * size), DARK, METAL, alpha);
            for (int i = 0; i < 4; i++) {
                Vec3 out = (i % 2 == 0 ? side : over).scale(i < 2 ? 1.0 : -1.0);
                Vec3 root = at.add(out.scale(0.07 * size));
                Vec3 knee = root.add(out.scale(0.2 * open * size)).add(way.scale(0.13 * size));
                limb(world, buffer, root, knee, 0.034F * size, DARK, METAL, alpha);
                // La punta se curva hacia dentro
                limb(world, buffer, knee, knee.add(way.scale(0.2 * size)).add(out.scale(-0.11 * size)), 0.024F * size, DARK, 0x6A3A9A, alpha);
            }
        }

        private static void limb(PoseStack.Pose world, VertexConsumer buffer, Vec3 from, Vec3 to, float thick, int dark, int bright, float alpha) {
            Vec3 way = to.subtract(from);
            if (way.lengthSqr() < 1.0E-4) return;
            Vec3 side = across(way);
            Shapes.box(world, buffer, from.add(to).scale(0.5), side.scale(thick), side.cross(way.normalize()).scale(thick), way.scale(0.5), dark, bright, alpha);
        }
    }

    public static final class DecoyRenderer extends Base<EnderDecoy> {
        private static final ItemStack EYE = new ItemStack(Items.ENDER_EYE);
        private final ModelPart body;
        private final ItemRenderer items;

        public DecoyRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.body = context.bakeLayer(ModelLayers.ENDERMAN);
            this.items = context.getItemRenderer();
        }

        @Override
        void draw(EnderDecoy decoy, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = decoy.tickCount + partialTick;
            MutantEnderman owner = decoy.owner();
            if (owner != null) {
                Vec3 from = at.add(0.0, 1.9, 0.0);
                Vec3 to = at.add(owner.getPosition(partialTick).subtract(decoy.getPosition(partialTick))).add(0.0, 2.6, 0.0);
                VertexConsumer beam = buffers.getBuffer(VfxDraw.BEAM);
                float pulse = 0.55F + 0.25F * Mth.sin(time * 0.4F);
                Shapes.beam(world, beam, from, to, 0.16F, 0.16F, VfxDraw.color(Vfx.ENDERMAN, pulse), VfxDraw.color(Vfx.ENDERMAN, pulse));
                Shapes.beam(world, beam, from, to, 0.05F, 0.05F, VfxDraw.color(0xF6E0FF, pulse), VfxDraw.color(0xF6E0FF, pulse));
            }
            float walk = Mth.sin(time * 0.35F) * 0.35F;
            this.body.getChild("right_leg").xRot = walk;
            this.body.getChild("left_leg").xRot = -walk;
            this.body.getChild("right_arm").xRot = -walk;
            this.body.getChild("left_arm").xRot = walk;

            // A ratos el cuerpo salta de lado
            int step = (int) (time / 2.0F) + decoy.getId() * 7;
            boolean broken = step % 17 < 2 || decoy.shaken > 0;
            double shift = broken ? 0.18 * (step % 2 == 0 ? 1.0 : -1.0) : 0.0;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - decoy.getViewYRot(partialTick)));
            pose.translate(shift, 0.0, 0.0);
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.translate(0.0F, -1.501F, 0.0F);
            for (int i = 0; i < 4; i++) {
                float move = broken ? 0.09F : 0.035F;
                pose.pushPose();
                pose.translate(i < 2 ? (i * 2 - 1) * move : 0.0F, i < 2 ? 0.0F : (i * 2 - 5) * move, 0.0F);
                this.body.render(pose, buffers.getBuffer(VfxDraw.SOLID), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(Vfx.ENDERMAN, 0.16F));
                pose.popPose();
            }
            this.body.render(pose, buffers.getBuffer(VfxDraw.SHADOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(0x06000A, 0.4F));
            if (broken) this.body.render(pose, buffers.getBuffer(PIXELS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(Vfx.VOID, 0.6F));
            pose.popPose();

            pose.pushPose();
            pose.translate(0.0F, 1.85F, 0.0F);
            pose.mulPose(Axis.YP.rotation(time * 0.18F));
            pose.scale(1.5F, 1.5F, 1.5F);
            this.items.renderStatic(EYE, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, decoy.level(), decoy.getId());
            pose.popPose();
        }
    }

    public static final class ChainsRenderer extends Base<VoidChains> {
        private static final int CHAINS = 5;
        private static final int LINKS = 9;

        public ChainsRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        void draw(VoidChains chains, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = chains.stateTicks + partialTick;
            float grown;
            float glow = 0.35F;
            double sink = 0.0;
            double shake = 0.0;
            switch (chains.state()) {
                case VoidChains.WARNING -> grown = Mth.clamp((t - VoidChains.MARK + 4.0F) / 4.0F, 0.0F, 1.0F);
                case VoidChains.CAUGHT -> {
                    grown = 1.0F;
                    glow = 0.35F + 0.65F * Mth.clamp(t / VoidChains.HOLD, 0.0F, 1.0F);
                    shake = 0.05 * glow;
                }
                default -> {
                    grown = 1.0F;
                    sink = 3.0 * Mth.square(Mth.clamp((t - 5.0F) / (VoidChains.SINK - 5.0F), 0.0F, 1.0F));
                }
            }
            if (grown <= 0.0F) return;
            int core = VfxDraw.mix(Vfx.ENDERMAN, 0xFFFFFF, glow * 0.7F);
            // Primero los eslabones y luego su luz: cada material se llena entero
            for (int pass = 0; pass < 2; pass++) {
                VertexConsumer buffer = buffers.getBuffer(pass == 0 ? VfxDraw.DARK : VfxDraw.SOLID);
                for (int i = 0; i < CHAINS; i++) {
                    float a = i * Mth.TWO_PI / CHAINS + chains.getId();
                    Vec3 out = new Vec3(Mth.cos(a), 0.0, Mth.sin(a));
                    Vec3 from = at.add(out.scale(VoidChains.RADIUS)).add(0.0, -sink, 0.0);
                    Vec3 to = at.add(out.scale(-0.55)).add(0.0, 2.3 - sink, 0.0).add(Mth.sin(t * 5.0F + i) * shake, 0.0, Mth.cos(t * 4.3F + i) * shake);
                    Vec3 way = to.subtract(from);
                    double half = way.length() / LINKS * 0.5;
                    Vec3 dir = way.normalize();
                    Vec3 side = across(dir);
                    Vec3 over = side.cross(dir);
                    for (int link = 0; link < LINKS * grown; link++) {
                        Vec3 center = from.add(way.scale((link + 0.5) / LINKS));
                        if (center.y < at.y - 0.1) continue;
                        Vec3 wide = link % 2 == 0 ? side : over;
                        Vec3 thin = link % 2 == 0 ? over : side;
                        for (int bar = -1; pass == 0 && bar <= 1; bar += 2) {
                            Shapes.box(world, buffer, center.add(wide.scale(bar * 0.075)), wide.scale(0.028), thin.scale(0.035), dir.scale(half * 1.15), DARK, 0x3A1C58, 1.0F);
                        }
                        if (pass == 1) Shapes.box(world, buffer, center, wide.scale(0.045), thin.scale(0.02), dir.scale(half * 0.9), Vfx.ENDERMAN, core, 0.4F + 0.6F * glow);
                    }
                }
            }
        }
    }

    public static final class HoldRenderer extends Base<KinesisHold> {
        public HoldRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        void draw(KinesisHold hold, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light) {
            Entity victim = hold.victim();
            if (victim == null) return;
            float time = hold.tickCount + partialTick;
            double tall = victim.getBbHeight();
            double wide = victim.getBbWidth() * 0.5 + 0.35;
            float progress = Math.min(1.0F, hold.progress());
            boolean self = victim == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (!self) {
                Shapes.sphere(world, buffers.getBuffer(VfxDraw.SOLID), at.add(0.0, tall * 0.5, 0.0), (float) (tall * 0.62), Vfx.ENDERMAN, 0.04F, 0.7F);
            }
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            for (int ring = 0; ring < 3; ring++) {
                // Se agrietan de uno en uno
                float broken = Mth.clamp(progress * 3.0F - ring, 0.0F, 1.0F);
                float tilt = 0.28F * Mth.sin(time * 0.09F + ring * 2.1F);
                float turn = time * (0.12F + 0.05F * ring) * (ring % 2 == 0 ? 1.0F : -1.0F);
                Vec3 x = new Vec3(Mth.cos(turn), tilt * Mth.cos(turn), Mth.sin(turn));
                Vec3 y = new Vec3(-Mth.sin(turn), -tilt * Mth.sin(turn), Mth.cos(turn));
                Vec3 center = at.add(0.0, tall * (0.2 + 0.3 * ring), 0.0);
                int seed = ring * 13;
                Shapes.band(world, buffer, center, x, y, wide, wide + 0.12, 24, i -> {
                    if ((i * 7 + seed) % 24 < broken * 15.0F) return 0;
                    return VfxDraw.color(i % 4 == 0 ? 0xFFFFFF : VfxDraw.mix(Vfx.ENDERMAN, Vfx.VOID, broken), 0.85F);
                });
            }
        }
    }

    public static final class BlocksRenderer extends Base<VoidBlocks> {
        private final BlockRenderDispatcher blocks;

        public BlocksRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.blocks = context.getBlockRenderDispatcher();
        }

        @Override
        void draw(VoidBlocks group, Vec3 at, float partialTick, PoseStack.Pose world, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = group.tickCount + partialTick;
            pose.pushPose();
            pose.translate(0.0F, 0.6F, 0.0F);
            pose.mulPose(Axis.YP.rotation(time * 0.22F));
            pose.mulPose(Axis.XP.rotation(time * 0.13F));
            for (int i = 0; i < group.count(); i++) {
                float a = i * 2.4F;
                float up = (i % 3 - 1) * 0.5F;
                pose.pushPose();
                pose.translate(Mth.cos(a) * 0.62F, up, Mth.sin(a) * 0.62F);
                pose.mulPose(Axis.ZP.rotation(a + time * 0.1F));
                float size = 0.6F + 0.1F * (i % 3);
                pose.scale(size, size, size);
                pose.translate(-0.5F, -0.5F, -0.5F);
                this.blocks.renderSingleBlock(group.block(i), pose, buffers, Math.max(light, LightTexture.pack(9, 0)), OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** El jugador, pero mal: cabeza torcida y en T al morir. */
    private static final class CopyModel extends PlayerModel<Impostor> {
        private static final float TILT = 25.0F * Mth.DEG_TO_RAD;

        CopyModel(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(Impostor mob, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
            super.setupAnim(mob, limbSwing, limbSwingAmount, age, yaw, pitch);
            this.head.zRot = TILT;
            if (mob.deathTime > 0) {
                this.head.zRot = 0.0F;
                this.rightArm.xRot = this.leftArm.xRot = this.rightArm.yRot = this.leftArm.yRot = 0.0F;
                this.rightArm.zRot = Mth.HALF_PI;
                this.leftArm.zRot = -Mth.HALF_PI;
                this.rightLeg.xRot = this.leftLeg.xRot = 0.0F;
            }
            // Se rellena de abajo arriba
            int forming = mob.tickCount;
            this.rightLeg.visible = this.leftLeg.visible = this.rightPants.visible = this.leftPants.visible = true;
            boolean trunk = forming > Impostor.FORMING / 3;
            this.body.visible = this.jacket.visible = trunk;
            this.rightArm.visible = this.leftArm.visible = this.rightSleeve.visible = this.leftSleeve.visible = forming > Impostor.FORMING / 2;
            this.head.visible = this.hat.visible = forming > Impostor.FORMING * 3 / 4;
            this.hat.copyFrom(this.head);
            this.rightSleeve.copyFrom(this.rightArm);
            this.leftSleeve.copyFrom(this.leftArm);
            this.rightPants.copyFrom(this.rightLeg);
            this.leftPants.copyFrom(this.leftLeg);
        }
    }

    public static final class CopyRenderer extends HumanoidMobRenderer<Impostor, PlayerModel<Impostor>> {
        private final PlayerModel<Impostor> wide;
        private final PlayerModel<Impostor> slim;

        public CopyRenderer(EntityRendererProvider.Context context) {
            super(context, new CopyModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
            this.wide = this.model;
            this.slim = new CopyModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            this.addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
            this.addLayer(new CopyLayer(this));
        }

        private static PlayerSkin skin(Impostor mob) {
            UUID id = mob.copied();
            if (id == null) return DefaultPlayerSkin.get(mob.getUUID());
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
            return info == null ? DefaultPlayerSkin.get(id) : info.getSkin();
        }

        @Override
        public ResourceLocation getTextureLocation(Impostor mob) {
            return skin(mob).texture();
        }

        @Override
        public void render(Impostor mob, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            this.model = skin(mob).model() == PlayerSkin.Model.SLIM ? this.slim : this.wide;
            super.render(mob, yaw, partialTick, pose, buffers, light);
        }

        /** Se traba a ratos, como si perdiera cuadros. */
        @Override
        public Vec3 getRenderOffset(Impostor mob, float partialTick) {
            int step = mob.tickCount / 2 + mob.getId();
            if (step % 11 > 1 || mob.deathTime > 0) return Vec3.ZERO;
            return new Vec3(step % 2 == 0 ? 0.12 : -0.09, 0.0, step % 3 == 0 ? 0.1 : -0.1);
        }

        @Override
        protected void scale(Impostor mob, PoseStack pose, float partialTick) {
            pose.scale(0.9375F, 0.9375F, 0.9375F);
        }

        @Override
        protected float getFlipDegrees(Impostor mob) {
            return 0.0F;
        }
    }

    private static final class CopyLayer extends RenderLayer<Impostor, PlayerModel<Impostor>> {
        CopyLayer(RenderLayerParent<Impostor, PlayerModel<Impostor>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Impostor mob, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float yaw, float pitch) {
            if (ShaderCompat.isShadowPass()) return;
            PlayerModel<Impostor> model = this.getParentModel();
            float forming = 1.0F - Mth.clamp((mob.tickCount + partialTick) / (Impostor.FORMING + 6.0F), 0.0F, 1.0F);
            float gone = mob.deathTime > 0 ? Mth.clamp((mob.deathTime + partialTick) / Impostor.POSE, 0.0F, 1.0F) : 0.0F;
            // Velo gris: le quita color a la piel
            model.renderToBuffer(pose, buffers.getBuffer(VfxDraw.SHADOW), light, OverlayTexture.NO_OVERLAY, VfxDraw.color(0x4A4652, 0.2F));
            float pixels = Math.max(forming, gone);
            if (pixels > 0.02F) {
                model.renderToBuffer(pose, buffers.getBuffer(PIXELS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(Vfx.ENDERMAN, pixels));
            }
            if (!model.head.visible) return;
            pose.pushPose();
            model.head.translateAndRotate(pose);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            for (int side = -1; side <= 1; side += 2) {
                Shapes.quad(pose.last(), buffer, new Vec3(side * 2.0 / 16.0, -3.5 / 16.0, -4.6 / 16.0), new Vec3(1.0 / 16.0, 0.0, 0.0), new Vec3(0.0, 0.5 / 16.0, 0.0),
                        VfxDraw.color(Vfx.VOID, 0.6F));
            }
            pose.popPose();
        }
    }
}
