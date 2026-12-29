package com.mutantrework.client.zombie;

import com.mutantrework.zombie.ZombieAnimations;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.client.vfx.ShaderCompat;
import org.joml.Quaternionf;
import com.mutantrework.coop.Boon;
import com.mutantrework.client.skeleton.ArmModel;
import com.mutantrework.entity.ZombieRock;
import net.minecraft.resources.ResourceLocation;
import com.mutantrework.stage.Stage;
import com.mutantrework.zombie.Gear;
import com.mutantrework.zombie.ReworkedZombie;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.client.model.MutantZombieModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.Map;

/** Armadura, hacha y escombro que lleva el zombie mutante, con su misma postura. */
public class ZombieGearLayer extends RenderLayer<MutantZombie, MutantZombieModel> {
    private final Map<Gear, ZombieGearModel> models = new EnumMap<>(Gear.class);
    private final BlockRenderDispatcher blocks;
    /** Brazo de un esqueleto, en la espalda. */
    private final ArmModel turret;
    private final ZombieGearModel cannon;
    private final ZombieGearModel shield;

    public ZombieGearLayer(RenderLayerParent<MutantZombie, MutantZombieModel> parent, EntityModelSet models,
                           BlockRenderDispatcher blocks) {
        super(parent);
        for (Gear gear : Gear.values()) this.models.put(gear, new ZombieGearModel(models, gear));
        this.blocks = blocks;
        this.turret = new ArmModel(models);
        this.cannon = new ZombieGearModel(models, ZombieGearModel.CANNON);
        this.shield = new ZombieGearModel(models, ZombieGearModel.SHIELD);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, MutantZombie zombie, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (zombie.isInvisible()) return;
        ReworkedZombie reworked = ReworkedZombie.of(zombie);
        ZombieRig body = ((PosableModel) this.getParentModel()).mutantrework$rig();
        int worn = reworked.mutantrework$shownGear();
        if (worn != 0) {
            boolean vanishing = zombie.vanishTime > 0;
            float alpha = vanishing ? 1.0F - (zombie.vanishTime + partialTick) / 100.0F * 0.6F : 1.0F;
            int overlay = LivingEntityRenderer.getOverlayCoords(zombie, 0.0F);
            int look = Gear.look(zombie);
            int color = FastColor.ARGB32.colorFromFloat(Mth.clamp(alpha, 0.0F, 1.0F), 1.0F, 1.0F, 1.0F);
            float heat = (0.88F + 0.12F * Mth.sin(ageInTicks * 0.15F)) * (vanishing ? alpha * 0.5F : 1.0F);
            int glow = FastColor.ARGB32.colorFromFloat(1.0F, heat, heat, heat);
            for (Gear gear : Gear.values()) {
                if (!gear.in(worn)) continue;
                ZombieGearModel model = this.models.get(gear);
                model.setLook(look);
                model.copyPose(body);
                draw(model, look, vanishing, pose, buffers, light, overlay, color, glow);
            }
        }
        if (Gear.CHEST.in(worn) && Stage.isEnd(zombie) && Gear.look(zombie) != Gear.ROBOT && zombie.vanishTime == 0 && ReworkConfig.ZOMBIE_BACK_FIRE.get() && !ShaderCompat.isShadowPass()) {
            BackFire.draw(pose, buffers, zombie, body, ageInTicks);
        }
        float time = zombie.getAnimation() == ZombieAnimations.BUSTER ? zombie.getAnimationTick() + partialTick : 0.0F;
        if (time > 0.0F) {
            this.cannon.setCannon(ZombiePoses.cannon(time), ZombiePoses.charge(time));
            this.cannon.copyPose(body);
            draw(this.cannon, Gear.ROBOT, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, -1, -1);
        }
        float shield = reworked.mutantrework$shield();
        if (shield > 0.0F && zombie.isAlive() && !ShaderCompat.isShadowPass()) {
            // De cian a naranja segun se gasta; parpadea al recibir un golpe
            int tint = VfxDraw.mix(0xFF7A2A, Vfx.CREEPER_CHARGED, shield * 1.4F);
            float power = 0.34F + 0.07F * Mth.sin(ageInTicks * 0.12F);
            this.shield.copyPose(body);
            this.shield.render(pose, buffers.getBuffer(VfxDraw.HEX), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(tint, power));
        }
        if (Boon.TURRET.in(zombie)) this.turret(pose, buffers, light, zombie, body, netHeadYaw, headPitch);
        if (!reworked.mutantrework$rockTop().isAir()) {
            pose.pushPose();
            body.pelvis().translateAndRotate(pose);
            body.waist().translateAndRotate(pose);
            body.chest().translateAndRotate(pose);
            body.arm2().translateAndRotate(pose);
            body.forearm2().translateAndRotate(pose);
            boolean big = Stage.isEnd(zombie);
            float size = big ? 0.85F * ZombieRock.BIG_SCALE : 0.85F;
            pose.translate(0.0F, big ? 2.0F : 1.65F, -0.2F);
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
            pose.scale(size, size, size);
            RockRenderer.draw(this.blocks, reworked.mutantrework$rockTop(), reworked.mutantrework$rockBase(), pose, buffers, light);
            pose.popPose();
        }
    }

    private static void draw(ZombieGearModel model, int look, boolean vanishing, PoseStack pose, MultiBufferSource buffers, int light,
                             int overlay, int color, int glow) {
        ResourceLocation texture = ZombieGearModel.texture(look);
        model.render(pose, buffers.getBuffer(vanishing ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture)),
                light, overlay, color);
        ResourceLocation hot = ZombieGearModel.glow(look);
        if (hot != null) model.render(pose, buffers.getBuffer(RenderType.eyes(hot)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glow);
    }

    /** De pie sobre el hombro izquierdo, mirando a donde mira el zombie. */
    private void turret(PoseStack pose, MultiBufferSource buffers, int light, MutantZombie zombie, ZombieRig body, float yaw, float pitch) {
        pose.pushPose();
        body.pelvis().translateAndRotate(pose);
        body.waist().translateAndRotate(pose);
        body.chest().translateAndRotate(pose);
        pose.translate(0.45F, -0.55F, 0.45F);
        // Deshace la inclinacion del cuerpo encorvado
        pose.mulPose(Axis.XP.rotation(-body.pelvis().xRot - body.waist().xRot - body.chest().xRot));
        pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(yaw, -60.0F, 60.0F)));
        pose.scale(0.85F, 0.85F, 0.85F);
        Quaternionf base = new Quaternionf().rotationZYX(0.0F, 0.0F, Mth.PI - 0.35F);
        pose.mulPose(base);
        this.turret.setSteel(true);
        this.turret.pose(0.6F, 1.0F, true);
        this.turret.render(pose, buffers, light, LivingEntityRenderer.getOverlayCoords(zombie, 0.0F), this.turret.aimed(base, pitch * Mth.DEG_TO_RAD));
        pose.popPose();
    }
}
