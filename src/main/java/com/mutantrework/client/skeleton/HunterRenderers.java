package com.mutantrework.client.skeleton;

import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.entity.Anchor;
import com.mutantrework.entity.Harpoon;
import com.mutantrework.entity.HunterBolt;
import com.mutantrework.entity.HunterGrenade;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.entity.SkeletonTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Renderers de lo que el cazador lanza y coloca. */
public final class HunterRenderers {
    private HunterRenderers() {
    }

    private static double lift(Entity owner, float partialTick) {
        return owner instanceof MutantSkeleton mob ? ReworkedSkeleton.of(mob).mutantrework$lift(partialTick) : 0.0;
    }

    /** Con la textura comun y su capa de brillo. */
    private abstract static class Base<T extends Entity> extends EntityRenderer<T> {
        Base(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return HunterModels.TEXTURE;
        }

        static void solid(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light, int overlay, int color) {
            part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.TEXTURE)), light, overlay, color);
        }

        static void steel(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light) {
            part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(true))), light, OverlayTexture.NO_OVERLAY);
        }

        static void netherite(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light) {
            part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(true))), light, OverlayTexture.NO_OVERLAY, ClothesModel.NETHERITE);
        }

        static void glow(ModelPart part, PoseStack pose, MultiBufferSource buffers) {
            part.render(pose, buffers.getBuffer(RenderType.eyes(HunterModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }

        /** Pone el frente del modelo (-z) mirando a esos angulos de proyectil. */
        static void face(PoseStack pose, float yaw, float pitch, float scale) {
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.mulPose(Axis.XP.rotationDegrees(-pitch));
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            pose.scale(-scale, -scale, scale);
        }
    }

    public static class Bolt extends Base<HunterBolt> {
        private final ModelPart root;

        public Bolt(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(HunterModels.BOLT.layer);
        }

        @Override
        public void render(HunterBolt bolt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            boolean explosive = bolt.kind() == HunterBolt.Kind.EXPLOSIVE;
            float scale = bolt.kind() == HunterBolt.Kind.LIGHT ? 0.6F : 1.0F;
            this.root.getChild("charge").visible = explosive;
            this.root.getChild("tip").visible = !explosive;
            pose.pushPose();
            pose.translate(0.0F, bolt.getBbHeight() * 0.5F, 0.0F);
            face(pose, bolt.getViewYRot(partialTick), bolt.getViewXRot(partialTick), scale);
            // Clavada: la punta queda dentro del bloque
            if (bolt.isStuck()) pose.translate(0.0F, 0.0F, 0.75F);
            if (bolt.isNetherite()) netherite(this.root, pose, buffers, light);
            else if (bolt.isSteel()) steel(this.root, pose, buffers, light);
            else solid(this.root, pose, buffers, light, OverlayTexture.NO_OVERLAY, -1);
            if (explosive) glow(this.root, pose, buffers);
            pose.popPose();
            super.render(bolt, yaw, partialTick, pose, buffers, light);
        }
    }

    public static class Grenade extends Base<HunterGrenade> {
        private final ModelPart root;

        public Grenade(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(HunterModels.GRENADE.layer);
            this.shadowRadius = 0.2F;
        }

        @Override
        public void render(HunterGrenade grenade, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = grenade.tickCount + partialTick;
            int left = HunterGrenade.FUSE - grenade.tickCount;
            boolean lit = left <= HunterGrenade.BLINK ? left % 4 < 2 : left % 10 < 2;
            float spin = age * 26.0F * Mth.clamp(1.3F - age / HunterGrenade.FUSE, 0.3F, 1.0F);
            float swell = left < 6 ? 1.0F + (6 - left + partialTick) * 0.05F : 1.0F;
            pose.pushPose();
            pose.translate(0.0F, 0.14F, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(grenade.getId() * 47.0F));
            pose.mulPose(Axis.XP.rotationDegrees(spin));
            pose.scale(-swell, -swell, swell);
            pose.translate(0.0F, 0.16F, 0.0F);
            solid(this.root, pose, buffers, light, lit && left <= HunterGrenade.BLINK
                    ? OverlayTexture.pack(OverlayTexture.u(0.7F), 10) : OverlayTexture.NO_OVERLAY, -1);
            if (lit) glow(this.root, pose, buffers);
            pose.popPose();
            super.render(grenade, yaw, partialTick, pose, buffers, light);
        }
    }

    public static class HarpoonRenderer extends Base<Harpoon> {
        private final ModelPart root;

        public HarpoonRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(HunterModels.HARPOON.layer);
        }

        @Override
        public void render(Harpoon harpoon, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            boolean landed = harpoon.hasLanded();
            pose.pushPose();
            pose.translate(0.0F, 0.15F, 0.0F);
            if (!harpoon.shield().isEmpty()) {
                pose.pushPose();
                if (landed) {
                    pose.translate(0.0F, -0.08F, 0.0F);
                    pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                } else {
                    pose.mulPose(Axis.YP.rotationDegrees(harpoon.getViewYRot(partialTick)));
                }
                pose.scale(1.5F, 1.5F, 1.5F);
                Minecraft.getInstance().getItemRenderer().renderStatic(harpoon.shield(), ItemDisplayContext.FIXED, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, harpoon.level(), harpoon.getId());
                pose.popPose();
            }
            pose.pushPose();
            face(pose, harpoon.getViewYRot(partialTick), landed ? -75.0F : harpoon.getViewXRot(partialTick), 0.8F);
            // La punta coincide con la posicion de la entidad
            pose.translate(0.0F, 0.0F, 0.85F);
            solid(this.root, pose, buffers, light, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
            if (harpoon.getOwner() instanceof net.minecraft.world.entity.LivingEntity owner) {
                Vec3 here = harpoon.getPosition(partialTick);
                Vec3 look = Vec3.directionFromRotation(0.0F, owner.getPreciseBodyRotation(partialTick));
                Vec3 hand = owner.getPosition(partialTick).add(look.scale(1.5)).add(0.0, 2.55 + lift(owner, partialTick), 0.0).subtract(here);
                Vec3 tail = Vec3.directionFromRotation(landed ? 75.0F : -harpoon.getViewXRot(partialTick), -harpoon.getViewYRot(partialTick)).scale(-1.3);
                Cable.draw(pose, buffers, tail, hand, 0.07F, landed ? 0.5F : 0.12F, 28, light);
            }
            pose.popPose();
            super.render(harpoon, yaw, partialTick, pose, buffers, light);
        }
    }

    /** El arpon en grande, enganchado al pecho de un zombie mutante. */
    public static class AnchorRenderer extends Base<Anchor> {
        private final ModelPart root;

        public AnchorRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(HunterModels.HARPOON.layer);
        }

        @Override
        public void render(Anchor anchor, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.translate(0.0F, 0.2F, 0.0F);
            pose.pushPose();
            face(pose, anchor.getViewYRot(partialTick), anchor.getViewXRot(partialTick), 1.5F);
            pose.translate(0.0F, 0.0F, 0.85F);
            steel(this.root, pose, buffers, light);
            pose.popPose();
            if (anchor.getOwner() instanceof net.minecraft.world.entity.LivingEntity owner) {
                Vec3 look = Vec3.directionFromRotation(0.0F, owner.getPreciseBodyRotation(partialTick));
                Vec3 hand = owner.getPosition(partialTick).add(look.scale(1.5)).add(0.0, 2.35 + lift(owner, partialTick), 0.0).subtract(anchor.getPosition(partialTick));
                Cable.draw(pose, buffers, SkeletonCombat.aim(Vec3.ZERO, hand, anchor).scale(1.2), hand, 0.12F, 0.1F, 34, light);
            }
            pose.popPose();
            super.render(anchor, yaw, partialTick, pose, buffers, light);
        }
    }

    /** Minas, trampas y cargas. El modelo se apoya en la cara del bloque y lo enterrado queda dentro de el. */
    public static class Trap extends Base<SkeletonTrap> {
        private final ModelPart mine;
        private final ModelPart stun;
        private final ModelPart bear;
        private final ModelPart bolt;

        public Trap(EntityRendererProvider.Context context) {
            super(context);
            this.mine = context.bakeLayer(HunterModels.MINE.layer);
            this.stun = context.bakeLayer(HunterModels.STUN.layer);
            this.bear = context.bakeLayer(HunterModels.BEAR_TRAP.layer);
            this.bolt = context.bakeLayer(HunterModels.BOLT.layer);
        }

        @Override
        public void render(SkeletonTrap trap, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            boolean placed = trap.state() == SkeletonTrap.State.ARMED || trap.state() == SkeletonTrap.State.SPRUNG;
            float age = trap.tickCount + partialTick;
            pose.pushPose();
            if (placed) {
                Vec3 point = trap.point().subtract(trap.position());
                pose.translate(point.x, point.y, point.z);
                pose.mulPose(trap.face().getRotation());
                pose.mulPose(Axis.YP.rotationDegrees(trap.getId() * 67.0F % 360.0F));
            } else {
                pose.translate(0.0F, 0.125F, 0.0F);
                pose.mulPose(Axis.YP.rotationDegrees(age * 28.0F));
                pose.mulPose(Axis.XP.rotationDegrees(age * 19.0F));
            }
            pose.scale(-1.0F, -1.0F, 1.0F);
            switch (trap.kind()) {
                case MINE -> this.buried(this.mine, trap, placed, trap.tickCount % 50 < 3, pose, buffers, light);
                case STUN -> this.buried(this.stun, trap, placed, trap.tickCount % 60 < 8, pose, buffers, light);
                case BEAR -> {
                    float close = trap.state() == SkeletonTrap.State.SPRUNG ? Mth.clamp((trap.sprung + partialTick) / 2.5F, 0.0F, 1.0F) : 0.0F;
                    for (int i = 0; i < 2; i++) this.bear.getChild("turn" + i).getChild("jaw").xRot = close * 1.35F;
                    solid(this.bear, pose, buffers, light, OverlayTexture.NO_OVERLAY, -1);
                }
                case PROXIMITY -> {
                    this.bolt.getChild("tip").visible = false;
                    pose.mulPose(Axis.XP.rotationDegrees(-78.0F));
                    pose.translate(0.0F, 0.0F, 0.95F);
                    solid(this.bolt, pose, buffers, light, OverlayTexture.NO_OVERLAY, -1);
                    if (trap.tickCount % 12 < 5) glow(this.bolt, pose, buffers);
                }
            }
            pose.popPose();
            SkeletonTrap other = trap.partner();
            // El cable lo dibuja solo una de las dos
            if (other != null && trap.getId() < other.getId() && trap.state() == SkeletonTrap.State.ARMED && other.state() == SkeletonTrap.State.ARMED) {
                Vec3 here = trap.position();
                Cable.draw(pose, buffers, trap.cableEnd().subtract(here), other.cableEnd().subtract(here), 0.035F, 0.0F, 24, light);
            }
            super.render(trap, yaw, partialTick, pose, buffers, light);
        }

        private void buried(ModelPart model, SkeletonTrap trap, boolean placed, boolean lit, PoseStack pose, MultiBufferSource buffers, int light) {
            if (placed && trap.groundColor == 0) {
                Direction face = trap.face();
                BlockPos support = BlockPos.containing(trap.point().subtract(Vec3.atLowerCornerOf(face.getNormal()).scale(0.05)));
                trap.groundColor = GroundColor.of(trap.level(), support, face);
            }
            ModelPart lamp = model.getChild("light");
            solid(model.getChild("body"), pose, buffers, light, OverlayTexture.NO_OVERLAY, placed ? trap.groundColor : 0xFF6B6E68);
            solid(lamp, pose, buffers, light, OverlayTexture.NO_OVERLAY, lit ? -1 : 0xFF4A4A4A);
            if (lit) glow(lamp, pose, buffers);
        }

        @Override
        protected int getBlockLightLevel(SkeletonTrap trap, BlockPos pos) {
            return super.getBlockLightLevel(trap, BlockPos.containing(trap.cableEnd()));
        }
    }

    /** El brazo: gira en el aire y luego queda de pie, con el hombro clavado y la ballesta apuntando. */
    public static class Arm extends EntityRenderer<SeveredArm> {
        private final ArmModel model;

        public Arm(EntityRendererProvider.Context context) {
            super(context);
            this.model = new ArmModel(context.getModelSet());
            this.shadowRadius = 0.4F;
        }

        @Override
        public void render(SeveredArm arm, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = arm.tickCount + partialTick;
            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(arm.hurtTime > 0 || arm.deathTime > 0));
            float draw = arm.isLoaded() ? 1.0F : 0.0F;
            this.model.setSteel(arm.isSteel());
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - arm.getViewYRot(partialTick)));
            pose.scale(-1.0F, -1.0F, 1.0F);
            if (arm.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(Math.min(90.0F, (arm.deathTime + partialTick) * 8.0F)));
            if (arm.isPlanted()) {
                float kick = Math.max(0.0F, arm.recoil - partialTick) / 6.0F;
                float tremble = arm.hurtTime > 0 ? Mth.sin(age * 3.0F) * 0.12F : Mth.sin(age * 0.15F) * 0.03F;
                Quaternionf base = new Quaternionf().rotationZYX(tremble, 0.0F, Mth.PI - 0.35F + 0.2F * kick);
                pose.translate(0.0F, 0.1F, 0.0F);
                pose.mulPose(base);
                this.model.pose(0.6F, draw, arm.isLoaded());
                Quaternionf weapon = this.model.aimed(base, arm.getViewXRot(partialTick) * Mth.DEG_TO_RAD - 0.25F * kick);
                this.model.render(pose, buffers, light, overlay, weapon);
            } else {
                pose.translate(0.0F, -0.8F, 0.0F);
                pose.mulPose(Axis.XP.rotationDegrees(age * 40.0F));
                pose.translate(0.0F, -0.8F, 0.0F);
                this.model.pose(-0.35F, 0.0F, false);
                this.model.render(pose, buffers, light, overlay, new Quaternionf().rotationX(Mth.HALF_PI));
            }
            pose.popPose();
            super.render(arm, yaw, partialTick, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(SeveredArm arm) {
            return HunterModels.TEXTURE;
        }
    }
}
