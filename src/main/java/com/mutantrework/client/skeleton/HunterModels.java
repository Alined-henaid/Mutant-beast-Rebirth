package com.mutantrework.client.skeleton;

import com.mutantrework.MutantRework;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/**
 * Ropa del cazador, ballesta y municion. El comentario al final de cada {@code box} es su material:
 * scripts/texturas_esqueleto.py lee este archivo, reparte las coordenadas de textura y pinta.
 * Tras cambiar un cubo hay que volver a ejecutarlo.
 */
public enum HunterModels {
    CLOTHES(HunterModels::clothes),
    CROSSBOW(HunterModels::crossbow),
    BOLT(HunterModels::bolt),
    HARPOON(HunterModels::harpoon),
    GRENADE(HunterModels::grenade),
    MINE(HunterModels::mine),
    STUN(HunterModels::stun),
    BEAR_TRAP(HunterModels::bearTrap);

    public static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/skeleton_gear.png");
    /** Ultima etapa: ropa oscura y piezas de acero. */
    private static final ResourceLocation STEEL_TEXTURE = MutantRework.id("textures/entity/skeleton_gear_end.png");
    /** Solo las partes que brillan, sobre negro. */
    public static final ResourceLocation GLOW = MutantRework.id("textures/entity/skeleton_gear_glow.png");
    private static final int TEXTURE_SIZE = 256;
    private static final boolean[] SIDES = {false, true};

    public final ModelLayerLocation layer = new ModelLayerLocation(MutantRework.id("skeleton_gear"), this.name().toLowerCase(java.util.Locale.ROOT));
    private final Supplier<MeshDefinition> mesh;

    HunterModels(Supplier<MeshDefinition> mesh) {
        this.mesh = mesh;
    }

    public static ResourceLocation texture(boolean steel) {
        return steel ? STEEL_TEXTURE : TEXTURE;
    }

    public LayerDefinition create() {
        return LayerDefinition.create(this.mesh.get(), TEXTURE_SIZE, TEXTURE_SIZE);
    }

    /** Un cubo. Con {@code mirror} se refleja al lado izquierdo y comparte la textura del derecho. */
    private static void box(CubeListBuilder part, boolean mirror, int u, int v, float x, float y, float z,
                            int w, int h, int d, float grow) {
        part.texOffs(u, v).mirror(mirror).addBox(mirror ? -x - w : x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private static CubeListBuilder cubes() {
        return CubeListBuilder.create();
    }

    // --- Ropa: mismos nombres y posiciones que el esqueleto mutante ---

    private static MeshDefinition clothes() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition base = mesh.getRoot().addOrReplaceChild("base", cubes(), PartPose.offset(0.0F, 3.0F, 0.0F));

        CubeListBuilder hips = cubes();
        box(hips, false, 74, 80, -5, -7, -4, 10, 3, 8, 0.0F); // cuero
        box(hips, false, 98, 117, -2, -7, -5, 3, 3, 1, 0.1F); // metal
        box(hips, false, 0, 92, 4, -6, -3, 3, 5, 5, 0.0F); // bolsa
        box(hips, false, 170, 102, 2, -6, 3, 4, 4, 3, 0.0F); // bolsa
        box(hips, false, 210, 102, -7, -5, -2, 3, 4, 3, 0.0F); // granada
        box(hips, false, 114, 122, -6, -6, -1, 1, 1, 1, 0.1F); // metal
        box(hips, false, 0, 80, -4, -4, -5, 7, 11, 1, 0.0F); // harapo
        box(hips, false, 148, 52, -4, -4, 4, 8, 13, 1, 0.0F); // harapo
        PartDefinition pelvis = base.addOrReplaceChild("pelvis", hips, PartPose.ZERO);

        CubeListBuilder belly = cubes();
        box(belly, false, 142, 80, -3, -7, -3, 6, 5, 6, 0.0F); // venda
        PartDefinition waist = pelvis.addOrReplaceChild("waist", belly, PartPose.offset(0.0F, -5.0F, 0.0F));

        PartDefinition middle1 = waist.addOrReplaceChild("middle1", cubes(), PartPose.offset(0.0F, -7.0F, 0.0F));
        CubeListBuilder strap = cubes();
        box(strap, false, 138, 30, -8, -3, -9, 16, 3, 13, 0.0F); // correa
        box(strap, false, 76, 110, -6, -4, -10, 3, 4, 2, 0.0F); // bolsa
        box(strap, false, 86, 110, -2, -4, -10, 3, 4, 2, 0.0F); // bolsa
        box(strap, false, 108, 110, 3, -4, -10, 2, 4, 2, 0.0F); // granada
        PartDefinition middle2 = middle1.addOrReplaceChild("middle2", strap, PartPose.offset(0.0F, -5.0F, 0.0F));

        CubeListBuilder mantle = cubes();
        box(mantle, false, 78, 30, -9, -6, -7, 18, 5, 12, 0.0F); // tela
        box(mantle, false, 210, 52, -6, -8, -6, 12, 3, 10, 0.2F); // tela
        box(mantle, false, 14, 110, -7, -1, -7, 14, 5, 1, 0.0F); // harapo
        box(mantle, false, 88, 117, -2, -6, -8, 4, 3, 1, 0.0F); // hueso
        PartDefinition middle3 = middle2.addOrReplaceChild("middle3", mantle, PartPose.offset(0.0F, -5.0F, 0.0F));

        CubeListBuilder cape = cubes();
        box(cape, false, 196, 30, -8, 0, 0, 16, 15, 1, 0.0F); // tela
        CubeListBuilder tail = cubes();
        box(tail, false, 44, 30, -8, 0, 0, 16, 17, 1, -0.05F); // harapo
        middle3.addOrReplaceChild("cape", cape, PartPose.offset(0.0F, -5.0F, 4.5F))
                .addOrReplaceChild("tail", tail, PartPose.offset(0.0F, 15.0F, 0.0F));

        CubeListBuilder quiver = cubes();
        box(quiver, false, 194, 0, -3, -2, 0, 6, 19, 5, 0.0F); // carcaj
        box(quiver, false, 162, 92, -3, -3, 0, 6, 3, 5, 0.35F); // cuero
        box(quiver, false, 124, 102, -3, 13, 0, 6, 2, 5, 0.3F); // metal
        box(quiver, false, 60, 102, -2, -9, 1, 1, 7, 1, 0.0F); // tubo
        box(quiver, false, 158, 92, 1, -10, 1, 1, 8, 1, 0.0F); // tubo
        box(quiver, false, 54, 92, -1, -11, 3, 1, 9, 1, 0.0F); // tubo
        box(quiver, false, 222, 102, 1, -8, 3, 1, 6, 1, 0.0F); // tubo
        box(quiver, false, 0, 117, -3, -12, 1, 3, 4, 1, 0.0F); // pluma
        box(quiver, false, 8, 117, 0, -13, 1, 3, 4, 1, 0.0F); // pluma
        box(quiver, false, 16, 117, -2, -14, 3, 3, 4, 1, 0.0F); // pluma
        box(quiver, false, 24, 117, 0, -11, 3, 3, 4, 1, 0.0F); // pluma
        middle3.addOrReplaceChild("quiver", quiver, PartPose.offsetAndRotation(-4.0F, -5.0F, 5.8F, 0.0F, 0.0F, -0.45F));

        PartDefinition neck = middle3.addOrReplaceChild("neck", cubes(), PartPose.offset(0.0F, -4.0F, 0.0F));
        PartDefinition head = neck.addOrReplaceChild("head", cubes(), PartPose.offset(0.0F, -4.0F, -1.0F));
        CubeListBuilder hood = cubes();
        box(hood, false, 0, 52, -5, -10, -7, 10, 2, 13, 0.0F); // tela
        box(hood, false, 46, 52, -5, -9, 5, 10, 13, 2, 0.0F); // tela
        box(hood, false, 212, 67, -4, -11, -5, 8, 2, 10, 0.0F); // tela
        box(hood, false, 90, 92, -3, -9, 7, 6, 7, 2, 0.0F); // tela
        box(hood, false, 154, 110, -4, -9, -9, 8, 2, 3, 0.0F); // tela
        box(hood, false, 234, 80, -4, -8, -6, 8, 9, 1, 0.0F); // sombra
        for (boolean left : SIDES) {
            box(hood, left, 116, 0, -6, -9, -7, 1, 13, 13, 0.0F); // tela
            box(hood, left, 172, 67, -5, -8, -8, 1, 11, 2, 0.0F); // tela
        }
        PartDefinition skull = head.addOrReplaceChild("inner_head", hood, PartPose.ZERO);
        skull.addOrReplaceChild("jaw", cubes(), PartPose.offset(0.0F, -0.2F, 3.5F));
        CubeListBuilder eye = cubes();
        box(eye, false, 242, 117, -1, -1, 0, 2, 2, 1, -0.2F); // ojo
        skull.addOrReplaceChild("eye", eye, PartPose.offset(-2.0F, -4.0F, -6.6F));

        for (boolean left : SIDES) {
            String n = left ? "2" : "1";
            float side = left ? 1.0F : -1.0F;
            CubeListBuilder shoulder = cubes();
            box(shoulder, left, 178, 67, -5, -5, -4, 9, 4, 8, 0.0F); // hombrera
            box(shoulder, left, 56, 80, -5, -1, -4, 1, 4, 8, 0.0F); // harapo
            CubeListBuilder pauldron = cubes();
            box(pauldron, left, 0, 67, -6, -6, -5, 11, 3, 10, 0.1F); // acero
            box(pauldron, left, 124, 67, -7, -4, -4, 3, 5, 8, 0.2F); // acero
            box(pauldron, left, 70, 117, -5, -8, -1, 7, 2, 2, 0.0F); // acero
            CubeListBuilder arm = cubes();
            box(arm, left, 200, 92, -2, 3, -2, 4, 4, 4, 0.35F); // venda
            CubeListBuilder forearm = cubes();
            box(forearm, left, 16, 80, -2, 2, -2, 4, 8, 4, 0.6F); // brazal
            box(forearm, left, 216, 92, -2, 11, -2, 4, 4, 4, 0.45F); // cuero
            PartDefinition arms = middle3.addOrReplaceChild("shoulder" + n, shoulder, PartPose.offset(7.0F * side, -3.0F, -1.0F));
            arms.addOrReplaceChild("steel", pauldron, PartPose.ZERO);
            arms = arms
                    .addOrReplaceChild("arm" + n, cubes(), PartPose.offset(side, -1.0F, 0.0F))
                    .addOrReplaceChild("inner_arm" + n, arm, PartPose.ZERO);
            arms.addOrReplaceChild("fore_arm" + n, cubes(), PartPose.offset(0.0F, 11.0F, 0.0F))
                    .addOrReplaceChild("inner_fore_arm" + n, forearm, PartPose.ZERO);

            CubeListBuilder thigh = cubes();
            box(thigh, left, 102, 52, -2, 0, -2, 4, 11, 4, 0.55F); // pantalon
            CubeListBuilder shin = cubes();
            box(shin, left, 176, 110, -2, -1, -3, 4, 4, 1, 0.3F); // metal
            box(shin, left, 82, 67, -2, 3, -2, 4, 9, 4, 0.6F); // bota
            box(shin, left, 184, 102, -2, 9, -6, 4, 3, 4, 0.5F); // bota
            if (left) {
                box(shin, true, 58, 92, -4, 0, -1, 1, 8, 2, 0.0F); // metal
                box(shin, true, 52, 117, -4, -3, -1, 1, 3, 2, 0.2F); // cuero
            }
            // Botas propulsoras: regalo del creeper
            CubeListBuilder boot = cubes();
            box(boot, left, 70, 52, -3, 7, -7, 6, 5, 10, 0.3F); // acero
            box(boot, left, 166, 80, -3, 2, -3, 6, 5, 6, 0.1F); // acero
            box(boot, left, 32, 80, -5, 4, 0, 2, 8, 4, 0.2F); // metal
            box(boot, left, 44, 80, 3, 4, 0, 2, 8, 4, 0.2F); // metal
            box(boot, left, 248, 117, -1, 8, -8, 2, 2, 1, 0.1F); // foco
            CubeListBuilder kneepad = cubes();
            box(kneepad, left, 184, 92, -3, -3, -4, 6, 6, 2, 0.1F); // acero
            box(kneepad, left, 46, 117, -1, -2, -5, 2, 4, 1, 0.1F); // acero
            box(kneepad, left, 200, 102, -2, 4, -3, 4, 6, 1, 0.3F); // acero
            pelvis.addOrReplaceChild("leg" + n, cubes(), PartPose.offset(2.5F * side, -2.5F, 0.0F))
                    .addOrReplaceChild("inner_leg" + n, thigh, PartPose.ZERO)
                    .addOrReplaceChild("fore_leg" + n, cubes(), PartPose.offset(0.0F, 12.0F, 0.0F))
                    .addOrReplaceChild("inner_fore_leg" + n, shin, PartPose.ZERO)
                    .addOrReplaceChild("steel", kneepad, PartPose.ZERO);
            pelvis.getChild("leg" + n).getChild("inner_leg" + n).getChild("fore_leg" + n).getChild("inner_fore_leg" + n)
                    .addOrReplaceChild("boots", boot, PartPose.ZERO);
        }
        return mesh;
    }

    // --- Ballesta: origen en la empunadura, frente hacia -z ---

    private static MeshDefinition crossbow() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 0, 0, -2, -5, -20, 3, 3, 27, 0.0F); // riel
        box(body, false, 190, 80, -2, -2, -5, 3, 3, 8, 0.0F); // polimero
        box(body, false, 140, 110, -1, 1, -4, 1, 2, 4, -0.2F); // polimero
        box(body, false, 16, 92, -2, -2, -15, 3, 2, 8, 0.1F); // goma
        // Culata
        box(body, false, 140, 92, -2, -4, 7, 2, 2, 7, 0.1F); // metal
        box(body, false, 38, 92, -2, -5, 10, 3, 5, 5, 0.0F); // polimero
        box(body, false, 212, 80, -2, -6, 15, 3, 9, 2, 0.1F); // goma
        // Mira
        box(body, false, 166, 52, -2, -6, -7, 2, 1, 13, 0.1F); // riel
        box(body, false, 146, 67, -2, -9, -5, 2, 2, 11, 0.1F); // metal
        box(body, false, 16, 102, -2, -10, -9, 3, 3, 5, 0.1F); // polimero
        box(body, false, 96, 110, -2, -10, 5, 3, 3, 3, 0.0F); // polimero
        box(body, false, 118, 117, -2, -11, -1, 2, 2, 2, 0.0F); // goma
        box(body, false, 0, 122, -2, -9, -10, 2, 2, 1, 0.0F); // lente
        box(body, false, 6, 122, -2, -7, -4, 2, 1, 2, 0.3F); // polimero
        box(body, false, 14, 122, -2, -7, 3, 2, 1, 2, 0.3F); // polimero
        // Puente de las palas y estribo
        box(body, false, 64, 92, -5, -6, -23, 9, 5, 4, 0.0F); // polimero
        box(body, false, 64, 102, -5, -3, -30, 1, 1, 7, 0.0F); // goma
        box(body, false, 80, 102, 3, -3, -30, 1, 1, 7, 0.0F); // goma
        box(body, false, 94, 122, -5, -3, -31, 9, 1, 1, 0.0F); // goma
        box(body, false, 58, 117, -5, -4, -26, 1, 3, 2, 0.2F); // polimero
        box(body, false, 64, 117, 3, -4, -26, 1, 3, 2, 0.2F); // polimero
        // Carcaj lateral con una flecha
        box(body, false, 106, 92, 1, -2, -18, 4, 4, 5, 0.0F); // goma
        box(body, false, 118, 52, 2, 0, -13, 1, 1, 14, 0.0F); // tubo
        box(body, false, 32, 117, 1, 0, 0, 3, 1, 4, -0.2F); // pluma
        PartDefinition bow = mesh.getRoot().addOrReplaceChild("bow", body, PartPose.offset(0.5F, 0.0F, 0.0F));

        CubeListBuilder grip = cubes();
        box(grip, false, 222, 80, -2, 0, -2, 3, 8, 3, 0.0F); // goma
        bow.addOrReplaceChild("grip", grip, PartPose.offsetAndRotation(0.0F, 0.0F, 2.0F, 0.3F, 0.0F, 0.0F));

        CubeListBuilder arrow = cubes();
        box(arrow, false, 144, 0, -1, -1, -26, 1, 1, 24, 0.1F); // tubo
        box(arrow, false, 142, 117, -1, -1, -29, 1, 1, 3, 0.4F); // punta
        box(arrow, false, 106, 117, -2, -1, -5, 3, 1, 3, -0.2F); // pluma
        bow.addOrReplaceChild("arrow", arrow, PartPose.offset(0.0F, -5.2F, 0.0F));

        for (boolean left : SIDES) {
            float side = left ? 1.0F : -1.0F;
            CubeListBuilder inner = cubes();
            box(inner, left, 154, 117, -10, -2, -1, 10, 1, 2, 0.1F); // camo
            box(inner, left, 178, 117, -10, 1, -1, 10, 1, 2, 0.1F); // camo
            box(inner, left, 32, 102, -3, -3, -1, 3, 6, 2, 0.4F); // polimero
            CubeListBuilder outer = cubes();
            box(outer, left, 202, 117, -8, -2, -1, 8, 1, 2, 0.0F); // camo
            box(outer, left, 222, 117, -8, 1, -1, 8, 1, 2, 0.0F); // camo
            CubeListBuilder cam = cubes();
            box(cam, left, 44, 110, -2, -1, -2, 5, 1, 5, 0.0F); // polea
            box(cam, left, 186, 110, -2, 0, -2, 4, 1, 4, 0.0F); // polea
            box(cam, left, 226, 102, 0, -3, 0, 1, 6, 1, 0.0F); // metal
            bow.addOrReplaceChild(left ? "limb2" : "limb1", inner, PartPose.offsetAndRotation(-0.5F + 4.5F * side, -3.5F, -21.0F, 0.0F, -0.35F * side, 0.0F))
                    .addOrReplaceChild("outer", outer, PartPose.offsetAndRotation(9.5F * side, 0.0F, 0.0F, 0.0F, -0.55F * side, 0.0F))
                    .addOrReplaceChild("cam", cam, PartPose.offset(8.0F * side, 0.0F, 0.0F));
            // Mide 1 de largo: CrossbowModel lo estira de la polea al centro
            CubeListBuilder string = cubes();
            box(string, false, 118, 122, 0, 0, 0, 1, 1, 1, -0.3F); // cuerda
            bow.addOrReplaceChild(left ? "string2" : "string1", string, PartPose.ZERO);
        }
        return mesh;
    }

    // --- Municion: frente hacia -z ---

    private static MeshDefinition bolt() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder shaft = cubes();
        box(shaft, false, 60, 0, -1, -1, -12, 2, 2, 26, -0.2F); // tubo
        box(shaft, false, 96, 102, -4, -1, 8, 8, 1, 6, -0.2F); // pluma
        box(shaft, false, 196, 52, -1, -4, 8, 1, 8, 6, -0.2F); // pluma
        box(shaft, false, 22, 122, -1, -1, 14, 2, 2, 1, 0.0F); // ojo
        CubeListBuilder tip = cubes();
        box(tip, false, 232, 92, -2, -2, -16, 4, 4, 4, 0.0F); // punta
        box(tip, false, 116, 110, -1, -1, -20, 2, 2, 4, 0.0F); // punta
        CubeListBuilder charge = cubes();
        box(charge, false, 98, 67, -2, -2, -19, 4, 4, 9, 0.4F); // carga
        box(charge, false, 126, 117, -1, -1, -21, 2, 2, 2, 0.2F); // metal
        box(charge, false, 28, 122, -1, -3, -12, 2, 1, 2, 0.2F); // alarma
        mesh.getRoot().addOrReplaceChild("shaft", shaft, PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("tip", tip, PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("charge", charge, PartPose.ZERO);
        return mesh;
    }

    private static MeshDefinition harpoon() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 0, 30, -1, -1, -10, 2, 2, 20, 0.0F); // metal
        box(body, false, 64, 110, -2, -2, 9, 4, 4, 2, 0.0F); // polimero
        box(body, false, 0, 102, -2, -2, -14, 4, 4, 4, -0.2F); // punta
        box(body, false, 128, 110, -1, -1, -18, 2, 2, 4, -0.2F); // punta
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            CubeListBuilder barb = cubes();
            box(barb, false, 42, 102, -1, -1, 0, 2, 1, 7, -0.1F); // punta
            float angle = i * (float) Math.PI / 2.0F;
            mesh.getRoot().addOrReplaceChild("turn" + i, cubes(), PartPose.rotation(0.0F, 0.0F, angle))
                    .addOrReplaceChild("barb", barb, PartPose.offsetAndRotation(0.0F, -1.0F, -14.0F, 0.6F, 0.0F, 0.0F));
        }
        return mesh;
    }

    private static MeshDefinition grenade() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 124, 92, -2, -5, -2, 4, 5, 4, 0.2F); // granada
        box(body, false, 134, 117, -1, -7, -1, 2, 2, 2, 0.1F); // metal
        box(body, false, 150, 110, 1, -7, -1, 1, 5, 1, 0.1F); // metal
        box(body, false, 202, 110, -2, -3, -2, 4, 1, 4, 0.35F); // alarma
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        return mesh;
    }

    // --- Trampas: la superficie del bloque es y = 0 y fuera es -y. Lo de y > 0 queda enterrado ---

    private static MeshDefinition mine() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 42, 67, -5, -1, -5, 10, 3, 10, 0.0F); // enterrada
        box(body, false, 218, 110, -2, -2, -2, 4, 1, 4, 0.0F); // enterrada
        box(body, false, 52, 122, -4, -3, -4, 1, 2, 1, 0.0F); // metal
        box(body, false, 56, 122, 3, -3, 3, 1, 2, 1, 0.0F); // metal
        CubeListBuilder light = cubes();
        box(light, false, 36, 122, -1, -3, -1, 2, 1, 2, -0.2F); // alarma
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("light", light, PartPose.ZERO);
        return mesh;
    }

    private static MeshDefinition stun() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 110, 80, -4, -1, -4, 8, 3, 8, 0.0F); // enterrada
        box(body, false, 146, 102, -3, -2, -3, 6, 1, 6, 0.0F); // enterrada
        CubeListBuilder light = cubes();
        box(light, false, 44, 122, -1, -3, -1, 2, 1, 2, 0.0F); // ojo
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("light", light, PartPose.ZERO);
        return mesh;
    }

    /** Dos mordazas que giran sobre el eje x. Abiertas quedan bajo tierra y solo asoman los dientes. */
    private static MeshDefinition bearTrap() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder plate = cubes();
        box(plate, false, 234, 110, -2, 0, -2, 4, 1, 4, 0.0F); // oxido
        mesh.getRoot().addOrReplaceChild("plate", plate, PartPose.offset(0.0F, 0.3F, 0.0F));
        for (int i = 0; i < 2; i++) {
            CubeListBuilder jaw = cubes();
            box(jaw, false, 64, 122, -7, 0, 6, 14, 1, 1, 0.0F); // oxido
            box(jaw, false, 230, 102, -7, 0, 0, 1, 1, 6, 0.0F); // oxido
            box(jaw, false, 0, 110, 6, 0, 0, 1, 1, 6, 0.0F); // oxido
            for (int tooth = 0; tooth < 5; tooth++) {
                box(jaw, false, 150, 117, -6 + tooth * 3 - i, -3, 6, 1, 3, 1, 0.0F); // diente
            }
            for (boolean left : SIDES) {
                box(jaw, left, 60, 122, -7, -2, 3, 1, 2, 1, 0.0F); // diente
            }
            mesh.getRoot().addOrReplaceChild("turn" + i, cubes(), PartPose.offsetAndRotation(0.0F, 0.3F, 0.0F, 0.0F, i * (float) Math.PI, 0.0F))
                    .addOrReplaceChild("jaw", jaw, PartPose.ZERO);
        }
        return mesh;
    }
}
