package com.mutantrework.client.skeleton;

import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.stage.Staged;
import net.minecraft.world.phys.Vec3;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.client.vfx.Shapes;
import com.mojang.math.Axis;
import com.mutantrework.zombie.Gear;
import com.mutantrework.coop.Boon;
import com.mutantrework.client.zombie.ZombieGearModel;
import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.skeleton.SkeletonAnimations;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.client.model.MutantSkeletonModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Ropa, ballesta y ojo en llamas del cazador. Nada se ve mientras es invisible. */
public class SkeletonGearLayer extends RenderLayer<MutantSkeleton, MutantSkeletonModel> {
    private static final ResourceLocation FLAME = MutantRework.id("textures/entity/hunter_flame.png");
    private static final int FRAMES = 8;

    private final ClothesModel clothes;
    private final CrossbowModel crossbow;
    private final ArmModel arm;
    /** La de un zombie mutante, prestada. */
    private final ZombieGearModel axe;

    public SkeletonGearLayer(RenderLayerParent<MutantSkeleton, MutantSkeletonModel> parent, EntityModelSet models) {
        super(parent);
        this.clothes = new ClothesModel(models);
        this.crossbow = new CrossbowModel(models.bakeLayer(HunterModels.CROSSBOW.layer));
        this.arm = new ArmModel(models);
        this.axe = new ZombieGearModel(models, Gear.AXE);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, MutantSkeleton mob, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(mob);
        boolean start = Stage.isStart(mob);
        if (mob.isInvisible() || !start && !skeleton.mutantrework$flag(ReworkedSkeleton.REWORKED)) return;
        SkeletonRig body = ((PosableSkeleton) this.getParentModel()).mutantrework$rig();
        int overlay = LivingEntityRenderer.getOverlayCoords(mob, 0.0F);
        boolean steel = Stage.isEnd(mob);
        this.clothes.setAccessories(start);
        this.clothes.setSteel(steel);
        this.clothes.setGifts(Boon.PAULDRONS.in(mob), Boon.KNEES.in(mob), Boon.BOOTS.in(mob));
        this.crossbow.steel = steel;
        this.arm.setSteel(steel);
        if (start) {
            this.clothes.pose(body, Math.min(1.0F, limbSwingAmount), ageInTicks, 0.0F);
            this.clothes.render(pose, buffers, light, overlay);
            return;
        }
        float eye = skeleton.mutantrework$flag(ReworkedSkeleton.EYE) ? 1.0F : 0.0F;
        // Al descubrir al jugador prende de golpe
        if (mob.getAnimation() == SkeletonAnimations.DETECT) {
            float t = mob.getAnimationTick() + partialTick;
            eye *= t < 9.0F ? 0.0F : t < 13.0F ? (t - 9.0F) * 0.45F : Math.max(1.0F, 1.8F - (t - 13.0F) * 0.08F);
        }
        eye *= Camouflage.eye(mob, skeleton, partialTick);
        this.clothes.pose(body, Math.min(1.0F, limbSwingAmount), ageInTicks, Math.min(eye, 1.4F));
        this.clothes.render(pose, buffers, light, overlay);
        if (skeleton.mutantrework$lift(partialTick) > 0.05F && skeleton.mutantrework$camo(partialTick) <= 0.0F && !ShaderCompat.isShadowPass()) this.thrust(pose, buffers, ageInTicks);
        if (eye > 0.0F) this.flame(pose, Camouflage.raw(buffers), mob, eye, ageInTicks, partialTick);

        if (skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_ARM)) {
            pose.pushPose();
            for (ModelPart part : body.armChain(1)) part.translateAndRotate(pose);
            pose.translate(0.0F, 0.75F, 0.0F);
            this.arm.pose(-0.35F, 0.0F, false);
            this.arm.render(pose, buffers, light, overlay, new Quaternionf().rotationX(Mth.HALF_PI));
            pose.popPose();
            return;
        }
        if (skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_AXE)) {
            pose.pushPose();
            for (ModelPart part : body.armChain(0)) part.translateAndRotate(pose);
            pose.translate(0.0F, 0.75F, 0.0F);
            pose.mulPose(Axis.XP.rotationDegrees(-12.0F));
            pose.scale(0.95F, 0.95F, 0.95F);
            int look = (((Staged) mob).mutantrework$traits() & ReworkedSkeleton.ROBOT_AXE) != 0 ? Gear.ROBOT : Stage.END.ordinal();
            this.axe.setLook(look);
            this.axe.renderAxe(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ZombieGearModel.texture(look))), light, overlay, -1);
            this.axe.renderAxe(pose, buffers.getBuffer(RenderType.eyes(ZombieGearModel.glow(look))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
        }
        this.crossbow.pose(body.draw, body.loaded);
        this.crossbow.renderInHand(pose, buffers, light, overlay, body.armChain(body.hand), body.weaponTurn(), body.arrowColor, body.arrowGlow);
    }

    /** Chorros de las botas, dos por pie. */
    private void thrust(PoseStack pose, MultiBufferSource buffers, float age) {
        PoseStack.Pose raw = new PoseStack().last();
        VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            for (ModelPart part : this.clothes.rig.shinChain(i)) part.translateAndRotate(pose);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 from = new Vec3(pose.last().pose().transformPosition(new Vector3f(side * 0.25F, 0.76F, 0.12F)));
                Vec3 dir = new Vec3(pose.last().pose().transformDirection(new Vector3f(0.0F, 1.0F, 0.0F)));
                float length = 1.0F + 0.25F * Mth.sin(age * 3.7F + i * 2.0F + side);
                Shapes.beam(raw, buffer, from, from.add(dir.scale(length)), 0.38F, 0.05F, VfxDraw.color(Vfx.CREEPER_CHARGED, 0.9F), VfxDraw.color(Vfx.CREEPER_CHARGED, 0.0F));
                Shapes.beam(raw, buffer, from, from.add(dir.scale(length * 0.55F)), 0.18F, 0.02F, VfxDraw.color(0xFFFFFF, 1.0F), VfxDraw.color(0xD8F4FF, 0.0F));
            }
            pose.popPose();
        }
    }

    /** Llama que sube desde el ojo. Mira siempre a la camara y se tumba al moverse. */
    private void flame(PoseStack pose, MultiBufferSource buffers, MutantSkeleton mob, float size, float age, float partialTick) {
        pose.pushPose();
        for (ModelPart part : this.clothes.rig.headChain()) part.translateAndRotate(pose);
        ModelPart eye = this.clothes.eye;
        Vector3f at = pose.last().pose().transformPosition(new Vector3f(eye.x / 16.0F, eye.y / 16.0F, eye.z / 16.0F));
        Vector3f front = pose.last().pose().transformDirection(new Vector3f(0.0F, 0.0F, -1.0F));
        pose.popPose();

        Quaternionf camera = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        Vector3f right = camera.transform(new Vector3f(1.0F, 0.0F, 0.0F));
        // Hacia el ojo de la camara, para que no se separe del punto celeste al acercarse
        Vector3f toCamera = new Vector3f(at).negate();
        if (toCamera.lengthSquared() < 1.0E-4F) return;
        toCamera.normalize();
        // Por delante del borde de la capucha, sin atravesar la cabeza vista desde atras
        at.add(toCamera.mul(0.4F * Math.max(0.0F, front.dot(toCamera))));
        float height = size * (0.95F + 0.08F * Mth.sin(age * 0.7F));
        float half = size * 0.24F;
        Vector3f up = new Vector3f(0.0F, height, 0.0F).sub((float) mob.getDeltaMovement().x * 1.6F, 0.0F, (float) mob.getDeltaMovement().z * 1.6F);
        Vector3f base = new Vector3f(at).sub(0.0F, height * 0.1F, 0.0F);
        float u = (float) (Mth.floor(age * 0.6F) % FRAMES) / FRAMES;
        PoseStack flat = new PoseStack();
        VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(FLAME));
        corner(flat.last(), buffer, base, right, -half, u, 1.0F);
        corner(flat.last(), buffer, base, right, half, u + 1.0F / FRAMES, 1.0F);
        base.add(up);
        corner(flat.last(), buffer, base, right, half, u + 1.0F / FRAMES, 0.0F);
        corner(flat.last(), buffer, base, right, -half, u, 0.0F);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, Vector3f right, float side, float u, float v) {
        buffer.addVertex(pose, at.x + right.x * side, at.y + right.y * side, at.z + right.z * side).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
