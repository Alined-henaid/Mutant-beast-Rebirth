package com.mutantrework.client.creeper;

import com.mutantrework.stage.Stage;
import com.mutantrework.entity.CrossbowDrone;
import com.mutantrework.entity.CreeperHead;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mutantrework.client.skeleton.HunterModels;
import com.mutantrework.client.skeleton.CrossbowModel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.renderer.entity.ItemRenderer;
import com.mutantrework.entity.GiftDrone;
import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.entity.CreeperBomb;
import com.mutantrework.entity.CreeperDrill;
import com.mutantrework.entity.CreeperDrone;
import com.mutantrework.entity.CreeperGadget;
import com.mutantrework.entity.DraggedBlock;
import com.mutantrework.entity.EnergySphere;
import com.mutantrework.entity.RepairTorch;
import com.mutantrework.entity.RollingTnt;
import com.mutantrework.entity.SiloCreeper;
import com.mutantrework.entity.StickyBomb;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Renderers de los artilugios del creeper mutante. */
public final class CreeperRenderers {
    private static final int AMBER = 0xFFC04D;
    private static final ResourceLocation SLIME = ResourceLocation.withDefaultNamespace("textures/block/slime_block.png");

    private CreeperRenderers() {
    }

    private abstract static class Base<T extends CreeperGadget> extends EntityRenderer<T> {
        final BlockRenderDispatcher blocks;

        Base(EntityRendererProvider.Context context) {
            super(context);
            this.blocks = context.getBlockRenderDispatcher();
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return CreeperModels.TEXTURE;
        }

        static void solid(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light) {
            part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CreeperModels.TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        }

        static void glow(ModelPart part, PoseStack pose, MultiBufferSource buffers, float power) {
            int shade = Mth.clamp((int) (power * 255.0F), 0, 255);
            if (shade < 6) return;
            part.render(pose, buffers.getBuffer(RenderType.eyes(CreeperModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0xFF000000 | shade * 0x010101);
        }

        /** De pie, con el frente (-z del modelo) hacia ese giro de entidad. */
        static void stand(PoseStack pose, float yaw) {
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            pose.scale(-1.0F, -1.0F, 1.0F);
        }

        /** Frente del modelo hacia los angulos de mirada de la entidad. */
        static void face(PoseStack pose, float yaw, float pitch) {
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            pose.mulPose(Axis.XP.rotationDegrees(-pitch));
            pose.scale(-1.0F, -1.0F, 1.0F);
        }

        /** Bloque centrado en el origen. {@code white}: cada cuanto se ve blanco. */
        void block(BlockState state, float size, PoseStack pose, MultiBufferSource buffers, int light, boolean white) {
            pose.pushPose();
            pose.scale(size, size, size);
            pose.translate(-0.5F, -0.5F, -0.5F);
            TntMinecartRenderer.renderWhiteSolidBlock(this.blocks, state, pose, buffers, light, white);
            pose.popPose();
        }

        void tnt(float size, PoseStack pose, MultiBufferSource buffers, int light, boolean white) {
            this.block(Blocks.TNT.defaultBlockState(), size, pose, buffers, light, white);
        }

        Vec3 fromCamera(T entity, float partialTick) {
            return entity.getPosition(partialTick).subtract(this.entityRenderDispatcher.camera.getPosition());
        }

        /** Deja el origen en la camara, para dibujar con Shapes. */
        static PoseStack.Pose toCamera(PoseStack pose, Vec3 at) {
            pose.pushPose();
            pose.translate(-at.x, -at.y, -at.z);
            return pose.last();
        }
    }

    public static final class Silo extends Base<SiloCreeper> {
        private final ModelPart creeper;
        private final ModelPart hatch;

        public Silo(EntityRendererProvider.Context context) {
            super(context);
            this.creeper = context.bakeLayer(CreeperModels.SILO.layer);
            this.hatch = context.bakeLayer(CreeperModels.HATCH.layer);
        }

        @Override
        public void render(SiloCreeper silo, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = silo.tickCount + partialTick;
            pose.pushPose();
            switch (silo.state()) {
                case SiloCreeper.BURIED -> {
                    float charge = silo.charge(partialTick);
                    float open = Mth.clamp((charge - 0.88F) / 0.12F, 0.0F, 1.0F);
                    // De 1 a 3 latidos por segundo
                    float beat = 0.5F + 0.5F * Mth.sin(time * Mth.lerp(charge, 0.314F, 0.942F));
                    pose.translate(0.0F, 0.02F, 0.0F);
                    pose.scale(-1.0F, -1.0F, 1.0F);
                    for (int i = 0; i < 4; i++) this.hatch.getChild("turn" + i).getChild("door").xRot = -1.9F * open;
                    solid(this.hatch, pose, buffers, light);
                    glow(this.hatch, pose, buffers, silo.shaken > 0 ? 0.0F : 0.25F + 0.75F * beat);
                }
                case SiloCreeper.ROCKET -> {
                    Vec3 motion = silo.getDeltaMovement();
                    Vec3 dir = motion.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 1.0, 0.0) : motion.normalize();
                    pose.translate(0.0F, silo.getBbHeight() * 0.5F, 0.0F);
                    pose.pushPose();
                    pose.mulPose(new Quaternionf().rotationTo(0.0F, -1.0F, 0.0F, (float) dir.x, (float) dir.y, (float) dir.z));
                    pose.mulPose(Axis.YP.rotation(time * 0.25F));
                    pose.translate(0.0F, 0.4F, 0.0F);
                    solid(this.creeper, pose, buffers, light);
                    glow(this.creeper, pose, buffers, 1.0F);
                    pose.popPose();
                    Vec3 at = this.fromCamera(silo, partialTick).add(0.0, silo.getBbHeight() * 0.5, 0.0);
                    PoseStack.Pose raw = toCamera(pose, at);
                    flame(raw, buffers, at.subtract(dir.scale(0.35)), dir.scale(-1.0), 0.95F + 0.2F * Mth.sin(time * 4.0F), 0.4F);
                    pose.popPose();
                }
                default -> {
                    pose.translate(0.0F, 0.4F, 0.0F);
                    pose.mulPose(Axis.XP.rotation(time * 0.7F));
                    pose.mulPose(Axis.ZP.rotation(time * 0.4F));
                    pose.scale(-1.0F, -1.0F, 1.0F);
                    pose.translate(0.0F, 0.4F, 0.0F);
                    solid(this.creeper, pose, buffers, light);
                }
            }
            pose.popPose();
            super.render(silo, yaw, partialTick, pose, buffers, light);
        }
    }

    /** Llama blanca por dentro y roja por fuera. */
    private static void flame(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 from, Vec3 dir, float length, float width) {
        VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
        Shapes.beam(pose, buffer, from, from.add(dir.scale(length)), width, width * 0.1F, VfxDraw.color(0xFF4A1A, 0.95F), VfxDraw.color(0xFF2A1A, 0.0F));
        Shapes.beam(pose, buffer, from, from.add(dir.scale(length * 0.6)), width * 0.5F, 0.02F, VfxDraw.color(0xFFF2D8, 1.0F), VfxDraw.color(0xFFC060, 0.0F));
    }

    public static final class Sticky extends Base<StickyBomb> {
        public Sticky(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(StickyBomb bomb, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            Minecraft minecraft = Minecraft.getInstance();
            // En primera persona taparia la vista: ahi avisa CreeperOverlay
            if (bomb.carrier() != null && bomb.carrier() == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) return;
            boolean stuck = bomb.state() == StickyBomb.STUCK;
            float time = bomb.stateTicks + partialTick;
            float fuse = stuck ? Mth.clamp(time / StickyBomb.FUSE, 0.0F, 1.0F) : 0.0F;
            int color = slimeColor(fuse);
            float beep = stuck ? (float) Math.pow(0.5 + 0.5 * Math.sin(time * (0.4 + fuse * 0.9)), 3.0) : 0.0F;
            float wobble = 0.07F * Mth.sin(time * 1.1F);
            pose.pushPose();
            pose.translate(0.0F, bomb.getBbHeight() * 0.5F, 0.0F);
            if (stuck) {
                // Cinco hilos que se agarran
                Vec3 at = this.fromCamera(bomb, partialTick).add(0.0, bomb.getBbHeight() * 0.5, 0.0);
                PoseStack.Pose raw = toCamera(pose, at);
                VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
                float reach = Math.min(1.0F, time / 5.0F) * 0.6F;
                for (int i = 0; i < 5; i++) {
                    float angle = i * Mth.TWO_PI / 5.0F + 0.3F;
                    Vec3 end = at.add(Mth.cos(angle) * reach, Mth.sin(angle * 2.0F) * 0.25, Mth.sin(angle) * reach);
                    Shapes.beam(raw, buffer, at, end, 0.22F, 0.07F, VfxDraw.color(color, 0.9F), VfxDraw.color(color, 0.7F));
                }
                pose.popPose();
            } else {
                pose.mulPose(Axis.XP.rotation(time * 0.35F));
                pose.mulPose(Axis.YP.rotation(time * 0.2F));
            }
            this.tnt(0.42F * (1.0F + 0.16F * beep), pose, buffers, light, beep > 0.75F);
            pose.scale(1.0F + wobble, 1.0F - wobble, 1.0F + wobble);
            cube(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(SLIME)), 0.3F * (1.0F + 0.12F * beep), VfxDraw.color(color, 0.72F), light);
            pose.popPose();
            super.render(bomb, yaw, partialTick, pose, buffers, light);
        }

        static int slimeColor(float fuse) {
            return fuse < 0.5F ? VfxDraw.mix(0x9BD42A, 0xFF9A2A, fuse * 2.0F) : VfxDraw.mix(0xFF9A2A, 0xFF2A1A, fuse * 2.0F - 1.0F);
        }

        private static void cube(PoseStack.Pose pose, VertexConsumer buffer, float r, int argb, int light) {
            for (int axis = 0; axis < 3; axis++) {
                for (int side = -1; side <= 1; side += 2) {
                    for (int c = 0; c < 4; c++) {
                        float a = c == 0 || c == 3 ? -r : r;
                        float b = c < 2 ? -r : r;
                        float n = side * r;
                        float x = axis == 0 ? n : a;
                        float y = axis == 1 ? n : axis == 0 ? a : b;
                        float z = axis == 2 ? n : b;
                        buffer.addVertex(pose, x, y, z).setColor(argb).setUv(a < 0.0F ? 0.0F : 1.0F, b < 0.0F ? 0.0F : 1.0F)
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                                .setNormal(pose, axis == 0 ? side : 0.0F, axis == 1 ? side : 0.0F, axis == 2 ? side : 0.0F);
                    }
                }
            }
        }
    }

    public static final class Drill extends Base<CreeperDrill> {
        private final ModelPart model;
        private final ModelPart bit;

        public Drill(EntityRendererProvider.Context context) {
            super(context);
            this.model = context.bakeLayer(CreeperModels.DRILL.layer);
            this.bit = this.model.getChild("bit");
        }

        @Override
        public void render(CreeperDrill drill, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = drill.tickCount + partialTick;
            boolean stuck = drill.state() == CreeperDrill.STUCK;
            pose.pushPose();
            pose.translate(0.0F, drill.getBbHeight() * 0.5F, 0.0F);
            face(pose, drill.getViewYRot(partialTick), drill.getViewXRot(partialTick));
            if (stuck) pose.translate(Mth.sin(time * 5.0F) * 0.03F, Mth.cos(time * 4.0F) * 0.03F, 0.0F);
            else pose.mulPose(Axis.ZP.rotation(time * 0.2F));
            pose.scale(1.3F, 1.3F, 1.3F);
            this.bit.zRot = time * 1.4F;
            solid(this.model, pose, buffers, light);
            if (stuck && Mth.sin(time * 1.6F) > 0.0F) {
                pose.translate(0.0F, 0.0F, 0.34F);
                this.tnt(0.27F, pose, buffers, light, true);
            }
            pose.popPose();
            super.render(drill, yaw, partialTick, pose, buffers, light);
        }
    }

    /** Lo que vuela con el cuerpo del dron. */
    private abstract static class Flyer<T extends CreeperGadget> extends Base<T> {
        private final ModelPart model;
        private final ModelPart[] arms = new ModelPart[4];

        Flyer(EntityRendererProvider.Context context) {
            super(context);
            this.model = context.bakeLayer(CreeperModels.DRONE.layer);
            for (int i = 0; i < 4; i++) this.arms[i] = this.model.getChild("arm" + i);
        }

        /** El dron, con el origen ya en su centro. */
        final void hull(T drone, float partialTick, boolean falling, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = drone.tickCount + partialTick;
            float unfold = Mth.clamp((time - 4.0F) / 8.0F, 0.1F, 1.0F);
            Vec3 motion = drone.getDeltaMovement();
            pose.mulPose(Axis.ZP.rotation(falling ? time * 0.5F : (float) -motion.x * 0.6F));
            pose.mulPose(Axis.XP.rotation(falling ? time * 0.3F : (float) motion.z * 0.6F));
            stand(pose, drone.getViewYRot(partialTick) + (falling ? time * 25.0F : 0.0F));
            pose.scale(1.15F, 1.15F, 1.15F);
            for (ModelPart arm : this.arms) {
                arm.zScale = unfold;
                arm.getChild("disc").visible = false;
            }
            solid(this.model, pose, buffers, light);
            glow(this.model, pose, buffers, falling || drone.shaken > 0 ? 0.0F : 0.6F + 0.4F * Mth.sin(time * 0.4F));
            if (falling) return;
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucent(CreeperModels.TEXTURE));
            for (int i = 0; i < 4; i++) {
                ModelPart disc = this.arms[i].getChild("disc");
                disc.visible = true;
                disc.yRot = time * (i % 2 == 0 ? 2.1F : -2.1F);
                pose.pushPose();
                this.arms[i].translateAndRotate(pose);
                disc.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    public static final class Gift extends Flyer<GiftDrone> {
        private final ItemRenderer items;

        public Gift(EntityRendererProvider.Context context) {
            super(context);
            this.items = context.getItemRenderer();
        }

        @Override
        public void render(GiftDrone drone, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = drone.tickCount + partialTick;
            pose.pushPose();
            pose.translate(0.0F, drone.getBbHeight() * 0.5F, 0.0F);
            Vec3 at = this.fromCamera(drone, partialTick).add(0.0, drone.getBbHeight() * 0.5, 0.0);
            PoseStack.Pose raw = toCamera(pose, at);
            if (drone.isCarrier()) {
                // Un cable a cada lado de la carga
                for (int i = -1; i <= 1; i += 2) {
                    Shapes.beam(raw, buffers.getBuffer(VfxDraw.BEAM), at.add(i * 0.2, -0.1, 0.0), at.add(i * 0.12, -0.45, 0.0), 0.03F, 0.03F,
                            VfxDraw.color(Vfx.CREEPER_CHARGED, 0.9F), VfxDraw.color(Vfx.CREEPER_CHARGED, 0.9F));
                }
                if (drone.gift().item == null) {
                    Vec3 ball = at.add(0.0, -0.75, 0.0);
                    Shapes.sphere(raw, buffers.getBuffer(VfxDraw.SOLID), ball, 0.38F + 0.05F * Mth.sin(time * 0.7F), Vfx.CREEPER_CHARGED, 0.35F, 0.95F);
                    for (int i = 0; i < 3; i++) {
                        long seed = drone.getId() * 31L + drone.tickCount / 3 * 7L + i * 131L;
                        Vec3 from = Sphere.onSphere(seed);
                        Shapes.bolt(raw, buffers.getBuffer(VfxDraw.BEAM), ball.add(from.scale(0.4)), ball.add(from.add(Sphere.onSphere(seed + 57L)).normalize().scale(0.6)),
                                0.04F, 0xFFFFFF, 0.9F, seed);
                    }
                }
            }
            LivingEntity friend = drone.friend();
            if (friend != null && drone.state() == GiftDrone.FITTING) this.scan(drone, friend, at, partialTick, raw, buffers);
            pose.popPose();
            if (drone.isCarrier() && drone.gift().item != null) {
                pose.pushPose();
                pose.translate(0.0F, -0.65F, 0.0F);
                pose.mulPose(Axis.YP.rotation(time * 0.08F));
                pose.scale(0.8F, 0.8F, 0.8F);
                this.items.renderStatic(new ItemStack(drone.gift().item), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        pose, buffers, drone.level(), drone.getId());
                pose.popPose();
            }
            this.hull(drone, partialTick, false, pose, buffers, light);
            pose.popPose();
            super.render(drone, yaw, partialTick, pose, buffers, light);
        }

        /** Abanico de luz que recorre al receptor. */
        private void scan(GiftDrone drone, LivingEntity friend, Vec3 at, float partialTick, PoseStack.Pose raw, MultiBufferSource buffers) {
            float time = drone.stateTicks + partialTick;
            Vec3 feet = friend.getPosition(partialTick).subtract(this.entityRenderDispatcher.camera.getPosition());
            Vec3 middle = feet.add(0.0, friend.getBbHeight() * (0.5 + 0.45 * Mth.sin(time * 0.35F)), 0.0);
            Vec3 way = middle.subtract(at);
            double flat = way.horizontalDistance();
            if (flat < 1.0E-3) return;
            Vec3 side = new Vec3(-way.z / flat, 0.0, way.x / flat).scale(friend.getBbWidth() * 0.6);
            float power = Mth.clamp(Math.min(time / 6.0F, (GiftDrone.FIT_TICKS - time) / 6.0F), 0.0F, 1.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            int start = VfxDraw.color(Vfx.CREEPER_CHARGED, 0.5F * power);
            int end = VfxDraw.color(Vfx.CREEPER_CHARGED, 0.16F * power);
            Shapes.corner(raw, buffer, at, 0.0F, 0.0F, start);
            Shapes.corner(raw, buffer, at, 1.0F, 0.0F, start);
            Shapes.corner(raw, buffer, middle.add(side), 1.0F, 1.0F, end);
            Shapes.corner(raw, buffer, middle.subtract(side), 0.0F, 1.0F, end);
            Shapes.beam(raw, buffers.getBuffer(VfxDraw.BEAM), middle.add(side), middle.subtract(side), 0.06F, 0.06F,
                    VfxDraw.color(0xFFFFFF, power), VfxDraw.color(0xFFFFFF, power));
        }
    }

    public static final class Drone extends Flyer<CreeperDrone> {
        public Drone(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(CreeperDrone drone, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            boolean falling = drone.state() == CreeperDrone.FALLING;
            pose.pushPose();
            pose.translate(0.0F, drone.getBbHeight() * 0.5F, 0.0F);
            if (!falling) {
                Vec3 at = this.fromCamera(drone, partialTick).add(0.0, drone.getBbHeight() * 0.5, 0.0);
                PoseStack.Pose raw = toCamera(pose, at);
                Shapes.beam(raw, buffers.getBuffer(VfxDraw.BEAM), at.add(0.0, -0.2, 0.0), at.add(0.0, -7.0, 0.0), 0.12F, 1.3F,
                        VfxDraw.color(Vfx.REDSTONE, 0.35F), VfxDraw.color(Vfx.REDSTONE, 0.0F));
                pose.popPose();
            }
            this.hull(drone, partialTick, falling, pose, buffers, light);
            pose.popPose();
            super.render(drone, yaw, partialTick, pose, buffers, light);
        }
    }

    /** Dron con una ballesta del esqueleto colgada debajo. */
    public static final class Crossbow extends Flyer<CrossbowDrone> {
        private final CrossbowModel weapon;

        public Crossbow(EntityRendererProvider.Context context) {
            super(context);
            this.weapon = new CrossbowModel(context.bakeLayer(HunterModels.CROSSBOW.layer));
            this.weapon.setSteel(true);
        }

        @Override
        public void render(CrossbowDrone drone, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.translate(0.0F, drone.getBbHeight() * 0.5F + 0.15F, 0.0F);
            pose.pushPose();
            pose.translate(0.0F, -0.42F, 0.0F);
            face(pose, drone.getViewYRot(partialTick), drone.getViewXRot(partialTick));
            pose.scale(-0.6F, -0.6F, 0.6F);
            float draw = drone.draw(partialTick);
            this.weapon.pose(draw, draw > 0.6F);
            this.weapon.render(pose, buffers, light, OverlayTexture.NO_OVERLAY, -1, false);
            pose.popPose();
            this.hull(drone, partialTick, false, pose, buffers, light);
            pose.popPose();
            super.render(drone, yaw, partialTick, pose, buffers, light);
        }
    }

    /** La cabeza suelta: el origen de su hueso es la nuca, asi que apoya en el suelo por si sola. */
    public static final class Head extends Base<CreeperHead> {
        private final ModelPart head;
        private final ModelPart helmet;

        public Head(EntityRendererProvider.Context context) {
            super(context);
            this.head = new CreeperRig(context.bakeLayer(CreeperModels.ROBOT.layer).getChild("pelvis")).head;
            this.helmet = new CreeperRig(context.bakeLayer(CreeperModels.GEAR.layer).getChild("pelvis")).head;
            this.head.setPos(0.0F, 0.0F, 0.0F);
            this.helmet.setPos(0.0F, 0.0F, 0.0F);
            this.head.getChild("sword").visible = false;
            this.shadowRadius = 0.6F;
        }

        @Override
        public void render(CreeperHead entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = entity.tickCount + partialTick;
            float state = entity.stateTicks + partialTick;
            float charge = entity.charge(partialTick);
            boolean planted = entity.state() == CreeperHead.PLANTED;
            pose.pushPose();
            if (planted) {
                float sink = Mth.clamp(state / 3.0F, 0.0F, 1.0F);
                pose.translate(Mth.sin(time * 4.0F) * 0.03F * charge, -0.16F * sink + 0.1F * charge * Mth.sin(charge * Mth.PI), 0.0F);
                stand(pose, entity.getViewYRot(partialTick));
                if (entity.shaken > 0) pose.mulPose(Axis.ZP.rotation(Mth.sin(entity.shaken * 1.7F) * 0.12F));
                // Coz de cada disparo
                float kick = state > CreeperHead.EVERY ? Math.max(0.0F, 1.0F - state % CreeperHead.EVERY / 7.0F) : 0.0F;
                pose.mulPose(Axis.XP.rotation(-0.25F * kick));
            } else {
                pose.translate(0.0F, 0.5F, 0.0F);
                stand(pose, entity.getViewYRot(partialTick));
                pose.mulPose(Axis.XP.rotation(entity.state() == CreeperHead.FLYING ? time * 0.55F : 0.0F));
                pose.translate(0.0F, 0.5F, 0.0F);
            }
            this.head.getChild("late_hatch").xRot = -1.9F * charge;
            this.head.getChild("late_nut").zRot = time * 0.25F;
            boolean end = entity.owner() == null || Stage.isEnd(entity.owner());
            VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(CreeperModels.texture(end)));
            this.head.render(pose, solid, light, OverlayTexture.NO_OVERLAY);
            if (entity.owner() != null && ReworkedCreeper.of(entity.owner()).mutantrework$phase() < 3) this.helmet.render(pose, solid, light, OverlayTexture.NO_OVERLAY);
            int shade = (int) (255.0F * Mth.clamp(entity.shaken > 0 ? 0.1F : 0.65F + 0.15F * Mth.sin(time * 0.3F) + 0.3F * charge, 0.0F, 1.0F));
            this.head.render(pose, buffers.getBuffer(RenderType.eyes(CreeperModels.glow(end))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0xFF000000 | shade * 0x010101);
            pose.popPose();
            if (entity.state() == CreeperHead.RETURNING) {
                Vec3 at = this.fromCamera(entity, partialTick).add(0.0, 0.1, 0.0);
                PoseStack.Pose raw = toCamera(pose, this.fromCamera(entity, partialTick));
                flame(raw, buffers, at, new Vec3(0.0, -1.0, 0.0), 0.9F + 0.2F * Mth.sin(time * 4.0F), 0.45F);
                pose.popPose();
            }
            super.render(entity, yaw, partialTick, pose, buffers, light);
        }
    }

    public static final class Bomb extends Base<CreeperBomb> {
        private final ModelPart creeper;
        private final ModelPart parachute;

        public Bomb(EntityRendererProvider.Context context) {
            super(context);
            this.creeper = context.bakeLayer(CreeperModels.SILO.layer);
            this.parachute = context.bakeLayer(CreeperModels.PARACHUTE.layer);
        }

        @Override
        public void render(CreeperBomb bomb, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = bomb.tickCount + partialTick;
            pose.pushPose();
            if (bomb.state() == CreeperBomb.PARACHUTE) {
                pose.mulPose(Axis.ZP.rotation(Mth.sin(time * 0.15F) * 0.2F));
                pose.mulPose(Axis.YP.rotation(time * 0.03F));
                pose.scale(-1.0F, -1.0F, 1.0F);
                solid(this.creeper, pose, buffers, light);
                glow(this.creeper, pose, buffers, 1.0F);
                float open = Mth.clamp(time / 6.0F, 0.1F, 1.0F);
                ModelPart cloth = this.parachute.getChild("cloth");
                cloth.xScale = cloth.zScale = open;
                solid(this.parachute, pose, buffers, light);
            } else {
                pose.translate(0.0F, bomb.getBbHeight() * 0.5F, 0.0F);
                if (bomb.state() == CreeperBomb.CLUSTER || bomb.state() == CreeperBomb.HEAD) {
                    pose.mulPose(Axis.XP.rotation(time * 0.4F));
                    pose.mulPose(Axis.ZP.rotation(time * 0.25F));
                } else {
                    pose.mulPose(Axis.YP.rotation(time * 0.1F));
                }
                this.tnt(0.5F, pose, buffers, light, (int) time / 4 % 2 == 0);
            }
            pose.popPose();
            super.render(bomb, yaw, partialTick, pose, buffers, light);
        }
    }

    public static final class Rolling extends Base<RollingTnt> {
        public Rolling(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 1.0F;
        }

        @Override
        public void render(RollingTnt tnt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            if (tnt.state() == RollingTnt.HIDDEN) return;
            float size = tnt.getBbWidth();
            // Un cuarto de vuelta por cada cara recorrida
            float angle = Mth.lerp(partialTick, tnt.rolledOld, tnt.rolled) / size * Mth.HALF_PI;
            float corner = Math.abs(Mth.sin(angle)) + Math.abs(Mth.cos(angle));
            float age = Mth.clamp((tnt.tickCount + partialTick) / RollingTnt.LIFE, 0.0F, 1.0F);
            int period = Math.max(4, (int) Mth.lerp(age, 20.0F, 4.0F));
            pose.pushPose();
            pose.translate(0.0F, size * 0.5F * corner, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(-tnt.getYRot()));
            pose.mulPose(Axis.XP.rotation(angle));
            this.tnt(size, pose, buffers, light, tnt.tickCount % period < period / 2 && tnt.tickCount > 10);
            pose.popPose();
            super.render(tnt, yaw, partialTick, pose, buffers, light);
        }
    }

    public static final class Sphere extends Base<EnergySphere> {
        public Sphere(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(EnergySphere sphere, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = sphere.stateTicks + partialTick;
            float grow = Mth.clamp(time / 8.0F, 0.0F, 1.0F);
            // Se encoge en los ultimos 0,3 s
            grow = Math.min(1.0F - (1.0F - grow) * (1.0F - grow), Mth.clamp((EnergySphere.LIFE - time) / 6.0F, 0.0F, 1.0F));
            Vec3 center = sphere.center().subtract(sphere.position());
            float beat = 0.5F + 0.5F * Mth.sin(time * 0.6F);
            pose.pushPose();
            pose.translate(center.x, center.y, center.z);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(time * 0.12F));
            pose.mulPose(Axis.XP.rotation(time * 0.07F));
            this.block(Blocks.REDSTONE_BLOCK.defaultBlockState(), 0.9F + 0.12F * beat, pose, buffers, LightTexture.FULL_BRIGHT, sphere.shaken % 4 >= 2);
            pose.popPose();
            Vec3 at = this.fromCamera(sphere, partialTick).add(center);
            PoseStack.Pose raw = toCamera(pose, at);
            float radius = EnergySphere.RADIUS * grow;
            Shapes.sphere(raw, buffers.getBuffer(VfxDraw.SOLID), at, radius, Vfx.REDSTONE, 0.05F, 0.75F);
            VertexConsumer arcs = buffers.getBuffer(VfxDraw.BEAM);
            int step = sphere.stateTicks / 3;
            for (int i = 0; i < 5; i++) {
                long seed = sphere.getId() * 31L + step * 7L + i * 131L;
                Vec3 from = onSphere(seed);
                Vec3 to = from.add(onSphere(seed + 57L).scale(0.55)).normalize();
                Shapes.bolt(raw, arcs, at.add(from.scale(radius)), at.add(to.scale(radius)), 0.07F, Vfx.REDSTONE, 0.9F, seed);
            }
            pose.popPose();
            pose.popPose();
            super.render(sphere, yaw, partialTick, pose, buffers, light);
        }

        private static Vec3 onSphere(long seed) {
            net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(seed * 2654435761L);
            double y = random.nextDouble() * 1.4 - 0.4;
            double flat = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double angle = random.nextDouble() * Mth.TWO_PI;
            return new Vec3(Math.cos(angle) * flat, y, Math.sin(angle) * flat);
        }
    }

    public static final class Torch extends Base<RepairTorch> {
        private static final int SIDES = 10;

        private final ModelPart body;
        private final ModelPart flame;

        public Torch(EntityRendererProvider.Context context) {
            super(context);
            ModelPart root = context.bakeLayer(CreeperModels.TORCH.layer);
            this.body = root.getChild("body");
            this.flame = root.getChild("flame");
        }

        @Override
        public void render(RepairTorch torch, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = torch.stateTicks + partialTick;
            float power = torch.light(partialTick);
            Vec3 middle = new Vec3(0.0, torch.getBbHeight() * 0.5, 0.0);
            Vec3 at = this.fromCamera(torch, partialTick).add(middle);
            Vec3 aim = new Vec3(0.0, 1.0, 0.0);
            Vec3 target = null;
            LivingEntity patient = torch.patient();
            // Morada cuando cura a otro
            int color = patient == null || patient == torch.owner() ? AMBER : 0xB05CFF;
            if (patient != null) {
                target = patient.getPosition(partialTick).add(0.0, patient.getBbHeight() * 0.55, 0.0)
                        .subtract(this.entityRenderDispatcher.camera.getPosition());
                // Un golpe desvia la luz un momento
                if (torch.shaken > 0) target = target.add(0.0, 1.6 * Mth.sin(time * 1.3F), 0.0);
                Vec3 way = target.subtract(at);
                if (way.lengthSqr() > 1.0E-4) aim = way.normalize();
            }
            pose.pushPose();
            pose.translate(middle.x, middle.y, middle.z);
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationTo(0.0F, -1.0F, 0.0F, (float) aim.x, (float) aim.y, (float) aim.z));
            pose.mulPose(Axis.YP.rotation(time * 0.15F));
            pose.scale(1.25F, 1.25F, 1.25F);
            solid(this.body, pose, buffers, light);
            this.flame.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CreeperModels.TEXTURE)), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, color == AMBER ? 0xFFFFFFFF : 0xFF000000 | color);
            if (color == AMBER) glow(this.flame, pose, buffers, 0.4F + 0.6F * power);
            pose.popPose();
            PoseStack.Pose raw = toCamera(pose, at);
            flame(raw, buffers, at.subtract(aim.scale(0.6)), aim.scale(-1.0), 0.4F, 0.16F);
            if (color != AMBER) Shapes.sphere(raw, buffers.getBuffer(VfxDraw.SOLID), at.add(aim.scale(0.51)), 0.24F, color, 0.3F * power, 0.8F * power);
            if (target != null && power > 0.02F) cone(raw, buffers.getBuffer(VfxDraw.SOLID), at.add(aim.scale(0.6)), target, 0.12F, 1.1F, power, color);
            pose.popPose();
            pose.popPose();
            super.render(torch, yaw, partialTick, pose, buffers, light);
        }

        private static void cone(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, float narrow, float wide, float power, int color) {
            Vec3 way = to.subtract(from);
            if (way.lengthSqr() < 1.0E-4) return;
            Vec3 dir = way.normalize();
            Vec3 x = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
            Vec3 y = x.cross(dir);
            int start = VfxDraw.color(color, 0.42F * power);
            int end = VfxDraw.color(color, 0.05F * power);
            for (int i = 0; i < SIDES; i++) {
                Vec3 a = ring(x, y, i);
                Vec3 b = ring(x, y, i + 1);
                Shapes.corner(pose, buffer, from.add(a.scale(narrow)), 0.0F, 0.0F, start);
                Shapes.corner(pose, buffer, from.add(b.scale(narrow)), 1.0F, 0.0F, start);
                Shapes.corner(pose, buffer, to.add(b.scale(wide)), 1.0F, 1.0F, end);
                Shapes.corner(pose, buffer, to.add(a.scale(wide)), 0.0F, 1.0F, end);
            }
        }

        private static Vec3 ring(Vec3 x, Vec3 y, int i) {
            float angle = i * Mth.TWO_PI / SIDES;
            return x.scale(Mth.cos(angle)).add(y.scale(Mth.sin(angle)));
        }
    }

    public static final class Dragged extends Base<DraggedBlock> {
        public Dragged(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(DraggedBlock block, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            BlockState state = block.block();
            if (state.getRenderShape() != RenderShape.MODEL) return;
            float time = block.stateTicks + partialTick;
            pose.pushPose();
            pose.translate(0.0F, block.getBbHeight() * 0.5F, 0.0F);
            if (block.state() == DraggedBlock.SHAKING) {
                float shake = 0.02F + 0.05F * Mth.clamp(time / DraggedBlock.WARNING, 0.0F, 1.0F);
                pose.translate(Mth.sin(time * 5.1F) * shake, Mth.sin(time * 6.3F) * shake, Mth.cos(time * 4.7F) * shake);
                float glow = 0.55F + 0.45F * Mth.sin(time * 0.9F);
                LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), AABB.ofSize(Vec3.ZERO, 1.04, 1.04, 1.04), 1.0F, 0.2F, 0.12F, glow);
            } else {
                pose.mulPose(Axis.XP.rotation(time * 0.25F));
                pose.mulPose(Axis.YP.rotation(time * 0.18F));
            }
            this.block(state, 1.0F, pose, buffers, light, false);
            pose.popPose();
            super.render(block, yaw, partialTick, pose, buffers, light);
        }
    }
}
