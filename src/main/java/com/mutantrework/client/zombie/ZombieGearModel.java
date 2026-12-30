package com.mutantrework.client.zombie;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.zombie.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * Una pieza de la armadura (o el hacha) con el mismo esqueleto que el zombie mutante, para copiarle la postura.
 * El comentario al final de cada {@code box} es su material: scripts/texturas_zombie.py lee este archivo, reparte
 * las coordenadas de textura y pinta. Tras cambiar un cubo hay que volver a ejecutarlo.
 */
public final class ZombieGearModel {
    private static final ResourceLocation[] TEXTURES = {MutantRework.id("textures/entity/zombie_gear_start.png"),
            MutantRework.id("textures/entity/zombie_gear.png"), MutantRework.id("textures/entity/zombie_gear_end.png"),
            MutantRework.id("textures/entity/zombie_gear_robot.png")};
    /** Solo las partes al rojo vivo, sobre negro. */
    private static final ResourceLocation[] GLOWS = {null, MutantRework.id("textures/entity/zombie_gear_glow.png"),
            MutantRework.id("textures/entity/zombie_gear_end_glow.png"), MutantRework.id("textures/entity/zombie_gear_robot_glow.png")};
    /** Adornos que la armadura de cuero no lleva. */
    private static final List<String> SPIKES = List.of("hornfalse", "horntrue", "spike0", "spike1", "spike2", "backfalse",
            "backtrue", "back0", "back1", "back2", "knee");
    /** Lo que solo lleva la armadura con el nucleo de energia. */
    private static final String ROBOTIC = "robotic";
    private static final int TEXTURE_SIZE = 256;
    /** Celda de la malla del escudo, en pixeles de modelo. */
    private static final int SHIELD_CELL = 7;
    public static final ModelLayerLocation CANNON = new ModelLayerLocation(MutantRework.id("zombie_gear"), "cannon");
    public static final ModelLayerLocation SHIELD = new ModelLayerLocation(MutantRework.id("zombie_gear"), "shield");

    private final ModelPart root;
    private final ZombieRig rig;

    public ZombieGearModel(EntityModelSet models, Gear gear) {
        this(models, layer(gear));
    }

    ZombieGearModel(EntityModelSet models, ModelLayerLocation layer) {
        this.root = models.bakeLayer(layer);
        this.rig = ZombieRig.of(this.root);
    }

    public static ResourceLocation texture(Stage stage) {
        return texture(stage.ordinal());
    }

    /** @param look como en {@link Gear#look} */
    public static ResourceLocation texture(int look) {
        return TEXTURES[look];
    }

    /** Nulo si nada brilla. */
    @Nullable
    public static ResourceLocation glow(Stage stage) {
        return glow(stage.ordinal());
    }

    @Nullable
    public static ResourceLocation glow(int look) {
        return GLOWS[look];
    }

    public void setStage(Stage stage) {
        this.setLook(stage.ordinal());
    }

    /** Llamar antes de dibujar: el mismo modelo sirve para todos los aspectos. */
    public void setLook(int look) {
        dress(this.root, look);
    }

    public static void dress(ModelPart root, int look) {
        boolean spiked = look != Stage.START.ordinal() && look != Gear.ROBOT;
        root.getAllParts().forEach(part -> {
            for (String name : SPIKES) if (part.hasChild(name)) part.getChild(name).visible = spiked;
            if (part.hasChild(ROBOTIC)) part.getChild(ROBOTIC).visible = look == Gear.ROBOT;
        });
    }

    /** Solo el canon: cuanto ha salido del antebrazo y cuanto lleva cargado, de 0 a 1. */
    void setCannon(float out, float charge) {
        ModelPart cannon = this.rig.forearm2().getChild("cannon");
        cannon.visible = out > 0.02F;
        cannon.xScale = cannon.zScale = 0.6F + 0.4F * out;
        cannon.yScale = out;
        ModelPart core = cannon.getChild("core");
        core.xScale = core.zScale = 0.5F + 0.7F * charge;
        core.yScale = 0.6F + 0.6F * charge;
    }

    public static ModelLayerLocation layer(Gear gear) {
        return new ModelLayerLocation(MutantRework.id("zombie_gear"), gear.name().toLowerCase(Locale.ROOT));
    }

    public void copyPose(ZombieRig body) {
        this.rig.copyFrom(body);
    }

    /** Pieza entera, con la postura copiada o de maniqui si no se copio ninguna. */
    public void render(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        this.root.render(pose, buffer, light, overlay, color);
    }

    /** Solo el hacha, con el origen en el puno, el mango hacia -z y el filo hacia +y. */
    public void renderAxe(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        // Sin el hueso que la contiene: ese la lleva del codo al puno del zombie
        this.rig.axe().getChild("roll").render(pose, buffer, light, overlay, color);
    }

    // --- Geometria ---

    public static LayerDefinition create(Gear gear) {
        MeshDefinition mesh = new MeshDefinition();
        Bones bones = new Bones();
        switch (gear) {
            case HELMET -> helmet(bones);
            case CHEST -> chest(bones);
            case LEGS -> legs(bones);
            case BOOTS -> boots(bones);
            case AXE -> axe(bones);
        }
        Skeleton skeleton = new Skeleton(mesh.getRoot(), bones);
        switch (gear) {
            case HELMET -> {
                helmetSpikes(skeleton);
                robotHelmet(skeleton);
            }
            case CHEST -> {
                chestSpikes(skeleton);
                robotChest(skeleton);
            }
            case LEGS -> {
                kneeSpikes(skeleton);
                robotLegs(skeleton);
            }
            case BOOTS -> robotBoots(skeleton);
            case AXE -> robotAxe(skeleton);
        }
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static void helmet(Bones b) {
        box(b.head, false, 154, 127, -5, -10, -5, 10, 5, 10, 0.0F); // placa
        box(b.head, false, 128, 173, -5, -5, -1, 10, 5, 6, 0.0F); // placa
        box(b.head, false, 38, 211, -5, -6, -6, 10, 2, 2, 0.1F); // borde
        box(b.head, false, 0, 196, -5, -3, -5, 10, 4, 4, 0.05F); // rejilla
        box(b.head, false, 150, 185, -1, -9, -6, 2, 8, 1, 0.25F); // borde
        box(b.head, false, 140, 211, -4, -5, -5, 8, 2, 1, -0.1F); // brasa
        box(b.head, false, 48, 159, -1, -13, -5, 2, 3, 10, 0.0F); // borde
        for (boolean left : SIDES) {
            box(b.head, left, 40, 185, -6, -8, -2, 1, 5, 5, 0.1F); // borde
        }
    }

    private static void helmetSpikes(Skeleton s) {
        for (boolean left : SIDES) {
            CubeListBuilder base = CubeListBuilder.create();
            CubeListBuilder middle = CubeListBuilder.create();
            CubeListBuilder tip = CubeListBuilder.create();
            box(base, left, 28, 196, -5, -2, -2, 5, 4, 4, -0.2F); // cuerno
            box(middle, left, 42, 204, -5, -2, -1, 5, 3, 3, 0.0F); // cuerno
            box(tip, left, 62, 211, -6, -1, -1, 6, 2, 2, -0.1F); // cuerno
            float side = left ? -1.0F : 1.0F;
            s.head.addOrReplaceChild("horn" + left, base, PartPose.offsetAndRotation(-5.5F * side, -6.0F, 0.0F, 0.0F, -0.35F * side, 0.25F * side))
                    .addOrReplaceChild("middle", middle, PartPose.offsetAndRotation(-4.5F * side, 0.0F, 0.0F, 0.0F, -0.3F * side, 0.7F * side))
                    .addOrReplaceChild("tip", tip, PartPose.offsetAndRotation(-4.5F * side, 0.0F, 0.0F, 0.0F, -0.25F * side, 0.6F * side));
        }
    }

    private static void chest(Bones b) {
        // Torso
        box(b.chest, false, 194, 127, -13, -13, -10, 26, 12, 3, 0.0F); // placa
        box(b.chest, false, 32, 109, -13, -13, 7, 26, 14, 3, 0.0F); // placa
        box(b.chest, false, 36, 90, -13, -14, -8, 26, 2, 16, 0.0F); // placa
        box(b.chest, false, 48, 48, -13, -2, -9, 26, 2, 18, 0.15F); // borde
        box(b.chest, false, 58, 204, -6, -13, -12, 12, 3, 3, 0.0F); // borde
        box(b.chest, false, 160, 173, -1, -10, -12, 2, 9, 2, 0.0F); // brasa
        box(b.chest, false, 68, 127, -2, -13, 9, 4, 14, 2, 0.0F); // borde
        for (boolean left : SIDES) {
            box(b.chest, left, 168, 173, -12, -11, -12, 10, 8, 3, 0.0F); // remache
            box(b.chest, left, 176, 159, -11, -11, 9, 8, 10, 2, 0.0F); // remache
        }
        box(b.waist, false, 56, 70, -8, -12, -7, 16, 5, 14, 0.1F); // placa
        box(b.waist, false, 120, 90, -8, -7, -7, 16, 4, 14, -0.1F); // placa
        box(b.waist, false, 90, 109, -8, -3, -7, 16, 3, 14, 0.4F); // cuero
        box(b.waist, false, 120, 196, -3, -4, -9, 6, 5, 2, 0.0F); // borde
        for (boolean left : SIDES) {
            CubeListBuilder arm = left ? b.arm2 : b.arm1;
            CubeListBuilder forearm = left ? b.forearm2 : b.forearm1;
            // Hombrera de tres laminas
            box(arm, left, 180, 90, -7, -5, -6, 11, 6, 12, 0.0F); // placa
            box(arm, left, 0, 144, -8, 0, -6, 8, 3, 12, 0.3F); // borde
            box(arm, left, 116, 144, -6, 3, -5, 9, 4, 10, 0.0F); // placa
            box(arm, left, 72, 159, -4, 7, -4, 8, 5, 8, 0.0F); // rejilla
            // Guantelete
            box(forearm, left, 104, 159, -5, 0, -5, 10, 3, 10, 0.0F); // borde
            box(forearm, left, 80, 127, -4, 3, -4, 8, 8, 8, 0.1F); // placa
            box(forearm, left, 194, 173, -5, 3, -2, 1, 7, 4, 0.2F); // remache
            box(forearm, left, 144, 159, -4, 12, -4, 8, 5, 8, 0.2F); // rejilla
            box(forearm, left, 78, 211, -4, 13, -5, 8, 3, 1, 0.1F); // borde
        }
    }

    private static void chestSpikes(Skeleton s) {
        for (boolean left : SIDES) {
            float side = left ? -1.0F : 1.0F;
            PartDefinition arm = left ? s.arm2 : s.arm1;
            PartDefinition forearm = left ? s.forearm2 : s.forearm1;
            bigSpike(arm, "spike0", -3.0F * side, -4.5F, 0.0F, 0.0F, -0.35F * side);
            bigSpike(arm, "spike1", -6.0F * side, -2.0F, 3.5F, -0.35F, -0.9F * side);
            bigSpike(arm, "spike2", -6.0F * side, -2.0F, -3.5F, 0.35F, -0.9F * side);
            smallSpike(forearm, "spike0", -4.5F * side, 4.0F, 0.0F, 0.0F, -1.35F * side);
            smallSpike(forearm, "spike1", -4.5F * side, 8.0F, 0.0F, 0.0F, -1.35F * side);
            smallSpike(s.chest, "back" + left, -7.0F * side, -9.0F, 10.5F, -1.1F, -0.3F * side);
        }
        bigSpike(s.chest, "back0", 0.0F, -11.5F, 10.0F, -0.85F, 0.0F);
        bigSpike(s.chest, "back1", 0.0F, -6.5F, 10.5F, -1.15F, 0.0F);
        smallSpike(s.chest, "back2", 0.0F, -1.5F, 10.5F, -1.4F, 0.0F);
    }

    private static void legs(Bones b) {
        for (boolean left : SIDES) {
            CubeListBuilder leg = left ? b.leg2 : b.leg1;
            CubeListBuilder foreleg = left ? b.foreleg2 : b.foreleg1;
            box(b.pelvis, left, 116, 70, -10, -3, -5, 2, 9, 10, 0.0F); // placa
            box(b.pelvis, left, 156, 185, -8, -1, -8, 6, 7, 2, 0.0F); // remache
            box(leg, left, 150, 109, -4, 0, -4, 8, 9, 8, -0.2F); // placa
            box(foreleg, left, 136, 196, -4, -2, -5, 8, 4, 3, 0.0F); // borde
            box(foreleg, left, 196, 159, -4, 1, -4, 8, 4, 8, -0.3F); // placa
        }
    }

    private static void kneeSpikes(Skeleton s) {
        smallSpike(s.foreleg1, "knee", 0.0F, 0.0F, -4.5F, 1.4F, 0.0F);
        smallSpike(s.foreleg2, "knee", 0.0F, 0.0F, -4.5F, 1.4F, 0.0F);
    }

    private static void boots(Bones b) {
        for (boolean left : SIDES) {
            CubeListBuilder foreleg = left ? b.foreleg2 : b.foreleg1;
            box(foreleg, left, 0, 173, -4, 4, -4, 8, 4, 8, 0.1F); // placa
            box(foreleg, left, 88, 204, -4, 6, -7, 8, 2, 4, 0.1F); // remache
            box(foreleg, left, 172, 185, -4, 3, -4, 8, 1, 8, 0.45F); // borde
            box(foreleg, left, 96, 211, -3, 6, -9, 1, 2, 2, 0.0F); // cuerno
            box(foreleg, left, 102, 211, 1, 6, -9, 1, 2, 2, 0.0F); // cuerno
        }
    }

    /** Mango hacia -z y filo hacia +y. Mide 47 unidades: casi cuatro bloques con la escala del zombie. */
    private static void axe(Bones b) {
        box(b.axe, false, 0, 0, -1, -1, -34, 2, 2, 46, 0.0F); // madera
        box(b.axe, false, 32, 173, -1, -1, -5, 2, 2, 10, 0.35F); // cuero
        box(b.axe, false, 226, 204, -1, -1, 11, 2, 2, 3, 0.6F); // borde
        box(b.axe, false, 154, 144, -2, -3, -32, 4, 6, 8, 0.0F); // borde
        box(b.axe, false, 40, 144, -1, 3, -33, 2, 5, 10, 0.0F); // placa
        box(b.axe, false, 136, 48, -1, 8, -36, 2, 4, 16, 0.0F); // placa
        box(b.axe, false, 146, 0, -1, 12, -39, 2, 3, 22, -0.2F); // filo
        box(b.axe, false, 96, 0, 0, 14, -40, 1, 3, 24, -0.3F); // filo
        box(b.axe, false, 52, 185, -1, -7, -31, 2, 4, 6, 0.0F); // placa
        box(b.axe, false, 158, 196, -1, -11, -30, 2, 4, 3, -0.3F); // cuerno
        box(b.axe, false, 168, 196, -1, -1, -39, 2, 2, 5, -0.2F); // cuerno
    }

    // --- Armadura con nucleo de energia: piezas gruesas encima de las normales ---

    private static void robotic(PartDefinition parent, CubeListBuilder cubes) {
        parent.addOrReplaceChild(ROBOTIC, cubes, PartPose.ZERO);
    }

    private static void robotHelmet(Skeleton s) {
        CubeListBuilder head = CubeListBuilder.create();
        box(head, false, 182, 196, -4, -3, -7, 8, 4, 3, 0.0F); // placa
        box(head, false, 206, 211, -3, -1, -8, 6, 1, 1, 0.0F); // rejilla
        box(head, false, 204, 196, -6, -8, -7, 12, 2, 5, 0.0F); // borde
        box(head, false, 158, 211, -4, -6, -7, 8, 2, 1, -0.2F); // brasa
        for (boolean left : SIDES) {
            box(head, left, 178, 144, -7, -6, -6, 2, 7, 7, 0.0F); // placa
            box(head, left, 68, 185, -8, -8, -1, 2, 5, 5, 0.0F); // borde
            box(head, left, 112, 204, -9, -7, 0, 1, 3, 3, 0.0F); // brasa
        }
        robotic(s.head, head);
    }

    private static void robotChest(Skeleton s) {
        CubeListBuilder chest = CubeListBuilder.create();
        // Reactor del pecho
        box(chest, false, 120, 204, -5, -12, -14, 10, 2, 4, 0.0F); // borde
        box(chest, false, 148, 204, -5, -4, -14, 10, 2, 4, 0.0F); // borde
        box(chest, false, 238, 196, -3, -10, -13, 6, 6, 1, 0.0F); // brasa
        for (boolean left : SIDES) {
            box(chest, left, 82, 185, -5, -10, -14, 2, 6, 4, 0.0F); // borde
            box(chest, left, 56, 173, -13, -12, -13, 8, 9, 3, 0.0F); // placa
            box(chest, left, 220, 211, -12, -5, -14, 6, 1, 1, 0.0F); // brasa
            // Propulsores de la espalda
            box(chest, left, 112, 127, -11, -13, 10, 7, 11, 5, 0.0F); // placa
            box(chest, left, 176, 204, -10, -2, 11, 5, 2, 4, 0.2F); // rejilla
            box(chest, left, 176, 211, -9, 0, 12, 3, 1, 2, 0.3F); // brasa
        }
        robotic(s.chest, chest);
        for (boolean left : SIDES) {
            CubeListBuilder arm = CubeListBuilder.create();
            box(arm, left, 194, 0, -10, -9, -8, 14, 9, 16, 0.0F); // placa
            box(arm, left, 140, 70, -11, -1, -8, 9, 3, 16, 0.2F); // borde
            box(arm, left, 78, 173, -11, -7, -4, 1, 4, 8, 0.0F); // brasa
            box(arm, left, 190, 70, -6, 4, -6, 10, 7, 12, 0.0F); // placa
            robotic(left ? s.arm2 : s.arm1, arm);
            CubeListBuilder forearm = CubeListBuilder.create();
            box(forearm, left, 0, 48, -6, 1, -6, 12, 10, 12, 0.0F); // placa
            box(forearm, left, 136, 127, -7, 2, -4, 1, 8, 8, 0.0F); // remache
            box(forearm, left, 46, 196, -8, 3, -1, 1, 6, 2, 0.0F); // brasa
            box(forearm, left, 204, 173, -2, -4, 4, 4, 8, 3, 0.0F); // rejilla
            box(forearm, left, 0, 185, -5, 11, -5, 10, 1, 10, 0.1F); // brasa
            robotic(left ? s.forearm2 : s.forearm1, forearm);
        }
    }

    private static void robotLegs(Skeleton s) {
        for (boolean left : SIDES) {
            CubeListBuilder leg = CubeListBuilder.create();
            box(leg, left, 182, 109, -6, 0, -5, 10, 7, 10, 0.0F); // placa
            box(leg, left, 204, 185, -7, 1, -2, 1, 5, 4, 0.0F); // borde
            robotic(left ? s.leg2 : s.leg1, leg);
            CubeListBuilder foreleg = CubeListBuilder.create();
            box(foreleg, left, 214, 185, -4, -3, -7, 8, 6, 3, 0.0F); // remache
            box(foreleg, left, 186, 211, -1, -1, -8, 2, 2, 1, 0.0F); // brasa
            robotic(left ? s.foreleg2 : s.foreleg1, foreleg);
        }
    }

    private static void robotBoots(Skeleton s) {
        for (boolean left : SIDES) {
            CubeListBuilder foreleg = CubeListBuilder.create();
            box(foreleg, left, 64, 144, -5, 3, -5, 10, 5, 10, 0.1F); // placa
            box(foreleg, left, 0, 211, -5, 6, -8, 10, 2, 3, 0.1F); // borde
            box(foreleg, left, 192, 211, -3, 4, 5, 6, 2, 1, 0.0F); // brasa
            robotic(left ? s.foreleg2 : s.foreleg1, foreleg);
        }
    }

    /** Cabeza blindada con un reactor en medio, propulsor detras del filo y anillos en el mango. */
    private static void robotAxe(Skeleton s) {
        CubeListBuilder axe = CubeListBuilder.create();
        box(axe, false, 0, 109, -3, -4, -33, 6, 8, 10, 0.0F); // placa
        box(axe, false, 94, 185, -4, -2, -31, 8, 4, 6, 0.0F); // borde
        box(axe, false, 108, 211, -5, -1, -29, 10, 2, 2, 0.4F); // brasa
        box(axe, false, 0, 90, -2, 4, -35, 4, 5, 14, 0.0F); // placa
        box(axe, false, 122, 185, -3, 5, -32, 6, 2, 8, 0.0F); // borde
        box(axe, false, 172, 48, -2, 9, -37, 4, 2, 18, 0.0F); // borde
        box(axe, false, 0, 204, -2, 11, -30, 4, 1, 6, -0.1F); // brasa
        box(axe, false, 196, 144, -3, -10, -32, 6, 6, 8, 0.0F); // remache
        box(axe, false, 52, 196, -2, -12, -31, 4, 2, 6, 0.0F); // rejilla
        box(axe, false, 26, 211, -1, -13, -30, 2, 1, 4, 0.4F); // brasa
        box(axe, false, 72, 196, -2, -2, -22, 4, 4, 4, 0.0F); // borde
        box(axe, false, 20, 204, -2, -2, -12, 4, 4, 3, 0.0F); // borde
        box(axe, false, 88, 196, -1, -1, -18, 2, 2, 6, 0.3F); // brasa
        box(axe, false, 236, 185, -2, -2, 7, 4, 4, 5, 0.0F); // placa
        box(axe, false, 132, 211, -1, -1, 13, 2, 2, 2, 0.8F); // brasa
        robotic(s.axe, axe);
    }

    /** Canon del antebrazo izquierdo. Usa la textura de la armadura. */
    public static LayerDefinition createCannon() {
        MeshDefinition mesh = new MeshDefinition();
        Skeleton skeleton = new Skeleton(mesh.getRoot(), new Bones());
        CubeListBuilder cannon = CubeListBuilder.create();
        cannonBody(cannon);
        CubeListBuilder core = CubeListBuilder.create();
        cannonCore(core);
        skeleton.forearm2.addOrReplaceChild("cannon", cannon, PartPose.offset(0.0F, 7.0F, 0.0F))
                .addOrReplaceChild("core", core, PartPose.offset(0.0F, 14.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static void cannonBody(CubeListBuilder part) {
        box(part, false, 0, 70, -7, 0, -7, 14, 6, 14, 0.0F); // placa
        box(part, false, 0, 127, -5, 6, -5, 10, 7, 10, 0.0F); // remache
        box(part, false, 0, 159, -6, 13, -6, 12, 2, 12, 0.0F); // borde
        box(part, false, 40, 127, -1, 7, -6, 2, 5, 12, 0.0F); // brasa
        for (boolean left : SIDES) {
            box(part, left, 104, 144, -8, 3, -2, 2, 11, 4, 0.0F); // borde
        }
    }

    private static void cannonCore(CubeListBuilder part) {
        box(part, false, 96, 173, -4, -2, -4, 8, 4, 8, 0.0F); // brasa
    }

    /** Envoltura de cada hueso, un poco mayor que la armadura con nucleo. Se dibuja con una malla que se repite. */
    public static LayerDefinition createShield() {
        MeshDefinition mesh = new MeshDefinition();
        Bones b = new Bones();
        shell(b.waist, false, -9, -13, -9, 18, 15, 18);
        shell(b.chest, false, -15, -15, -15, 30, 15, 31);
        shell(b.head, false, -10, -14, -9, 20, 16, 16);
        for (boolean left : SIDES) {
            shell(left ? b.arm2 : b.arm1, left, -12, -10, -9, 17, 23, 18);
            shell(left ? b.forearm2 : b.forearm1, left, -9, 0, -7, 16, 19, 14);
            shell(left ? b.leg2 : b.leg1, left, -8, -1, -6, 13, 10, 12);
            shell(left ? b.foreleg2 : b.foreleg1, left, -6, -1, -10, 12, 10, 17);
        }
        new Skeleton(mesh.getRoot(), b);
        return LayerDefinition.create(mesh, SHIELD_CELL, SHIELD_CELL);
    }

    private static void shell(CubeListBuilder part, boolean mirror, float x, float y, float z, float w, float h, float d) {
        part.texOffs(0, 0).addBox(mirror ? -x - w : x, y, z, w, h, d, new CubeDeformation(0.4F));
    }

    private static void bigSpike(PartDefinition parent, String name, float x, float y, float z, float xRot, float zRot) {
        CubeListBuilder cubes = CubeListBuilder.create();
        box(cubes, false, 104, 196, -2, -3, -2, 4, 4, 4, 0.0F); // borde
        box(cubes, false, 194, 204, -1, -6, -1, 3, 3, 3, -0.2F); // cuerno
        box(cubes, false, 34, 204, -1, -10, -1, 2, 5, 2, -0.2F); // cuerno
        parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(x, y, z, xRot, 0.0F, zRot));
    }

    private static void smallSpike(PartDefinition parent, String name, float x, float y, float z, float xRot, float zRot) {
        CubeListBuilder cubes = CubeListBuilder.create();
        box(cubes, false, 206, 204, -1, -2, -1, 3, 3, 3, 0.0F); // borde
        box(cubes, false, 218, 204, -1, -6, -1, 2, 4, 2, 0.0F); // cuerno
        parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(x, y, z, xRot, 0.0F, zRot));
    }

    private static final boolean[] SIDES = {false, true};

    /** Un cubo. Con {@code mirror} se refleja al lado izquierdo y comparte la textura del derecho. */
    private static void box(CubeListBuilder part, boolean mirror, int u, int v, float x, float y, float z,
                            int w, int h, int d, float grow) {
        part.texOffs(u, v).mirror(mirror).addBox(mirror ? -x - w : x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private static final class Bones {
        final CubeListBuilder pelvis = CubeListBuilder.create();
        final CubeListBuilder waist = CubeListBuilder.create();
        final CubeListBuilder chest = CubeListBuilder.create();
        final CubeListBuilder head = CubeListBuilder.create();
        final CubeListBuilder arm1 = CubeListBuilder.create();
        final CubeListBuilder arm2 = CubeListBuilder.create();
        final CubeListBuilder forearm1 = CubeListBuilder.create();
        final CubeListBuilder forearm2 = CubeListBuilder.create();
        final CubeListBuilder leg1 = CubeListBuilder.create();
        final CubeListBuilder leg2 = CubeListBuilder.create();
        final CubeListBuilder foreleg1 = CubeListBuilder.create();
        final CubeListBuilder foreleg2 = CubeListBuilder.create();
        final CubeListBuilder axe = CubeListBuilder.create();
    }

    /** Mismos nombres y posiciones que el modelo del zombie mutante, sin sus giros. */
    private static final class Skeleton {
        final PartDefinition chest;
        final PartDefinition head;
        final PartDefinition arm1;
        final PartDefinition arm2;
        final PartDefinition forearm1;
        final PartDefinition forearm2;
        final PartDefinition leg1;
        final PartDefinition leg2;
        final PartDefinition foreleg1;
        final PartDefinition foreleg2;
        final PartDefinition axe;

        Skeleton(PartDefinition root, Bones b) {
            PartDefinition pelvis = root.addOrReplaceChild("pelvis", b.pelvis, PartPose.offset(0.0F, 10.0F, 6.0F));
            PartDefinition waist = pelvis.addOrReplaceChild("waist", b.waist, PartPose.ZERO);
            this.chest = waist.addOrReplaceChild("chest", b.chest, PartPose.offset(0.0F, -12.0F, 0.0F));
            this.head = this.chest.addOrReplaceChild("head", b.head, PartPose.offset(0.0F, -11.0F, -4.0F));
            this.arm1 = this.chest.addOrReplaceChild("arm1", b.arm1, PartPose.offset(-11.0F, -8.0F, 2.0F));
            this.arm2 = this.chest.addOrReplaceChild("arm2", b.arm2, PartPose.offset(11.0F, -8.0F, 2.0F));
            this.forearm1 = this.arm1.addOrReplaceChild("fore_arm1", b.forearm1, PartPose.offset(0.0F, 14.0F, 0.0F));
            this.forearm2 = this.arm2.addOrReplaceChild("fore_arm2", b.forearm2, PartPose.offset(0.0F, 14.0F, 0.0F));
            this.leg1 = pelvis.addOrReplaceChild("leg1", b.leg1, PartPose.offset(-5.0F, -2.0F, 0.0F));
            this.leg2 = pelvis.addOrReplaceChild("leg2", b.leg2, PartPose.offset(5.0F, -2.0F, 0.0F));
            this.foreleg1 = this.leg1.addOrReplaceChild("fore_leg1", b.foreleg1, PartPose.offset(0.0F, 9.5F, 0.0F));
            this.foreleg2 = this.leg2.addOrReplaceChild("fore_leg2", b.foreleg2, PartPose.offset(0.0F, 9.5F, 0.0F));
            // Dos partes: la primera inclina el mango y la segunda lo gira sobre si mismo
            this.axe = this.forearm1.addOrReplaceChild("axe", CubeListBuilder.create(), PartPose.offset(0.0F, 14.0F, 0.0F))
                    .addOrReplaceChild("roll", b.axe, PartPose.ZERO);
        }
    }
}
