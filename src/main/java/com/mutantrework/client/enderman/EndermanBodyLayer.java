package com.mutantrework.client.enderman;

import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.EndermanDeath;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;

import static com.mutantrework.client.creeper.CreeperPoses.key;

/** Lava en las manos, vacio en la boca, copias de color, imagenes residuales y cristal del Enderman mutante. */
public final class EndermanBodyLayer extends RenderLayer<MutantEnderman, EntityModel<MutantEnderman>> {
    private static final RenderType VEINS = RenderType.entityTranslucentEmissive(MutantRework.id("textures/entity/enderman_veins.png"));
    private static final RenderType PIXELS = RenderType.entityTranslucentEmissive(MutantRework.id("textures/entity/enderman_pixels.png"));
    private static final int[] SPLIT = {0xFF2038, 0x20FF60, 0x2858FF};
    private static final int GHOSTS = 6;
    private static final float GHOST_EVERY = 3.0F;
    private static final float GHOST_LIFE = 16.0F;

    private final EndermanCrest crest = new EndermanCrest();

    public EndermanBodyLayer(RenderLayerParent<MutantEnderman, EntityModel<MutantEnderman>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, MutantEnderman mob, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ReworkedEnderman enderman = ReworkedEnderman.of(mob);
        if (Stage.isEnd(mob) && !mob.isInvisible() && mob.deathTime < EndermanDeath.SNAP && this.getParentModel() instanceof PosableEnderman shape) {
            EndermanRig rig = shape.mutantrework$rig();
            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(mob.hurtTime > 0));
            this.crest.render(rig, pose, buffers, light, overlay, ageInTicks);
            // Las venas no se le apagan nunca
            if (!ShaderCompat.isShadowPass()) {
                rig.pelvis.render(pose, buffers.getBuffer(VEINS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        VfxDraw.color(Vfx.ENDERMAN, 0.4F + 0.25F * Mth.sin(ageInTicks * 0.12F)));
            }
        }
        if (!enderman.mutantrework$has(ReworkedEnderman.ACTIVE) || mob.isInvisible() || ShaderCompat.isShadowPass()
                || !(this.getParentModel() instanceof PosableEnderman model)) return;
        EndermanRig rig = model.mutantrework$rig();
        EndermanMemory memory = EndermanMemory.of(mob);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        // La pila de las entidades parte de la camara sin girar: lo que se dibuja en el mundo usa una vacia
        PoseStack world = new PoseStack();
        Vec3[] face = this.remember(rig, memory, pose, camera, ageInTicks);

        if (mob.deathTime > 0) {
            this.dying(rig, pose, buffers, mob.deathTime + partialTick, ageInTicks);
            return;
        }
        EndermanAction action = enderman.mutantrework$action();
        float t = enderman.mutantrework$actionTick() + partialTick;
        boolean mirage = enderman.mutantrework$has(ReworkedEnderman.MIRAGE);
        this.ghosts(rig, memory, mob, world, buffers, camera, mirage, partialTick, ageInTicks);
        if (enderman.mutantrework$has(ReworkedEnderman.SHIELDED)) this.coat(rig, pose, buffers, ageInTicks);

        switch (action) {
            case FIST -> {
                int arm = enderman.mutantrework$arm();
                float power = key(t, 0, 0, 10, 1, 18, 1, 26, 0);
                this.lava(rig, arm, pose, buffers, power, key(t, 4, 0, 11, 1, 18, 1, 26, 0));
                if (t > 8.0F && t < 18.0F && memory.hands[arm] != null) memory.fist.push(memory.hands[arm], ageInTicks);
            }
            case PORTALS -> {
                for (int i = 0; i < 4; i++) this.lava(rig, i, pose, buffers, key(t, 0, 0, 8, 1, 74, 1, 84, 0), 0.0F);
                for (int i = 0; i < 5; i++) {
                    float punch = EndermanPoses.punch(t, i);
                    if (punch > 0.05F) this.handPortal(rig, i % 4, pose, world, buffers, punch, ageInTicks);
                }
            }
            case CHAINS -> {
                float lit = key(t, 0, 0, 8, 1, 184, 1, 194, 0);
                for (int i = 0; i < 4; i++) {
                    if (!enderman.mutantrework$has(ReworkedEnderman.SPENT << i)) this.lava(rig, i, pose, buffers, lit, lit);
                }
            }
            case KINESIS -> {
                float lit = key(t, 0, 0, EndermanAction.KINESIS_FIRE, 1, EndermanAction.KINESIS_FIRE + 8, 0);
                for (int i = 0; i < 4; i++) this.lava(rig, i, pose, buffers, i == 0 && t > EndermanAction.KINESIS_FIRE ? 1.0F : lit, lit * 0.6F);
            }
            case KIDNAP -> {
                float open = key(t, 4, 0, 10, 1, EndermanAction.KIDNAP_GRAB + 12, 1, EndermanAction.KIDNAP_GRAB + 18, 0);
                if (open > 0.05F) this.handPortal(rig, 0, pose, world, buffers, open * 1.3F, ageInTicks);
            }
            case IMPOSTOR -> this.lava(rig, 0, pose, buffers, key(t, 0, 0, 10, 1, 24, 1, 36, 0), 0.3F);
            case ROAR -> this.roar(rig, memory, face, pose, world, buffers, t, ageInTicks);
            default -> {
            }
        }
        PoseStack.Pose base = world.last();
        memory.fist.draw(base, buffers.getBuffer(VfxDraw.BEAM), camera, ageInTicks, 1.3F, 0x4A0A78, 0.9F);
        memory.fist.draw(base, buffers.getBuffer(VfxDraw.BEAM), camera, ageInTicks, 0.8F, Vfx.ENDERMAN, 1.0F);
        memory.fist.draw(base, buffers.getBuffer(VfxDraw.BEAM), camera, ageInTicks, 0.35F, 0xFFF0FF, 1.0F);

        boolean screaming = action == EndermanAction.ROAR && t >= EndermanAction.ROAR_SCREAM && t < EndermanAction.ROAR_END;
        for (int i = 0; i < 2; i++) {
            if (mirage || screaming) {
                // Gritando suben temblando; en las imagenes residuales quedan detras
                double lift = screaming ? 0.35 + 0.2 * Mth.sin(ageInTicks * 1.7F + i) : 0.0;
                memory.eyes[i].push(face[2 + i].add(camera).add(0.0, lift, 0.0), ageInTicks);
            }
            memory.eyes[i].draw(base, buffers.getBuffer(VfxDraw.BEAM), camera, ageInTicks, 0.3F, Vfx.VOID, 0.9F);
        }
    }

    /** Devuelve boca, frente de la boca y los dos ojos, respecto a la camara. */
    private Vec3[] remember(EndermanRig rig, EndermanMemory memory, PoseStack pose, Vec3 camera, float age) {
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            rig.toHand(pose, i);
            memory.hands[i] = EndermanRig.point(pose, 0.0F, 4.0F, 0.0F).add(camera);
            pose.popPose();
        }
        pose.pushPose();
        rig.toHead(pose);
        Vec3[] face = {EndermanRig.point(pose, 0.0F, 3.0F, -4.0F), EndermanRig.point(pose, 0.0F, 3.0F, -9.0F),
                EndermanRig.point(pose, -2.6F, -0.5F, -8.6F), EndermanRig.point(pose, 2.6F, -0.5F, -8.6F)};
        pose.popPose();
        memory.mouth = face[0].add(camera);
        memory.front = face[1].add(camera);
        return face;
    }

    /** Grietas de lava: primero la mano y luego hasta el codo. */
    private void lava(EndermanRig rig, int index, PoseStack pose, MultiBufferSource buffers, float hand, float elbow) {
        if (hand <= 0.02F) return;
        EndermanRig.Arm arm = rig.arms[index];
        if (!arm.arm.visible) return;
        pose.pushPose();
        rig.toChest(pose);
        arm.arm.translateAndRotate(pose);
        if (elbow > 0.02F) {
            arm.fore.render(pose, buffers.getBuffer(VEINS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(Vfx.ENDERMAN, elbow));
        }
        arm.fore.translateAndRotate(pose);
        arm.hand.render(pose, buffers.getBuffer(VfxDraw.SOLID), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(0x9A1CF0, 0.75F * hand));
        arm.hand.render(pose, buffers.getBuffer(VEINS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(0xFFE6FF, hand));
        pose.popPose();
    }

    /** Portal pequeno en el que mete la mano. */
    private void handPortal(EndermanRig rig, int arm, PoseStack pose, PoseStack world, MultiBufferSource buffers, float open, float age) {
        pose.pushPose();
        rig.toHand(pose, arm);
        Vec3 center = EndermanRig.point(pose, 0.0F, 0.0F, 0.0F);
        Vec3 x = EndermanRig.point(pose, 16.0F, 0.0F, 0.0F).subtract(center);
        Vec3 z = EndermanRig.point(pose, 0.0F, 0.0F, 16.0F).subtract(center);
        pose.popPose();
        Shapes.hole(world.last(), buffers, center, x.scale(0.5 * open), z.scale(0.5 * open), age, arm, Vfx.ENDERMAN, 1.0F);
    }

    /** Capa de pixeles de la invulnerabilidad: cambia a saltos. */
    private void coat(EndermanRig rig, PoseStack pose, MultiBufferSource buffers, float age) {
        int step = (int) (age / 3.0F);
        int rgb = step % 3 == 0 ? Vfx.VOID : step % 3 == 1 ? Vfx.ENDERMAN : 0xA0A0B0;
        rig.pelvis.render(pose, buffers.getBuffer(PIXELS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(rgb, 0.85F));
        pose.pushPose();
        pose.translate(0.02F * Mth.sin(step * 2.1F), 0.0F, 0.02F * Mth.cos(step * 1.7F));
        rig.pelvis.render(pose, buffers.getBuffer(PIXELS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(Vfx.ENDERMAN, 0.4F));
        pose.popPose();
    }

    private void roar(EndermanRig rig, EndermanMemory memory, Vec3[] face, PoseStack pose, PoseStack world, MultiBufferSource buffers, float t, float age) {
        // Venas de las manos a la garganta mientras coge aire
        float veins = key(t, 0, 0, 14, 1, EndermanAction.ROAR_SCREAM, 1, EndermanAction.ROAR_SCREAM + 6, 0.35F, EndermanAction.ROAR_END, 0.35F, EndermanAction.ROAR_END + 8, 0);
        for (int i = 0; i < 4; i++) this.lava(rig, i, pose, buffers, key(t, 0, 0, 6, 1, 20, 1, 30, 0.4F, EndermanAction.ROAR_END, 0.4F, EndermanAction.ROAR_END + 8, 0), veins);
        float body = veins * Mth.clamp((t - 8.0F) / 8.0F, 0.0F, 1.0F);
        if (body > 0.02F) {
            rig.pelvis.render(pose, buffers.getBuffer(VEINS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(Vfx.ENDERMAN, 0.75F * body));
        }

        if (t >= EndermanAction.ROAR_CUT && t < EndermanAction.ROAR_SCREAM + 1.0F) {
            // El corte que cruza la boca
            Vec3 side = face[1].cross(new Vec3(0.0, 1.0, 0.0));
            if (side.lengthSqr() > 1.0E-4) {
                side = side.normalize().scale(1.7 * key(t, EndermanAction.ROAR_CUT, 0.1F, EndermanAction.ROAR_CUT + 2, 1));
                for (int i = 0; i < 2; i++) {
                    int rgb = VfxDraw.color(i == 0 ? Vfx.ENDERMAN : 0xFFFFFF, 1.0F);
                    float wide = i == 0 ? 0.24F : 0.09F;
                    Vec3 at = face[1].scale(0.97);
                    Shapes.beam(world.last(), buffers.getBuffer(VfxDraw.BEAM), at, at.add(side), wide, 0.0F, rgb, rgb);
                    Shapes.beam(world.last(), buffers.getBuffer(VfxDraw.BEAM), at, at.subtract(side), wide, 0.0F, rgb, rgb);
                }
            }
        }
        float open = key(t, EndermanAction.ROAR_SCREAM, 0, EndermanAction.ROAR_SCREAM + 4, 0.5F, EndermanAction.ROAR_SCREAM + 9, 1, EndermanAction.ROAR_END - 1, 1, EndermanAction.ROAR_END + 2, 0);
        if (open <= 0.02F) return;
        this.split(rig, pose, buffers, 0.1F + 0.06F * Mth.sin(age * 4.7F), 0.4F, age);
        // Entre los dientes no hay garganta: hay vacio
        pose.pushPose();
        rig.toHead(pose);
        Vec3 center = EndermanRig.point(pose, 0.0F, 3.0F + 2.6F * open, -7.0F + 1.2F * open);
        Vec3 x = EndermanRig.point(pose, 4.2F, 3.0F + 2.6F * open, -7.0F + 1.2F * open).subtract(center);
        Vec3 y = EndermanRig.point(pose, 0.0F, 3.0F + 6.4F * open, -7.0F + 0.2F * open).subtract(center);
        pose.popPose();
        Shapes.hole(world.last(), buffers, center, x, y, age, 1.0F, Vfx.ENDERMAN, 1.0F);
    }

    /** Copias en rojo, verde y azul a los lados, como el cine 3D antiguo. */
    private void split(EndermanRig rig, PoseStack pose, MultiBufferSource buffers, float distance, float alpha, float age) {
        if (Math.abs(distance) < 0.005F) return;
        Vec3 right = new Vec3(Minecraft.getInstance().gameRenderer.getMainCamera().getLeftVector()).scale(-1.0);
        for (int i = 0; i < 3; i++) {
            double shift = (i - 1) * distance + 0.015 * Mth.sin(age * (3.1F + i));
            PoseStack moved = new PoseStack();
            moved.translate(right.x * shift, i == 1 ? distance * 0.25 : 0.0, right.z * shift);
            moved.mulPose(pose.last().pose());
            rig.pelvis.render(moved, buffers.getBuffer(VfxDraw.SOLID), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(SPLIT[i], alpha));
        }
    }

    private void dying(EndermanRig rig, PoseStack pose, MultiBufferSource buffers, float t, float age) {
        if (t < EndermanDeath.SNAP) {
            float apart = Mth.clamp((t - EndermanDeath.SPLIT) / (EndermanDeath.SNAP - EndermanDeath.SPLIT - 2.0F), 0.0F, 1.0F);
            float jitter = VfxConfig.FLASHES.get() ? 0.06F * Mth.sin(age * 5.3F) : 0.0F;
            if (apart > 0.0F) this.split(rig, pose, buffers, (0.5F + jitter) * apart * apart, 0.5F, age);
            return;
        }
        // Replica de cristal, quieta y con luz dentro
        float crack = Mth.clamp((t - EndermanDeath.BREAK + 6.0F) / 6.0F, 0.0F, 1.0F);
        rig.pelvis.render(pose, buffers.getBuffer(VfxDraw.SHADOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(0x7A2CC8, 0.72F));
        rig.pelvis.render(pose, buffers.getBuffer(PIXELS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(0xB060FF, 0.3F));
        rig.pelvis.render(pose, buffers.getBuffer(VEINS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, VfxDraw.color(0xD9A0FF, 0.2F + 0.8F * crack));
    }

    /** Imagenes residuales con su pose exacta. */
    private void ghosts(EndermanRig rig, EndermanMemory memory, MutantEnderman mob, PoseStack world, MultiBufferSource buffers, Vec3 camera,
                        boolean active, float partialTick, float age) {
        Iterator<EndermanMemory.Ghost> old = memory.ghosts.iterator();
        while (old.hasNext()) {
            float gone = age - old.next().time();
            if (gone > GHOST_LIFE || gone < 0.0F) old.remove();
        }
        Vec3 at = mob.getPosition(partialTick);
        float yaw = Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot);
        EndermanMemory.Ghost last = memory.ghosts.peekFirst();
        float[] now = null;
        if (active && (last == null || age - last.time() >= GHOST_EVERY && last.at().distanceToSqr(at) > 0.04)) {
            now = rig.save();
            memory.ghosts.addFirst(new EndermanMemory.Ghost(now, at, yaw, age));
            if (memory.ghosts.size() > GHOSTS) memory.ghosts.removeLast();
        }
        if (memory.ghosts.isEmpty()) return;
        if (now == null) now = rig.save();
        for (EndermanMemory.Ghost ghost : memory.ghosts) {
            // Encima del propio cuerpo solo ensuciaria
            if (ghost.at().distanceToSqr(at) < 0.3) continue;
            float gone = (age - ghost.time()) / GHOST_LIFE;
            rig.load(ghost.pose(), 1.0F);
            world.pushPose();
            world.translate(ghost.at().x - camera.x, ghost.at().y - camera.y, ghost.at().z - camera.z);
            world.mulPose(Axis.YP.rotationDegrees(180.0F - ghost.yaw()));
            world.scale(-1.0F, -1.0F, 1.0F);
            world.translate(0.0F, -1.501F, 0.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SHADOW);
            rig.pelvis.render(world, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    VfxDraw.color(VfxDraw.mix(0x10001A, Vfx.ENDERMAN, 0.15F + gone), 0.5F * (1.0F - gone)));
            world.popPose();
        }
        rig.load(now, 1.0F);
    }
}
