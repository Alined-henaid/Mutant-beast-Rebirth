package com.mutantrework.client.creeper;

import com.mutantrework.coop.Boon;
import com.mutantrework.stage.Stage;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.client.model.MutantCreeperModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Robot bajo la piel, placas y equipo militar del creeper mutante. */
public final class CreeperBodyLayer extends RenderLayer<MutantCreeper, MutantCreeperModel> {
    /** Cuando la piel ya no tapa lo que sobresale. */
    private static final float BARE = 1.75F;
    private static final int PETALS = 4;
    private static final int LIDS = 6;

    private final CreeperRig robot;
    private final CreeperRig gear;
    /** Casco y rodilleras que le traen los zombies. */
    private final CreeperRig armor;
    private final Map<String, Node> nodes = new HashMap<>();

    private final ModelPart core;
    private final ModelPart[] petals = new ModelPart[PETALS];
    private final ModelPart[] plates = new ModelPart[4];
    private final ModelPart back;
    private final ModelPart[] lids = new ModelPart[LIDS];
    private final ModelPart launcher;
    private final ModelPart rod;
    private final ModelPart[] hoses;
    private final ModelPart[] eyes;
    private final ModelPart nut;
    private final ModelPart hatch;
    private final ModelPart sword;
    private final ModelPart pack;
    private final ModelPart flap;
    private final ModelPart antenna;

    private enum Group {
        CHEST, BACK, LEGS, HEAD, EYE, JET, PLATE
    }

    /** Camino de huesos hasta un cubo, para saltarse los ocultos al dibujar el brillo. */
    private record Node(ModelPart[] chain, Group group, int depth) {
        boolean hidden() {
            for (ModelPart part : this.chain) if (!part.visible) return true;
            return false;
        }
    }

    public CreeperBodyLayer(RenderLayerParent<MutantCreeper, MutantCreeperModel> parent, EntityModelSet models) {
        super(parent);
        ((PosableCreeper) parent.getModel()).mutantrework$rig().main = true;
        this.robot = new CreeperRig(models.bakeLayer(CreeperModels.ROBOT.layer).getChild("pelvis"));
        this.gear = new CreeperRig(models.bakeLayer(CreeperModels.GEAR.layer).getChild("pelvis"));
        this.armor = new CreeperRig(models.bakeLayer(CreeperModels.ARMOR.layer).getChild("pelvis"));
        ModelPart body = this.robot.body;
        this.core = body.getChild("core");
        for (int i = 0; i < PETALS; i++) this.petals[i] = body.getChild("petal" + i);
        for (int i = 0; i < 4; i++) this.plates[i] = body.getChild("plate" + i);
        this.back = body.getChild("late_back");
        for (int i = 0; i < LIDS; i++) this.lids[i] = this.back.getChild("tubes").getChild("lid" + i);
        this.launcher = this.back.getChild("launcher");
        this.rod = this.robot.neck.getChild("rod");
        this.hoses = new ModelPart[]{this.robot.neck.getChild("hose0"), this.robot.neck.getChild("hose1")};
        ModelPart head = this.robot.head;
        this.eyes = new ModelPart[]{head.getChild("eye0"), head.getChild("eye1")};
        this.nut = head.getChild("late_nut");
        this.hatch = head.getChild("late_hatch");
        this.sword = head.getChild("sword");
        this.pack = this.gear.body.getChild("pack");
        this.flap = this.pack.getChild("flap");
        this.antenna = this.gear.head.getChild("antenna");
        this.robot.pelvis.visit(new PoseStack(), (pose, path, index, cube) -> {
            if (!this.nodes.containsKey(path)) this.nodes.put(path, this.node(path));
        });
    }

    private Node node(String path) {
        String[] names = path.isEmpty() ? new String[0] : path.substring(1).split("/");
        ModelPart[] chain = new ModelPart[names.length + 1];
        chain[0] = this.robot.pelvis;
        for (int i = 0; i < names.length; i++) chain[i + 1] = chain[i].getChild(names[i]);
        Group group = path.contains("plate") ? Group.PLATE : path.contains("jet") ? Group.JET : path.contains("eye") ? Group.EYE
                : path.contains("_leg") ? Group.LEGS : path.contains("neck") ? Group.HEAD : path.contains("late_back") ? Group.BACK : Group.CHEST;
        return new Node(chain, group, names.length);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, MutantCreeper mob, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ReworkedCreeper creeper = ReworkedCreeper.of(mob);
        int phase = creeper.mutantrework$phase();
        if (phase == 0 || mob.isInvisible()) return;
        CreeperRig rig = ((PosableCreeper) this.getParentModel()).mutantrework$rig();
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(mob.hurtTime > 0 && mob.deathTime == 0));
        boolean end = Stage.isEnd(mob);
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(CreeperModels.texture(end)));
        if (phase < 3 && mob.deathTime == 0) {
            this.gear.copyFrom(rig);
            this.wear(rig, ageInTicks, limbSwingAmount);
            this.gear.head.visible = !rig.headless && !Boon.HELMET.in(mob);
            boolean pads = !Boon.GREAVES.in(mob);
            for (int i = 0; i < 2; i++) {
                this.gear.frontFore[i].getChild("pad").visible = pads;
                this.gear.backFore[i].getChild("pad").visible = pads;
            }
            this.gear.pelvis.render(pose, solid, light, overlay);
        }
        boolean helmet = Boon.HELMET.in(mob) && !rig.headless;
        boolean greaves = Boon.GREAVES.in(mob);
        if ((helmet || greaves) && mob.deathTime == 0) {
            this.armor.copyFrom(rig);
            this.armor.head.visible = helmet;
            for (int i = 0; i < 2; i++) this.armor.front[i].visible = this.armor.back[i].visible = greaves;
            this.armor.pelvis.render(pose, solid, light, overlay);
            this.armor.pelvis.render(pose, buffers.getBuffer(RenderType.eyes(CreeperModels.glow(end))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            solid = buffers.getBuffer(RenderType.entityCutoutNoCull(CreeperModels.texture(end)));
        }
        if (rig.torn > 0.0F) {
            this.robot.copyFrom(rig);
            this.assemble(rig, creeper, mob, ageInTicks, limbSwing);
            this.robot.head.visible = !rig.headless;
            this.robot.pelvis.render(pose, solid, light, overlay);
            this.glow(pose, buffers.getBuffer(RenderType.eyes(CreeperModels.glow(end))), rig, mob, ageInTicks);
        }
        if (phase < 3 && !rig.headless && !helmet) this.lamp(pose, buffers, end, ageInTicks);
        OrbitShields.render(pose, buffers, light, mob, partialTick);
        if (rig.burning) embers(pose, buffers, rig, ageInTicks);
    }

    private void wear(CreeperRig rig, float ageInTicks, float limbSwingAmount) {
        this.flap.xRot = -1.9F * rig.lids;
        float sway = Mth.sin(ageInTicks * 0.9F) * (0.03F + 0.12F * Math.min(1.0F, limbSwingAmount));
        this.antenna.xRot = sway;
        this.antenna.yRot = Mth.cos(ageInTicks * 0.7F) * 0.04F;
        // La pata rota pierde su bota
        this.gear.front[0].visible = rig.torn < 0.6F;
        this.gear.body.getChild("strap1").visible = rig.torn < 0.6F;
    }

    /** Recta hacia el objetivo aunque se mueva la pieza de la que sale. {@code z}: su sitio ya desplegada. */
    private static void aimGun(ModelPart gun, CreeperRig rig, ModelPart parent, float z, float spin) {
        gun.visible = rig.guns > 0.02F;
        if (!gun.visible) return;
        gun.zScale = Math.max(0.05F, rig.guns);
        gun.z = z + 8.0F * (1.0F - rig.guns);
        gun.xRot = rig.gunPitch - rig.pelvis.xRot - parent.xRot;
        gun.yRot = -parent.yRot;
        gun.zRot = -parent.zRot;
        gun.getChild("barrels").zRot = rig.firing ? spin * 1.3F : 0.0F;
    }

    private void assemble(CreeperRig rig, ReworkedCreeper creeper, MutantCreeper mob, float ageInTicks, float limbSwing) {
        boolean bare = rig.torn >= BARE;
        boolean half = rig.torn > 0.6F;
        float life = mob.getHealth() / mob.getMaxHealth();
        this.robot.pelvis.getChild("late_hips").visible = bare;
        this.back.visible = bare;
        this.robot.head.getChild("late_brow").visible = bare;
        this.robot.head.getChild("late_jaw").visible = bare;
        this.robot.head.getChild("brow").visible = half;
        this.nut.visible = bare && mob.deathTime < 40;
        for (int i = 0; i < 2; i++) {
            boolean out = bare || i == 0 && half;
            this.robot.front[i].getChild(i == 0 ? "ram" : "late_ram").visible = out;
            this.robot.frontFore[i].getChild(i == 0 ? "shin" : "late_shin").visible = out;
            this.robot.back[i].getChild("late_ram").visible = bare;
            this.robot.backFore[i].getChild("late_shin").visible = bare;
            float spin = i == 0 ? ageInTicks : -ageInTicks;
            aimGun(this.robot.front[i].getChild("gun"), rig, rig.front[i], -6.0F, spin);
            aimGun(this.robot.body.getChild("gun" + i), rig, rig.body, -2.0F, -spin);
            // Los engranajes giran al andar
            float turn = limbSwing * (i == 0 ? 0.9F : -0.9F);
            this.robot.frontFore[i].getChild("gear").visible = out;
            this.robot.frontFore[i].getChild("gear").xRot = turn;
            this.robot.backFore[i].getChild("gear").visible = bare;
            this.robot.backFore[i].getChild("gear").xRot = -turn;
        }

        float speed = life < 0.4F ? 0.22F : 0.09F;
        this.core.yRot = ageInTicks * speed;
        this.core.xRot = 0.5F + ageInTicks * speed * 0.6F;
        this.core.xScale = this.core.yScale = this.core.zScale = 1.0F + 0.15F * beat(ageInTicks, life) + 0.25F * Math.max(0.0F, rig.powerChest - 1.0F);
        // Rendija para que siempre se vea el nucleo
        float open = 0.35F + 1.75F * rig.chest;
        for (int i = 0; i < PETALS; i++) {
            this.petals[i].yRot = i % 2 == 0 ? open : -open;
            this.petals[i].xRot = (i < 2 ? -0.35F : 0.35F) * rig.chest;
        }
        for (int i = 0; i < 4; i++) this.plate(this.plates[i], i, creeper.mutantrework$plate(i), rig);

        for (int i = 0; i < LIDS; i++) this.lids[i].xRot = -1.8F * Mth.clamp(rig.lids * 1.6F - i * 0.1F, 0.0F, 1.0F);
        this.launcher.zRot = creeper.mutantrework$action() == com.mutantrework.creeper.CreeperAction.DRILL ? ageInTicks * 0.8F : 0.0F;

        this.rod.yScale = Math.max(0.12F, (8.0F + rig.stretch) / 8.0F);
        for (int i = 0; i < 2; i++) {
            this.hoses[i].yScale = Math.max(0.2F, (10.0F + rig.stretch) / 10.0F);
            this.hoses[i].zRot = Mth.sin(ageInTicks * 1.7F + i * 2.0F) * 0.03F;
        }
        // Lentes que buscan y enfocan
        float look = Mth.sin(ageInTicks * 0.13F) * 0.3F;
        boolean aiming = mob.isAggressive();
        for (int i = 0; i < 2; i++) {
            this.eyes[i].x = (i == 0 ? -2.5F : 2.5F) + (aiming ? 0.0F : look);
            float focus = aiming ? 0.85F + 0.06F * Mth.sin(ageInTicks * 0.6F) : 1.0F;
            this.eyes[i].xScale = this.eyes[i].zScale = focus;
        }
        this.nut.zRot = ageInTicks * 0.25F * (Mth.sin(ageInTicks * 0.05F) > 0.0F ? 1.0F : 0.2F);
        this.sword.visible = rig.sword > 0.02F;
        this.sword.yScale = Math.max(0.05F, rig.sword);
        this.hatch.visible = bare;
        this.hatch.xRot = -2.0F * rig.sword;
    }

    /** Cada placa se despliega desde dentro y encaja, una tras otra. */
    private void plate(ModelPart plate, int side, int stage, CreeperRig rig) {
        float t = rig.plates < 0.0F && rig.burning ? -1.0F : rig.plates;
        boolean unfolding = rig.plates >= 0.0F || rig.burning && rig.torn <= 1.0F;
        float size = 1.0F;
        if (unfolding) {
            float part = Mth.clamp((t - side * 4.0F) / 4.0F, 0.0F, 1.0F);
            size = part < 0.7F ? part / 0.7F * 1.25F : Mth.lerp((part - 0.7F) / 0.3F, 1.25F, 1.0F);
        }
        plate.visible = stage > 0 && size > 0.01F;
        plate.xScale = plate.yScale = plate.zScale = size;
        plate.xRot = side == ReworkedCreeper.CHEST ? -1.9F * rig.chest : 0.0F;
        plate.getChild("crack1").visible = stage < 3;
        plate.getChild("crack2").visible = stage < 2;
    }

    /** Latido del nucleo: de uno a tres por segundo segun la vida. */
    static float beat(float ageInTicks, float life) {
        float period = Mth.lerp(Mth.clamp(life / 0.75F, 0.0F, 1.0F), 7.0F, 20.0F);
        return pulse(ageInTicks / period);
    }

    private static float pulse(float cycles) {
        float t = Mth.frac(cycles);
        return t < 0.15F ? t / 0.15F : (1.0F - t) / 0.85F;
    }

    /** Las luces laten alejandose del nucleo. Parpadean en la zona golpeada y se apagan al morir. */
    private void glow(PoseStack pose, VertexConsumer buffer, CreeperRig rig, MutantCreeper mob, float ageInTicks) {
        float life = mob.getHealth() / mob.getMaxHealth();
        float period = Mth.lerp(Mth.clamp(life / 0.75F, 0.0F, 1.0F), 7.0F, 20.0F);
        float fail = mob.hurtTime > 6 && VfxConfig.FLASHES.get() ? 0.25F : 1.0F;
        boolean blind = life < 0.15F && Mth.sin(ageInTicks * 0.9F) + Mth.sin(ageInTicks * 0.37F) > 0.4F;
        this.robot.pelvis.visit(pose, (at, path, index, cube) -> {
            Node node = this.nodes.get(path);
            if (node == null || node.hidden()) return;
            float wave = pulse(ageInTicks / period - node.depth * 0.12F);
            float power = switch (node.group) {
                case CHEST -> 0.45F + 0.4F * wave + rig.powerChest * 0.5F;
                case BACK -> 0.3F + 0.4F * wave + rig.powerBack * 0.6F;
                case LEGS -> 0.3F + 0.5F * wave + rig.powerLegs * 0.6F;
                case HEAD -> 0.4F + 0.45F * wave + rig.powerHead * 0.5F;
                case EYE -> path.endsWith("eye0") && (blind || rig.torn < 1.3F) ? 0.0F : 1.0F;
                case JET -> rig.jets;
                case PLATE -> 0.6F + 0.4F * wave;
            };
            // Al morir se apagan de fuera hacia dentro
            if (path.endsWith("/core")) power = Math.max(power, 0.9F);
            else power *= Mth.clamp(rig.lights * 6.0F - node.depth + 1.0F, 0.0F, 1.0F) * fail;
            int shade = Mth.clamp((int) (power * 255.0F), 0, 255);
            if (shade > 6) cube.compile(at, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | shade * 0x010101);
        });
    }

    /** Luz roja en la punta de la antena. */
    private void lamp(PoseStack pose, MultiBufferSource buffers, boolean end, float ageInTicks) {
        if (Mth.frac(ageInTicks / 24.0F) > 0.35F) return;
        pose.pushPose();
        for (ModelPart bone : this.gear.headChain()) bone.translateAndRotate(pose);
        this.antenna.render(pose, buffers.getBuffer(RenderType.eyes(CreeperModels.glow(end))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** Borde de la piel que arde. Los puntos ya estan en coordenadas de camara. */
    private static void embers(PoseStack pose, MultiBufferSource buffers, CreeperRig rig, float ageInTicks) {
        VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
        PoseStack.Pose raw = new PoseStack().last();
        int hot = VfxDraw.color(Mth.sin(ageInTicks * 1.5F) > 0.0F ? 0xFF8A2A : 0xFF5A1A, 1.0F);
        for (int i = 0; i + 2 < rig.embers.size(); i += 3) {
            VfxDraw.vertex(raw, buffer, rig.embers.getFloat(i), rig.embers.getFloat(i + 1), rig.embers.getFloat(i + 2), 0.5F, 0.5F, hot);
        }
    }
}
