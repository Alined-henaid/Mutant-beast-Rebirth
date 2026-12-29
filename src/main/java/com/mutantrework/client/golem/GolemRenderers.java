package com.mutantrework.client.golem;

import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.IceShapes;
import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.client.zombie.ZombieGearModel;
import com.mutantrework.entity.FrostHold;
import com.mutantrework.entity.GolemShot;
import com.mutantrework.entity.MiniGolem;
import com.mutantrework.entity.PlayerAxe;
import com.mutantrework.golem.ReworkedGolem;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.zombie.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Lo que lanza, planta y sujeta el golem de nieve, el hacha del jugador y la cuenta atras de derribado. */
public final class GolemRenderers {
    private static final ResourceLocation NET = MutantRework.id("textures/entity/hunter_net.png");
    private static final int FROST = 0xFFB4EAFF;

    private GolemRenderers() {
    }

    private static void drawPiece(ModelPart model, PoseStack pose, MultiBufferSource buffers, int light) {
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GolemModels.TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        model.render(pose, buffers.getBuffer(RenderType.eyes(GolemModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    // --- Red: malla de hielo ---

    private static void net(PoseStack.Pose pose, MultiBufferSource buffers, int light, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(NET));
        float wide = (float) Math.max(a.distanceTo(b), d.distanceTo(c));
        float tall = (float) a.distanceTo(d);
        netCorner(pose, buffer, light, a, 0.0F, tall);
        netCorner(pose, buffer, light, b, wide, tall);
        netCorner(pose, buffer, light, c, wide, 0.0F);
        netCorner(pose, buffer, light, d, 0.0F, 0.0F);
    }

    private static void netCorner(PoseStack.Pose pose, VertexConsumer buffer, int light, Vec3 at, float u, float v) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(FROST).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    // --- Proyectiles ---

    public static final class Shot extends EntityRenderer<GolemShot> {
        private final ModelPart rocket;
        private final BlockRenderDispatcher blocks;

        public Shot(EntityRendererProvider.Context context) {
            super(context);
            this.rocket = context.bakeLayer(GolemModels.ROCKET.layer);
            this.blocks = context.getBlockRenderDispatcher();
        }

        @Override
        public void render(GolemShot shot, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = shot.tickCount + partialTick;
            pose.pushPose();
            pose.translate(0.0F, shot.getBbHeight() * 0.5F, 0.0F);
            switch (shot.kind()) {
                case ICE -> {
                    pose.mulPose(Axis.YP.rotationDegrees(shot.getViewYRot(partialTick)));
                    pose.mulPose(Axis.XP.rotationDegrees(time * 22.0F));
                    pose.mulPose(Axis.ZP.rotationDegrees(20.0F));
                    pose.scale(0.9F, 0.9F, 0.9F);
                    pose.translate(-0.5F, -0.5F, -0.5F);
                    this.blocks.renderSingleBlock(Blocks.ICE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                }
                case STAKE -> {
                    Vec3 motion = shot.getDeltaMovement();
                    Vec3 dir = motion.lengthSqr() > 1.0E-4 ? motion.normalize() : new Vec3(0.0, -1.0, 0.0);
                    IceShapes.frost(buffers, (buffer, alpha) -> IceShapes.crystal(pose.last(), buffer, dir.scale(-0.9), dir, 1.8, 0.09, time * 0.5F, Vfx.ICE, 0.95F * alpha));
                }
                case ROCKET -> {
                    pose.mulPose(Axis.YP.rotationDegrees(shot.getViewYRot(partialTick)));
                    pose.mulPose(Axis.XP.rotationDegrees(-shot.getViewXRot(partialTick)));
                    pose.mulPose(Axis.ZP.rotationDegrees(time * 14.0F));
                    // El frente del modelo es -z y su y va hacia abajo
                    pose.scale(1.0F, -1.0F, -1.0F);
                    drawPiece(this.rocket, pose, buffers, light);
                }
                case NET -> {
                    float open = 0.4F + Math.min(1.0F, time / 8.0F) * 0.9F;
                    pose.mulPose(Axis.YP.rotationDegrees(shot.getViewYRot(partialTick)));
                    pose.mulPose(Axis.ZP.rotationDegrees(time * 25.0F));
                    net(pose.last(), buffers, light, new Vec3(-open, -open, 0.0), new Vec3(open, -open, 0.0), new Vec3(open, open, 0.0), new Vec3(-open, open, 0.0));
                }
            }
            pose.popPose();
            super.render(shot, yaw, partialTick, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(GolemShot shot) {
            return GolemModels.TEXTURE;
        }
    }

    public static final class Mini extends EntityRenderer<MiniGolem> {
        private final ModelPart model;

        public Mini(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.4F;
            this.model = context.bakeLayer(GolemModels.MINI.layer);
        }

        @Override
        public void render(MiniGolem mini, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = mini.tickCount + partialTick;
            float grown = Mth.clamp(time / 6.0F, 0.05F, 1.0F);
            // Al final se va derritiendo
            float melt = Mth.clamp((MiniGolem.LIFE - time) / 40.0F, 0.35F, 1.0F);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - mini.getViewYRot(partialTick)));
            pose.scale(-grown * (2.0F - melt), -grown * melt, grown * (2.0F - melt));
            drawPiece(this.model, pose, buffers, light);
            pose.popPose();
            super.render(mini, yaw, partialTick, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(MiniGolem mini) {
            return GolemModels.TEXTURE;
        }
    }

    // --- Mobs sujetos ---

    public static final class Hold extends EntityRenderer<FrostHold> {
        private static final int CHAINS = 4;
        private static final int LINKS = 7;
        private final BlockRenderDispatcher blocks;

        public Hold(EntityRendererProvider.Context context) {
            super(context);
            this.blocks = context.getBlockRenderDispatcher();
        }

        @Override
        public void render(FrostHold hold, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            Entity victim = hold.victim();
            if (victim == null || ShaderCompat.isShadowPass()) return;
            Vec3 at = victim.getPosition(partialTick).subtract(hold.getPosition(partialTick));
            float wide = victim.getBbWidth() * 0.5F + 0.15F;
            float tall = victim.getBbHeight() + 0.15F;
            float time = hold.tickCount + partialTick;
            pose.pushPose();
            switch (hold.kind()) {
                case FROZEN -> {
                    float grown = Math.min(1.0F, time / 4.0F);
                    pose.translate(at.x, at.y, at.z);
                    pose.scale(wide * 2.0F, tall * grown, wide * 2.0F);
                    pose.translate(-0.5F, 0.0F, -0.5F);
                    this.blocks.renderSingleBlock(Blocks.ICE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                }
                case NET -> {
                    float shake = Mth.sin(time * 1.9F) * 0.05F;
                    double low = wide + 0.35;
                    Vec3[] base = {at.add(-low, 0.02, -low), at.add(low, 0.02, -low), at.add(low, 0.02, low), at.add(-low, 0.02, low)};
                    Vec3[] top = {at.add(-wide + shake, tall, -wide), at.add(wide + shake, tall, -wide), at.add(wide + shake, tall, wide), at.add(-wide + shake, tall, wide)};
                    for (int i = 0; i < 4; i++) net(pose.last(), buffers, light, base[i], base[(i + 1) % 4], top[(i + 1) % 4], top[i]);
                    net(pose.last(), buffers, light, top[0], top[1], top[2], top[3]);
                }
                case KINESIS -> {
                    VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
                    for (int ring = 0; ring < 3; ring++) {
                        float turn = time * (0.12F + 0.05F * ring) * (ring % 2 == 0 ? 1.0F : -1.0F);
                        float tilt = 0.28F * Mth.sin(time * 0.09F + ring * 2.1F);
                        Vec3 x = new Vec3(Mth.cos(turn), tilt * Mth.cos(turn), Mth.sin(turn));
                        Vec3 y = new Vec3(-Mth.sin(turn), -tilt * Mth.sin(turn), Mth.cos(turn));
                        Shapes.band(pose.last(), buffer, at.add(0.0, tall * (0.2 + 0.3 * ring), 0.0), x, y, wide + 0.2, wide + 0.32, 24,
                                i -> i % 4 == 0 ? VfxDraw.color(0xFFFFFF, 0.9F) : i % 4 == 2 ? 0 : VfxDraw.color(Vfx.ICE, 0.8F));
                    }
                    IceShapes.frost(buffers, (ice, alpha) -> {
                        for (int i = 0; i < 6; i++) {
                            float a = i * Mth.TWO_PI / 6.0F - time * 0.09F;
                            Vec3 out = new Vec3(Mth.cos(a), 0.0, Mth.sin(a));
                            IceShapes.crystal(pose.last(), ice, at.add(out.scale(wide + 0.55)).add(0.0, tall * 0.3 + Mth.sin(time * 0.15F + i) * 0.2, 0.0),
                                    new Vec3(0.0, 1.0, 0.0), 0.7, 0.1, a, 0xB9A0FF, 0.85F * alpha);
                        }
                    });
                }
                case CHAINS -> this.chains(pose.last(), buffers, at, wide, tall, time, hold.getId());
            }
            pose.popPose();
        }

        private void chains(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 at, float wide, float tall, float time, int seed) {
            float grown = Math.min(1.0F, time / 5.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SHADOW);
            for (int i = 0; i < CHAINS; i++) {
                float a = i * Mth.TWO_PI / CHAINS + seed;
                Vec3 out = new Vec3(Mth.cos(a), 0.0, Mth.sin(a));
                Vec3 from = at.add(out.scale(wide + 1.1));
                Vec3 to = at.add(out.scale(-wide * 0.6)).add(Mth.sin(time * 2.3F + i) * 0.04, tall * 0.8, 0.0);
                Vec3 way = to.subtract(from);
                Vec3 dir = way.normalize();
                Vec3 side = dir.cross(new Vec3(-out.z, 0.0, out.x)).normalize();
                Vec3 over = side.cross(dir);
                double half = way.length() / LINKS * 0.5;
                IceShapes.crystal(pose, buffer, from.subtract(0.0, 0.2, 0.0), new Vec3(0.0, 1.0, 0.0), 0.7, 0.16, a, Vfx.ICE, 0.9F);
                for (int link = 0; link < LINKS * grown; link++) {
                    Vec3 center = from.add(way.scale((link + 0.5) / LINKS));
                    Vec3 flat = link % 2 == 0 ? side : over;
                    Vec3 thin = link % 2 == 0 ? over : side;
                    for (int bar = -1; bar <= 1; bar += 2) {
                        Shapes.box(pose, buffer, center.add(flat.scale(bar * 0.08)), flat.scale(0.03), thin.scale(0.035), dir.scale(half * 1.15), 0x3E7FB0, 0xE4F7FF, 0.95F);
                        Shapes.box(pose, buffer, center.add(dir.scale(bar * half)), flat.scale(0.1), thin.scale(0.035), dir.scale(0.03), 0x3E7FB0, 0xE4F7FF, 0.95F);
                    }
                }
            }
        }

        @Override
        public ResourceLocation getTextureLocation(FrostHold hold) {
            return NET;
        }
    }

    // --- Hacha lanzada por un jugador ---

    public static final class Axe extends EntityRenderer<PlayerAxe> {
        private final ZombieGearModel model;

        public Axe(EntityRendererProvider.Context context) {
            super(context);
            this.model = new ZombieGearModel(context.getModelSet(), Gear.AXE);
            this.model.setLook(1);
        }

        @Override
        public void render(PlayerAxe axe, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.translate(0.0F, 0.3F, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(axe.getViewYRot(partialTick)));
            // Clavada: el filo queda hacia donde iba
            pose.mulPose(Axis.XP.rotationDegrees(axe.isStuck() ? -90.0F - axe.getViewXRot(partialTick) : (axe.tickCount + partialTick) * 48.0F));
            pose.scale(-0.85F, -0.85F, 0.85F);
            pose.translate(0.0F, -14.0F / 16.0F, 18.0F / 16.0F);
            VertexConsumer buffer = ItemRenderer.getFoilBufferDirect(buffers,
                    RenderType.entityCutoutNoCull(this.getTextureLocation(axe)), false, axe.isFoil());
            this.model.renderAxe(pose, buffer, light, OverlayTexture.NO_OVERLAY, -1);
            this.model.renderAxe(pose, buffers.getBuffer(RenderType.eyes(ZombieGearModel.glow(1))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
            super.render(axe, yaw, partialTick, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(PlayerAxe axe) {
            return ZombieGearModel.texture(1);
        }
    }

    // --- Cuenta atras encima del golem derribado ---

    @EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
    static final class Countdown {
        @SubscribeEvent
        static void onRender(RenderLivingEvent.Post<?, ?> event) {
            if (!(event.getEntity() instanceof MutantSnowGolem golem) || !ReworkedGolem.isDowned(golem) || ShaderCompat.isShadowPass()) return;
            Minecraft game = Minecraft.getInstance();
            if (game.options.hideGui || golem.distanceToSqr(game.gameRenderer.getMainCamera().getPosition()) > 48.0 * 48.0) return;
            ReworkedGolem state = ReworkedGolem.of(golem);
            int seconds = state.mutantrework$downed();
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            // Por encima del nombre del dueno
            pose.translate(0.0F, golem.getBbHeight() + 1.0F, 0.0F);
            pose.mulPose(game.getEntityRenderDispatcher().cameraOrientation());
            pose.scale(0.05F, -0.05F, 0.05F);
            line(pose, event.getMultiBufferSource(), Component.literal(seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60),
                    -10.0F, seconds <= 10 ? 0xFFFF5040 : 0xFFFFFFFF);
            pose.scale(0.5F, 0.5F, 0.5F);
            boolean ice = state.mutantrework$bits(14, 1) == 0;
            boolean potion = state.mutantrework$bits(15, 1) == 0;
            line(pose, event.getMultiBufferSource(), Component.translatable("mutantrework.golem.revive_"
                    + (ice && potion ? "both" : ice ? "ice" : "potion")), 2.0F, 0xFFA8E4FF);
            pose.popPose();
        }

        private static void line(PoseStack pose, MultiBufferSource buffers, Component text, float y, int color) {
            Font font = Minecraft.getInstance().font;
            // Como los nombres: apagado a traves de los bloques y nitido a la vista
            font.drawInBatch(text, -font.width(text) * 0.5F, y, color & 0x60FFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x60000000, LightTexture.FULL_BRIGHT);
            font.drawInBatch(text, -font.width(text) * 0.5F, y, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
    }
}
