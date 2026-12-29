package com.mutantrework.client.pig;

import com.mutantrework.MutantRework;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * Jinetes, armadura del cerdo y sus artilugios. El comentario al final de cada {@code box} es su material:
 * scripts/texturas_cerdo.py lee este archivo, reparte las coordenadas de textura y pinta.
 * Tras cambiar un cubo hay que volver a ejecutarlo. -z es adelante y -x su derecha.
 */
public enum PigModels {
    RIDER(PigModels::rider),
    ARMOR(PigModels::armor),
    CROSSBOW(PigModels::crossbow),
    BEACON(PigModels::beacon),
    FLARE(PigModels::flare),
    /** Cepo de hueso. Origen a ras de suelo; las mandibulas giran en "jaw". */
    JAW(PigModels::jaw),
    /** Tronco con puas, a lo largo de x y centrado. */
    LOG(PigModels::log),
    /** Estaca de hueso con la punta arriba y la base en el origen. */
    SPIKE(PigModels::spike);

    public static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/pig_gear.png");
    /** Solo las partes que brillan, sobre negro. */
    public static final ResourceLocation GLOW = MutantRework.id("textures/entity/pig_gear_glow.png");
    private static final int TEXTURE_SIZE = 128;
    private static final boolean[] SIDES = {false, true};

    public final ModelLayerLocation layer = new ModelLayerLocation(MutantRework.id("pig_gear"), this.name().toLowerCase(Locale.ROOT));
    private final Supplier<MeshDefinition> mesh;

    PigModels(Supplier<MeshDefinition> mesh) {
        this.mesh = mesh;
    }

    public LayerDefinition create() {
        return LayerDefinition.create(this.mesh.get(), TEXTURE_SIZE, TEXTURE_SIZE);
    }

    /** Un cubo. Con {@code mirror} se refleja al otro lado y comparte la textura. */
    private static void box(CubeListBuilder part, boolean mirror, int u, int v, float x, float y, float z,
                            int w, int h, int d, float grow) {
        part.texOffs(u, v).mirror(mirror).addBox(mirror ? -x - w : x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private static CubeListBuilder cubes() {
        return CubeListBuilder.create();
    }

    // --- Jinete ---

    private static MeshDefinition rider() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder body = cubes();
        box(body, false, 26, 55, -3.5F, 0.0F, -1.5F, 7, 8, 3, 0.0F); // costillas
        box(body, false, 26, 104, -1.0F, 8.0F, -1.0F, 2, 3, 2, 0.0F); // hueso
        box(body, false, 60, 98, -3.0F, 10.0F, -1.5F, 6, 2, 3, 0.0F); // hueso
        box(body, false, 38, 98, -3.5F, 9.0F, -2.0F, 7, 1, 4, 0.1F); // cuero
        box(body, false, 46, 113, -1.0F, 8.6F, -2.6F, 2, 2, 1, 0.0F); // hebilla
        for (boolean m : SIDES) {
            box(body, m, 52, 113, -3.8F, 4.6F, -2.4F, 2, 2, 1, 0.0F); // bolsillo
        }
        // Radio al hombro y cuchillo a la cadera
        box(body, false, 60, 109, 1.6F, 1.0F, -2.6F, 2, 3, 1, 0.0F); // radio
        box(body, false, 102, 109, 2.8F, -1.6F, -2.4F, 0, 3, 1, 0.0F); // acero
        box(body, false, 94, 83, 3.6F, 9.0F, -0.8F, 1, 5, 2, 0.0F); // funda
        box(body, false, 94, 113, 3.6F, 7.4F, -0.3F, 1, 2, 1, 0.0F); // cuero
        PartDefinition trunk = root.addOrReplaceChild("body", body, PartPose.offset(0.0F, 0.0F, 0.0F));
        for (int i = 0; i < 2; i++) {
            CubeListBuilder strap = cubes();
            box(strap, i == 1, 52, 25, -0.75F, -5.5F, -1.95F, 1, 11, 4, 0.0F); // correa
            trunk.addOrReplaceChild("strap" + i, strap, PartPose.offsetAndRotation(0.0F, 4.5F, 0.0F, 0.0F, 0.0F, i == 0 ? 0.6F : -0.6F));
        }
        for (int i = 0; i < 2; i++) {
            CubeListBuilder cloth = cubes();
            box(cloth, i == 1, 102, 75, -2.5F, 0.0F, 0.0F, 5, 8, 0, 0.0F); // vino
            trunk.addOrReplaceChild("cloth" + i, cloth, PartPose.offset(0.0F, 10.0F, i == 0 ? -2.1F : 2.1F));
        }
        CubeListBuilder plate = cubes();
        box(plate, false, 22, 91, -4.0F, 0.2F, -2.4F, 8, 5, 1, 0.15F); // pulido
        box(plate, false, 0, 113, -3.0F, 5.4F, -2.3F, 6, 2, 1, 0.1F); // pulido
        trunk.addOrReplaceChild("steel", plate, PartPose.ZERO);
        quivers(trunk);
        trapper(trunk);
        lancer(trunk);
        head(root);
        for (boolean m : SIDES) {
            arm(root, m);
            leg(root, m);
        }
        return mesh;
    }

    private static void quivers(PartDefinition trunk) {
        CubeListBuilder quiver = cubes();
        box(quiver, false, 106, 25, -2.0F, -5.0F, 0.0F, 4, 11, 3, 0.0F); // carcaj
        box(quiver, false, 18, 109, -2.0F, -5.6F, 0.0F, 4, 1, 3, 0.2F); // acero
        box(quiver, false, 18, 109, -2.0F, 5.4F, 0.0F, 4, 1, 3, 0.2F); // acero
        for (int i = 0; i < 4; i++) {
            box(quiver, false, 60, 104, -1.7F + i % 2 * 2.0F, -8.2F - i * 0.4F, 0.3F + i / 2 * 1.4F, 1, 4, 1, -0.15F); // virote
        }
        trunk.addOrReplaceChild("quiver", quiver, PartPose.offsetAndRotation(0.0F, 4.0F, 1.7F, 0.0F, 0.0F, -0.35F));
        // El del tirador es el mas grande
        CubeListBuilder big = cubes();
        box(big, false, 50, 0, -3.0F, -7.0F, 0.0F, 6, 14, 4, 0.0F); // carcaj
        box(big, false, 78, 98, -3.0F, -7.6F, 0.0F, 6, 1, 4, 0.2F); // acero
        box(big, false, 78, 98, -3.0F, 0.0F, 0.0F, 6, 1, 4, 0.2F); // acero
        box(big, false, 78, 98, -3.0F, 6.4F, 0.0F, 6, 1, 4, 0.2F); // acero
        for (int i = 0; i < 8; i++) {
            box(big, false, 60, 104, -2.8F + i % 4 * 1.5F, -10.4F - i * 5 % 3 * 0.5F, 0.5F + i / 4 * 1.8F, 1, 4, 1, -0.15F); // virote
        }
        trunk.addOrReplaceChild("big_quiver", big, PartPose.offsetAndRotation(0.0F, 4.0F, 1.7F, 0.0F, 0.0F, -0.3F));
    }

    private static void trapper(PartDefinition trunk) {
        CubeListBuilder gear = cubes();
        for (boolean m : SIDES) {
            box(gear, m, 92, 91, -3.2F, 5.5F, 1.8F, 3, 3, 3, 0.2F); // soga
        }
        box(gear, false, 0, 109, -3.6F, 5.9F, 2.4F, 7, 2, 2, 0.1F); // cuero
        box(gear, false, 100, 83, -5.0F, 9.0F, -1.8F, 1, 3, 4, 0.0F); // trampa
        box(gear, false, 32, 109, -2.2F, 10.2F, 1.7F, 4, 3, 1, 0.0F); // trampa
        trunk.addOrReplaceChild("trapper", gear, PartPose.ZERO);
    }

    private static void lancer(PartDefinition trunk) {
        CubeListBuilder gear = cubes();
        box(gear, false, 0, 55, -4.0F, -0.3F, -2.5F, 8, 6, 5, 0.1F); // acero
        box(gear, false, 40, 91, -3.0F, 6.0F, -2.3F, 6, 2, 4, 0.1F); // acero
        box(gear, false, 8, 98, -0.5F, 0.4F, -3.0F, 1, 5, 1, 0.0F); // hebilla
        trunk.addOrReplaceChild("lancer", gear, PartPose.ZERO);
    }

    private static void head(PartDefinition root) {
        CubeListBuilder skull = cubes();
        box(skull, false, 78, 25, -3.5F, -7.0F, -3.5F, 7, 7, 7, 0.0F); // craneo
        box(skull, false, 98, 98, -3.0F, 0.0F, -3.4F, 6, 1, 4, 0.0F); // hueso
        PartDefinition head = root.addOrReplaceChild("head", skull, PartPose.ZERO);
        CubeListBuilder hood = cubes();
        box(hood, false, 0, 75, -4.0F, -8.0F, -3.0F, 8, 1, 7, 0.3F); // capucha
        box(hood, false, 22, 66, -4.0F, -7.0F, 3.4F, 8, 8, 1, 0.3F); // capucha
        box(hood, false, 104, 109, -4.0F, -8.4F, -4.4F, 8, 2, 1, 0.2F); // capucha
        for (boolean m : SIDES) {
            box(hood, m, 62, 25, -4.4F, -7.0F, -3.2F, 1, 8, 7, 0.2F); // capucha
        }
        box(hood, false, 80, 91, -2.0F, -6.6F, 4.2F, 4, 4, 2, 0.0F); // capucha
        box(hood, false, 36, 83, -4.0F, 0.6F, -2.4F, 8, 1, 6, 0.5F); // capucha
        head.addOrReplaceChild("hood", hood, PartPose.ZERO);
        CubeListBuilder visor = cubes();
        box(visor, false, 98, 113, -4.0F, -5.9F, -4.1F, 8, 1, 1, 0.12F); // correa
        box(visor, false, 16, 104, -3.1F, -5.2F, -4.9F, 3, 3, 2, 0.0F); // negro
        box(visor, false, 34, 104, -2.6F, -4.7F, -7.0F, 2, 2, 3, 0.0F); // visor
        box(visor, false, 58, 113, -2.6F, -4.7F, -7.3F, 2, 2, 1, 0.1F); // luz
        head.addOrReplaceChild("visor", visor, PartPose.ZERO);
    }

    private static void arm(PartDefinition root, boolean m) {
        CubeListBuilder arm = cubes();
        box(arm, m, 120, 25, -1.0F, -2.0F, -1.0F, 2, 12, 2, 0.0F); // hueso
        box(arm, m, 118, 91, -1.0F, 4.4F, -1.0F, 2, 4, 2, 0.4F); // cuero
        box(arm, m, 66, 109, -1.0F, 5.4F, -1.0F, 2, 2, 2, 0.6F); // acero
        PartDefinition part = root.addOrReplaceChild(m ? "left_arm" : "right_arm", arm, PartPose.offset(m ? 4.7F : -4.7F, 2.0F, 0.0F));
        CubeListBuilder pad = cubes();
        box(pad, m, 104, 91, -1.9F, -2.8F, -2.0F, 3, 2, 4, 0.1F); // acero
        box(pad, m, 110, 83, -2.1F, -1.2F, -2.0F, 1, 3, 4, 0.0F); // acero
        part.addOrReplaceChild("pad", pad, PartPose.ZERO);
        CubeListBuilder steel = cubes();
        box(steel, m, 64, 83, -2.2F, -3.2F, -2.0F, 4, 3, 4, 0.2F); // pulido
        box(steel, m, 112, 75, -1.5F, 4.0F, -1.5F, 3, 5, 3, 0.15F); // pulido
        part.addOrReplaceChild("steel", steel, PartPose.ZERO);
    }

    private static void leg(PartDefinition root, boolean m) {
        CubeListBuilder leg = cubes();
        box(leg, m, 0, 83, -1.0F, 0.0F, -1.0F, 2, 6, 2, 0.0F); // hueso
        PartDefinition part = root.addOrReplaceChild(m ? "left_leg" : "right_leg", leg, PartPose.offset(m ? 1.9F : -1.9F, 12.0F, 0.0F));
        CubeListBuilder shin = cubes();
        box(shin, m, 0, 83, -1.0F, 0.0F, -1.0F, 2, 6, 2, 0.0F); // hueso
        box(shin, m, 38, 113, -1.5F, -1.0F, -1.8F, 3, 2, 1, 0.1F); // acero
        box(shin, m, 44, 104, -1.0F, 1.4F, -1.5F, 2, 4, 1, 0.1F); // acero
        box(shin, m, 64, 113, -1.0F, 2.6F, -1.0F, 2, 1, 2, 0.3F); // correa
        CubeListBuilder steel = cubes();
        box(steel, m, 52, 109, -1.5F, -1.4F, -2.0F, 3, 3, 1, 0.35F); // pulido
        part.addOrReplaceChild("shin", shin, PartPose.offset(0.0F, 6.0F, 0.0F)).addOrReplaceChild("steel", steel, PartPose.ZERO);
    }

    /** La culata esta en el origen y apunta a -z. */
    private static MeshDefinition crossbow() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder stock = cubes();
        box(stock, false, 0, 25, -1.0F, -1.0F, -10.0F, 2, 2, 14, 0.0F); // negro
        box(stock, false, 64, 104, -0.5F, 1.0F, -1.0F, 1, 3, 2, 0.0F); // cuero
        box(stock, false, 118, 91, -1.0F, -0.6F, 4.0F, 2, 4, 2, 0.0F); // cuero
        box(stock, false, 60, 41, -0.5F, -1.5F, -12.0F, 1, 1, 12, -0.1F); // virote
        box(stock, false, 50, 104, 1.0F, 0.0F, -8.0F, 2, 2, 3, 0.0F); // negro
        box(stock, false, 72, 113, 1.0F, 0.0F, -8.3F, 2, 2, 1, -0.2F); // farol
        PartDefinition part = mesh.getRoot().addOrReplaceChild("crossbow", stock, PartPose.ZERO);
        for (boolean m : SIDES) {
            CubeListBuilder limb = cubes();
            box(limb, m, 0, 116, -8.0F, -0.5F, -0.5F, 8, 1, 1, 0.1F); // acero
            box(limb, m, 74, 109, -8.8F, -1.0F, -1.0F, 2, 2, 2, 0.0F); // hebilla
            part.addOrReplaceChild(m ? "left_limb" : "right_limb", limb, PartPose.offsetAndRotation(0.0F, 0.0F, -9.5F, 0.0F, m ? -0.4F : 0.4F, 0.0F));
        }
        CubeListBuilder sight = cubes();
        box(sight, false, 70, 104, -0.5F, -3.0F, -5.0F, 1, 2, 3, 0.0F); // negro
        box(sight, false, 24, 116, -0.5F, -3.0F, -5.2F, 1, 1, 1, 0.05F); // luz
        part.addOrReplaceChild("sight", sight, PartPose.ZERO);
        CubeListBuilder scope = cubes();
        box(scope, false, 86, 41, -1.0F, -4.0F, -7.0F, 2, 2, 10, 0.0F); // negro
        box(scope, false, 66, 109, -1.0F, -4.0F, -8.6F, 2, 2, 2, 0.35F); // acero
        box(scope, false, 58, 113, -1.0F, -4.0F, -8.9F, 2, 2, 1, 0.1F); // luz
        box(scope, false, 0, 91, -0.5F, -2.2F, -4.0F, 1, 1, 6, 0.0F); // acero
        part.addOrReplaceChild("scope", scope, PartPose.ZERO);
        CubeListBuilder lance = cubes();
        box(lance, false, 0, 0, -0.5F, 1.2F, -26.0F, 1, 1, 24, 0.0F); // madera
        box(lance, false, 80, 83, -1.0F, 0.7F, -31.0F, 2, 2, 5, 0.0F); // hoja
        box(lance, false, 90, 109, -0.5F, 1.2F, -34.0F, 1, 1, 3, 0.0F); // hoja
        box(lance, false, 82, 109, -1.0F, 0.7F, -6.0F, 2, 2, 2, 0.1F); // correa
        part.addOrReplaceChild("lance", lance, PartPose.ZERO);
        return mesh;
    }

    // --- Armadura del cerdo: mismos huesos que el original ---

    private static MeshDefinition armor() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition base = mesh.getRoot().addOrReplaceChild("base", cubes(), PartPose.offset(0.0F, 14.5F, -2.0F));
        CubeListBuilder saddle = cubes();
        box(saddle, false, 58, 66, -3.0F, -5.6F, -1.5F, 6, 1, 8, 0.2F); // cuero
        box(saddle, false, 28, 113, -2.0F, -7.6F, -2.0F, 4, 2, 1, 0.1F); // cuero
        box(saddle, false, 14, 113, -3.0F, -7.6F, 6.0F, 6, 2, 1, 0.1F); // cuero
        for (int i = 0; i < 2; i++) {
            box(saddle, false, 0, 66, -5.0F, -5.0F, i * 5.0F, 10, 8, 1, 0.05F); // correa
        }
        for (boolean m : SIDES) {
            box(saddle, m, 0, 41, -5.4F, -4.0F, -2.6F, 1, 5, 9, 0.0F); // acero
            box(saddle, m, 14, 91, -5.9F, -1.0F, 0.4F, 1, 4, 3, 0.0F); // bolsillo
        }
        PartDefinition body2 = base.addOrReplaceChild("body2", saddle, PartPose.ZERO);
        CubeListBuilder dents = cubes();
        for (boolean m : SIDES) {
            box(dents, m, 20, 41, -5.4F, -4.0F, -2.6F, 1, 5, 9, 0.06F); // grieta
        }
        body2.addOrReplaceChild("cracks", dents, PartPose.ZERO);
        for (int i = 0; i < 2; i++) {
            CubeListBuilder loose = cubes();
            box(loose, i == 1, 126, 55, 0.0F, 0.0F, -0.5F, 0, 9, 1, 0.0F); // correa
            body2.addOrReplaceChild("loose" + i, loose, PartPose.offset(i == 0 ? -5.2F : 5.2F, 1.0F, i * 4.0F));
        }

        CubeListBuilder chest = cubes();
        for (boolean m : SIDES) {
            box(chest, m, 110, 41, -4.1F, -3.0F, -8.0F, 1, 5, 7, 0.0F); // acero
        }
        box(chest, false, 76, 75, -3.0F, -4.2F, -8.0F, 6, 1, 7, 0.0F); // acero
        box(chest, false, 60, 75, -3.5F, -3.5F, -4.6F, 7, 7, 1, 0.12F); // correa
        CubeListBuilder flank = cubes();
        for (boolean m : SIDES) {
            box(flank, m, 46, 55, -6.0F, -4.6F, -2.0F, 1, 4, 7, 0.1F); // pulido
        }
        body2.addOrReplaceChild("steel", flank, PartPose.ZERO);
        PartDefinition body1 = body2.addOrReplaceChild("body1", chest, PartPose.offset(0.0F, -1.0F, 1.5F));
        PartDefinition head = body1.addOrReplaceChild("head", cubes(), PartPose.offset(0.0F, 0.0F, -8.0F));
        CubeListBuilder helmet = cubes();
        box(helmet, false, 76, 75, -3.0F, -4.8F, -8.0F, 6, 1, 7, 0.0F); // acero
        box(helmet, false, 42, 109, -2.0F, -4.4F, -8.8F, 4, 3, 1, 0.0F); // acero
        box(helmet, false, 12, 98, -0.5F, -6.0F, -6.0F, 1, 2, 4, 0.0F); // hoja
        box(helmet, false, 40, 66, -4.0F, -4.0F, -2.6F, 8, 8, 1, 0.12F); // correa
        for (boolean m : SIDES) {
            box(helmet, m, 86, 66, -4.8F, -3.0F, -6.0F, 1, 4, 5, 0.0F); // acero
        }
        PartDefinition skull = head.addOrReplaceChild("inner_head", helmet, PartPose.ZERO);
        CubeListBuilder brow = cubes();
        box(brow, false, 84, 55, -3.5F, -5.4F, -8.4F, 7, 2, 8, 0.15F); // pulido
        box(brow, false, 98, 109, -0.5F, -8.0F, -7.0F, 1, 3, 1, 0.1F); // hoja
        skull.addOrReplaceChild("steel", brow, PartPose.ZERO);
        for (boolean m : SIDES) {
            CubeListBuilder tusk = cubes();
            box(tusk, m, 90, 109, -0.5F, -0.5F, -3.0F, 1, 1, 3, 0.1F); // hoja
            box(tusk, m, 98, 109, -0.5F, -3.0F, -3.4F, 1, 3, 1, 0.0F); // hoja
            skull.addOrReplaceChild(m ? "left_tusk" : "right_tusk", tusk, PartPose.offset(m ? 3.0F : -3.0F, 3.0F, -7.6F));
        }
        CubeListBuilder eyes = cubes();
        for (boolean m : SIDES) {
            box(eyes, m, 18, 116, -4.05F, -1.0F, -8.1F, 2, 1, 1, 0.0F); // luz
        }
        skull.addOrReplaceChild("eyes", eyes, PartPose.ZERO);

        CubeListBuilder back = cubes();
        box(back, false, 30, 75, -4.0F, -5.2F, 2.0F, 8, 1, 7, 0.0F); // acero
        box(back, false, 62, 55, -5.0F, -4.5F, 5.0F, 10, 9, 1, 0.12F); // correa
        body2.addOrReplaceChild("butt", back, PartPose.offset(0.0F, 0.0F, 7.0F));
        return mesh;
    }

    // --- Baliza y bengala ---

    private static MeshDefinition beacon() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 40, 41, -2.5F, 14.0F, -2.5F, 5, 8, 5, 0.0F); // negro
        box(body, false, 60, 91, -2.5F, 13.5F, -2.5F, 5, 1, 5, 0.3F); // acero
        box(body, false, 60, 91, -2.5F, 21.0F, -2.5F, 5, 1, 5, 0.3F); // acero
        box(body, false, 0, 98, -1.0F, 10.0F, -1.0F, 2, 4, 2, 0.0F); // rojo
        box(body, false, 98, 66, 1.8F, 6.0F, 1.8F, 0, 8, 1, 0.0F); // acero
        PartDefinition part = mesh.getRoot().addOrReplaceChild("beacon", body, PartPose.ZERO);
        for (int i = 0; i < 3; i++) {
            CubeListBuilder foot = cubes();
            box(foot, false, 32, 83, -0.5F, 0.0F, -0.5F, 1, 7, 1, 0.0F); // acero
            float turn = i * 2.0944F;
            part.addOrReplaceChild("foot" + i, foot, PartPose.offsetAndRotation((float) Math.sin(turn) * 2.0F, 17.6F, (float) Math.cos(turn) * 2.0F, 0.5F, turn, 0.0F));
        }
        // Diez luces, cinco por delante y cinco por detras
        for (int i = 0; i < 10; i++) {
            CubeListBuilder light = cubes();
            box(light, false, 24, 116, -0.5F, -0.5F, -0.5F, 1, 1, 1, 0.0F); // luz
            part.addOrReplaceChild("light" + i, light, PartPose.offset(i / 5 == 0 ? -1.2F : 1.2F, 20.0F - i % 5 * 1.3F, -2.4F));
        }
        return mesh;
    }

    private static MeshDefinition flare() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 8, 83, -1.0F, -4.0F, -1.0F, 2, 6, 2, 0.0F); // rojo
        box(body, false, 78, 113, -1.0F, 2.0F, -1.0F, 2, 1, 2, 0.1F); // acero
        box(body, false, 86, 113, -1.0F, -5.0F, -1.0F, 2, 1, 2, 0.1F); // luz
        mesh.getRoot().addOrReplaceChild("flare", body, PartPose.ZERO);
        return mesh;
    }

    private static MeshDefinition jaw() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder plate = cubes();
        box(plate, false, 0, 104, -2.0F, -1.0F, -2.0F, 4, 1, 4, 0.0F); // negro
        mesh.getRoot().addOrReplaceChild("plate", plate, PartPose.ZERO);
        for (int i = 0; i < 2; i++) {
            CubeListBuilder jaw = cubes();
            box(jaw, false, 82, 104, -7.0F, -1.0F, 5.5F, 14, 2, 2, 0.0F); // hueso
            box(jaw, false, 16, 83, -7.0F, -1.0F, 0.0F, 2, 2, 6, 0.0F); // hueso
            box(jaw, true, 16, 83, -7.0F, -1.0F, 0.0F, 2, 2, 6, 0.0F); // hueso
            for (int tooth = 0; tooth < 5; tooth++) {
                box(jaw, false, 78, 104, -6.0F + tooth * 3.0F - i, -5.0F, 6.0F, 1, 4, 1, 0.15F); // hueso
            }
            mesh.getRoot().addOrReplaceChild("turn" + i, cubes(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, i * (float) Math.PI, 0.0F))
                    .addOrReplaceChild("jaw", jaw, PartPose.ZERO);
        }
        return mesh;
    }

    private static MeshDefinition log() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        for (int i = 0; i < 3; i++) {
            box(body, false, 70, 0, -18.0F + i * 12.0F, -4.0F, -4.0F, 12, 8, 8, 0.0F); // madera
        }
        for (int i = 0; i < 6; i++) {
            box(body, false, 22, 98, -16.0F + i * 6.0F, i % 2 * 3.0F - 2.5F, -9.0F, 1, 1, 5, 0.2F); // hueso
            box(body, false, 22, 98, -16.0F + i * 6.0F, i % 2 * 3.0F - 2.5F, 4.0F, 1, 1, 5, 0.2F); // hueso
        }
        mesh.getRoot().addOrReplaceChild("log", body, PartPose.ZERO);
        return mesh;
    }

    private static MeshDefinition spike() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 32, 25, -2.5F, -8.0F, -2.5F, 5, 10, 5, 0.0F); // hueso
        box(body, false, 114, 55, -1.5F, -15.0F, -1.5F, 3, 7, 3, 0.0F); // hueso
        box(body, false, 34, 98, -0.5F, -20.0F, -0.5F, 1, 5, 1, 0.2F); // hueso
        mesh.getRoot().addOrReplaceChild("spike", body, PartPose.ZERO);
        return mesh;
    }
}
