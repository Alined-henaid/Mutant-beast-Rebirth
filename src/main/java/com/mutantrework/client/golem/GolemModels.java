package com.mutantrework.client.golem;

import com.mutantrework.MutantRework;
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
import java.util.function.Consumer;

/**
 * Armadura de hielo y equipo del golem de nieve. El comentario al final de cada {@code box} es su material:
 * scripts/texturas_golem.py lee este archivo, reparte las coordenadas de textura y pinta.
 * Tras cambiar un cubo hay que volver a ejecutarlo.
 * <p>
 * El frente es -z, +y es abajo y el lado derecho del golem es -x.
 */
public enum GolemModels {
    ARMOR(rig -> armor(rig)),
    SPIKES(rig -> spikes(rig)),
    FORGE(rig -> forge(rig)),
    // En el orden de los bits de las piezas
    SKULL(rig -> skull(rig)),
    RIBS(rig -> ribs(rig)),
    GREAVES(rig -> greaves(rig)),
    BOOTS(rig -> boots(rig)),
    CROSSBOW(rig -> crossbow(rig)),
    LAUNCHERS(rig -> launchers(rig)),
    ENDER(rig -> ender(rig)),
    REDSTONE(rig -> redstone(rig)),
    ROCKET(null),
    MINI(null),
    AXE_FROST(null),
    EGG(null);

    public static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/golem_gear.png");
    /** Solo las partes que brillan, sobre negro. */
    public static final ResourceLocation GLOW = MutantRework.id("textures/entity/golem_gear_glow.png");
    private static final int TEXTURE_SIZE = 256;

    static final int PELVIS = 0, ABDOMEN = 1, CHEST = 2, HEAD = 3, INNER_HEAD = 4;
    /** Cuatro huesos cada uno: del hombro al puno. */
    static final int RIGHT_ARM = 5, LEFT_ARM = 9, RIGHT_LEG = 13, LEFT_LEG = 17;
    private static final int BONES = 21;
    private static final String[] LIMB = {"", "inner_", "fore_", "inner_fore_"};

    public final ModelLayerLocation layer = new ModelLayerLocation(MutantRework.id("golem_gear"), this.name().toLowerCase(Locale.ROOT));
    private final Consumer<CubeListBuilder[]> shape;

    GolemModels(Consumer<CubeListBuilder[]> shape) {
        this.shape = shape;
    }

    public LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        if (this.shape == null) {
            CubeListBuilder piece = CubeListBuilder.create();
            switch (this) {
                case ROCKET -> rocket(piece);
                case MINI -> mini(piece);
                case AXE_FROST -> axeFrost(piece);
                default -> egg(piece);
            }
            root.addOrReplaceChild("piece", piece, PartPose.ZERO);
        } else {
            CubeListBuilder[] rig = new CubeListBuilder[BONES];
            for (int i = 0; i < BONES; i++) rig[i] = CubeListBuilder.create();
            this.shape.accept(rig);
            PartDefinition pelvis = root.addOrReplaceChild("pelvis", rig[PELVIS], PartPose.ZERO);
            PartDefinition chest = pelvis.addOrReplaceChild("abdomen", rig[ABDOMEN], PartPose.ZERO).addOrReplaceChild("chest", rig[CHEST], PartPose.ZERO);
            chest.addOrReplaceChild("head", rig[HEAD], PartPose.ZERO).addOrReplaceChild("inner_head", rig[INNER_HEAD], PartPose.ZERO);
            limb(chest, rig, RIGHT_ARM, "arm1");
            limb(chest, rig, LEFT_ARM, "arm2");
            limb(pelvis, rig, RIGHT_LEG, "leg1");
            limb(pelvis, rig, LEFT_LEG, "leg2");
        }
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static void limb(PartDefinition parent, CubeListBuilder[] rig, int first, String name) {
        for (int i = 0; i < 4; i++) parent = parent.addOrReplaceChild(LIMB[i] + name, rig[first + i], PartPose.ZERO);
    }

    /** Los 21 huesos en el orden de {@link PosableGolem#mutantrework$bones()}. */
    static ModelPart[] bake(EntityModelSet models, GolemModels model) {
        ModelPart root = models.bakeLayer(model.layer);
        ModelPart[] bones = new ModelPart[BONES];
        bones[PELVIS] = root.getChild("pelvis");
        bones[ABDOMEN] = bones[PELVIS].getChild("abdomen");
        bones[CHEST] = bones[ABDOMEN].getChild("chest");
        bones[HEAD] = bones[CHEST].getChild("head");
        bones[INNER_HEAD] = bones[HEAD].getChild("inner_head");
        chain(bones, bones[CHEST], RIGHT_ARM, "arm1");
        chain(bones, bones[CHEST], LEFT_ARM, "arm2");
        chain(bones, bones[PELVIS], RIGHT_LEG, "leg1");
        chain(bones, bones[PELVIS], LEFT_LEG, "leg2");
        return bones;
    }

    private static void chain(ModelPart[] bones, ModelPart parent, int first, String name) {
        for (int i = 0; i < 4; i++) parent = bones[first + i] = parent.getChild(LIMB[i] + name);
    }

    /** Un cubo. Con {@code mirror} se refleja al otro lado y comparte la textura. */
    private static void box(CubeListBuilder part, boolean mirror, int u, int v, float x, float y, float z,
                            int w, int h, int d, float grow) {
        part.texOffs(u, v).mirror(mirror).addBox(mirror ? -x - w : x, y, z, w, h, d, new CubeDeformation(grow));
    }

    // --- Armadura de hielo: gris claro, se tine con el color del equipo ---

    private static void armor(CubeListBuilder[] rig) {
        box(rig[CHEST], false, 0, 0, -8.0F, -12.0F, -6.0F, 16, 12, 12, 0.8F); // peto
        box(rig[ABDOMEN], false, 44, 40, -5.0F, -6.0F, -4.0F, 10, 6, 8, 0.7F); // hielo
        box(rig[INNER_HEAD], false, 0, 24, -4.0F, -8.0F, -4.0F, 8, 8, 8, 1.1F); // casco
        box(rig[INNER_HEAD], false, 190, 81, -1.0F, -11.5F, -4.5F, 2, 3, 9, 0.0F); // filo
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            box(rig[(left ? LEFT_ARM : RIGHT_ARM) + 1], left, 148, 40, -4.5F, -2.0F, -4.0F, 7, 6, 8, 0.0F); // hombrera
            box(rig[(left ? LEFT_ARM : RIGHT_ARM) + 1], left, 196, 122, -5.5F, -3.0F, -1.5F, 5, 2, 3, 0.0F); // filo
            box(rig[(left ? LEFT_ARM : RIGHT_ARM) + 3], left, 178, 40, -3.0F, 1.0F, -3.0F, 6, 8, 6, 0.6F); // hielo
            box(rig[(left ? LEFT_LEG : RIGHT_LEG) + 1], left, 142, 81, -3.0F, 0.0F, -3.0F, 6, 6, 6, 0.6F); // hielo
            box(rig[(left ? LEFT_LEG : RIGHT_LEG) + 3], left, 0, 68, -3.0F, 1.0F, -3.0F, 6, 7, 6, 0.6F); // hielo
            box(rig[(left ? LEFT_LEG : RIGHT_LEG) + 3], left, 212, 122, -2.0F, 0.0F, -4.4F, 4, 3, 2, 0.0F); // filo
        }
    }

    // --- Hacha: picos por todas partes ---

    private static void spikes(CubeListBuilder[] rig) {
        for (int i = 0; i < 3; i++) {
            // Tres por la espalda, mas largos arriba
            box(rig[CHEST], false, 182, 114, -1.5F, -11.0F + i * 4.0F, 6.5F, 3, 3, 4, 0.0F); // pico
            box(rig[CHEST], false, 10, 129, -1.0F, -11.5F + i * 4.0F, 10.0F, 2, 2, 3, 0.0F); // punta
        }
        box(rig[INNER_HEAD], false, 234, 114, -1.0F, -14.5F, -4.0F, 2, 5, 2, 0.0F); // punta
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            int arm = left ? LEFT_ARM : RIGHT_ARM;
            box(rig[INNER_HEAD], left, 118, 122, -5.0F, -13.0F, -3.0F, 2, 4, 2, 0.0F); // punta
            box(rig[INNER_HEAD], left, 118, 122, -5.5F, -12.0F, 1.0F, 2, 4, 2, 0.0F); // punta
            box(rig[arm + 1], left, 196, 114, -4.0F, -6.0F, -3.0F, 3, 4, 3, 0.0F); // pico
            box(rig[arm + 1], left, 118, 122, -3.5F, -9.0F, -2.5F, 2, 4, 2, 0.0F); // punta
            box(rig[arm + 1], left, 94, 122, -3.5F, -5.0F, 1.0F, 3, 3, 3, 0.0F); // pico
            box(rig[arm + 1], left, 20, 129, -3.0F, -7.0F, 1.5F, 2, 3, 2, 0.0F); // punta
            box(rig[arm + 1], left, 106, 129, -8.0F, 0.0F, -1.0F, 4, 2, 2, 0.0F); // punta
            box(rig[arm + 3], left, 118, 129, -6.5F, 3.0F, -1.0F, 3, 2, 2, 0.0F); // punta
            box(rig[arm + 3], left, 118, 129, -6.5F, 7.0F, -1.0F, 3, 2, 2, 0.0F); // punta
            box(rig[(left ? LEFT_LEG : RIGHT_LEG) + 3], left, 10, 129, -1.0F, 0.5F, -7.0F, 2, 2, 3, 0.0F); // punta
        }
        box(rig[CHEST], false, 58, 104, -3.5F, -9.5F, -8.0F, 7, 7, 2, 0.0F); // emblema
    }

    // --- Hacha: armadura de metal helado con un horno dentro ---

    private static void forge(CubeListBuilder[] rig) {
        // Pecho: placa remachada con el nucleo en medio
        box(rig[CHEST], false, 56, 0, -8.0F, -12.0F, -6.0F, 16, 12, 12, 0.9F); // plancha
        box(rig[CHEST], false, 44, 81, -5.0F, -10.5F, -8.4F, 10, 10, 2, 0.0F); // marco
        box(rig[CHEST], false, 128, 93, -4.0F, -9.5F, -9.6F, 8, 8, 2, 0.0F); // reactor
        box(rig[CHEST], false, 156, 68, -7.0F, -13.8F, -3.5F, 14, 2, 10, 0.2F); // marco
        box(rig[CHEST], false, 104, 68, -7.5F, -14.4F, -3.8F, 15, 1, 11, 0.1F); // escarcha
        // Espalda: horno con su bobina
        box(rig[CHEST], false, 188, 54, -3.5F, -11.0F, 6.5F, 7, 9, 4, 0.0F); // rejilla
        box(rig[CHEST], false, 78, 114, -4.0F, -12.5F, 6.3F, 8, 2, 5, 0.0F); // marco
        box(rig[CHEST], false, 50, 114, -5.0F, -2.5F, 6.8F, 10, 3, 4, 0.0F); // bobina
        box(rig[ABDOMEN], false, 80, 40, -5.0F, -6.0F, -4.0F, 10, 6, 8, 0.8F); // rejilla
        box(rig[ABDOMEN], false, 0, 81, -6.0F, -1.5F, -5.0F, 12, 2, 10, 0.1F); // marco
        // Casco abierto por delante, con un faro y una cresta de hielo
        box(rig[INNER_HEAD], false, 32, 24, -4.0F, -8.0F, -4.0F, 8, 8, 8, 1.2F); // yelmo
        box(rig[INNER_HEAD], false, 0, 129, -1.5F, -9.2F, -6.4F, 3, 3, 2, 0.0F); // faro
        box(rig[INNER_HEAD], false, 86, 93, -1.0F, -11.0F, -3.5F, 2, 3, 8, 0.0F); // marco
        box(rig[INNER_HEAD], false, 134, 122, -0.5F, -14.0F, -1.0F, 1, 4, 2, 0.0F); // carambano
        box(rig[INNER_HEAD], false, 36, 129, -0.5F, -13.0F, 2.0F, 1, 3, 2, 0.0F); // carambano
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            int arm = left ? LEFT_ARM : RIGHT_ARM;
            int leg = left ? LEFT_LEG : RIGHT_LEG;
            box(rig[CHEST], left, 0, 114, -7.9F, -9.5F, -7.9F, 3, 7, 1, 0.0F); // rejilla
            box(rig[CHEST], left, 130, 24, -7.5F, -14.0F, 7.0F, 3, 13, 3, 0.0F); // cobre
            box(rig[CHEST], left, 128, 104, -8.0F, -19.0F, 6.5F, 4, 5, 4, 0.0F); // escape
            box(rig[CHEST], left, 160, 129, -5.0F, -3.5F, 7.5F, 2, 2, 2, 0.2F); // cobre
            box(rig[CHEST], left, 42, 129, -8.0F, 0.9F, -6.8F, 1, 4, 1, 0.1F); // carambano
            box(rig[CHEST], left, 182, 129, -5.5F, 0.9F, -6.9F, 1, 3, 1, 0.0F); // carambano
            box(rig[CHEST], left, 140, 122, -3.0F, 0.9F, -6.8F, 1, 5, 1, 0.0F); // carambano
            box(rig[INNER_HEAD], left, 8, 114, -6.4F, -7.0F, -1.5F, 2, 4, 4, 0.0F); // escape
            box(rig[arm + 1], left, 64, 24, -5.5F, -3.0F, -4.5F, 8, 7, 9, 0.0F); // plancha
            box(rig[arm + 1], left, 68, 81, -6.0F, -3.8F, -5.0F, 9, 2, 10, 0.1F); // escarcha
            box(rig[arm + 1], left, 28, 114, -6.5F, -0.5F, -2.5F, 1, 3, 5, 0.0F); // rejilla
            box(rig[arm + 1], left, 208, 114, -4.0F, -7.0F, -1.5F, 3, 4, 3, 0.0F); // escape
            box(rig[arm + 1], left, 42, 129, -5.4F, 4.0F, -4.2F, 1, 4, 1, 0.0F); // carambano
            box(rig[arm + 1], left, 182, 129, -5.4F, 4.0F, -1.0F, 1, 3, 1, 0.0F); // carambano
            box(rig[arm + 1], left, 140, 122, -5.4F, 4.0F, 2.5F, 1, 5, 1, 0.0F); // carambano
            box(rig[arm + 3], left, 212, 24, -3.0F, 1.0F, -3.0F, 6, 9, 6, 0.8F); // plancha
            box(rig[arm + 3], left, 220, 81, -4.0F, 3.0F, -4.0F, 8, 3, 8, 0.1F); // bobina
            box(rig[arm + 3], left, 148, 93, -4.0F, 8.0F, -4.0F, 8, 2, 8, 0.2F); // marco
            box(rig[arm + 3], left, 106, 93, -5.0F, 0.0F, -1.0F, 2, 9, 2, 0.0F); // cobre
            box(rig[arm + 3], left, 182, 129, -1.0F, 10.2F, 3.4F, 1, 3, 1, 0.0F); // carambano
            box(rig[leg + 1], left, 166, 81, -3.0F, 0.0F, -3.0F, 6, 6, 6, 0.7F); // plancha
            box(rig[leg + 1], left, 8, 122, -4.6F, 0.5F, -1.5F, 1, 4, 3, 0.0F); // rejilla
            box(rig[leg + 3], left, 24, 68, -3.0F, 1.0F, -3.0F, 6, 7, 6, 0.7F); // plancha
            box(rig[leg + 3], left, 20, 122, -3.0F, -1.0F, -5.0F, 6, 4, 2, 0.0F); // marco
            box(rig[leg + 3], left, 218, 129, -2.0F, 3.5F, -4.4F, 4, 2, 1, 0.0F); // rejilla
            box(rig[leg + 3], left, 32, 93, -3.5F, 5.5F, -6.0F, 7, 2, 9, 0.2F); // marco
            box(rig[leg + 3], left, 72, 129, -3.5F, 4.8F, -6.2F, 7, 1, 3, 0.25F); // escarcha
        }
    }

    // --- Esqueleto: exoesqueleto de hielo celeste ---

    private static void skull(CubeListBuilder[] rig) {
        box(rig[INNER_HEAD], false, 180, 24, -4.0F, -8.0F, -4.0F, 8, 7, 8, 1.5F); // craneo
        box(rig[INNER_HEAD], false, 176, 122, -3.5F, -0.5F, -5.5F, 7, 2, 3, 0.0F); // mandibula
        for (int side = 0; side < 2; side++) {
            box(rig[INNER_HEAD], side == 1, 164, 104, -7.0F, -10.0F, -1.0F, 2, 6, 3, 0.0F); // hueso
        }
    }

    private static void ribs(CubeListBuilder[] rig) {
        box(rig[CHEST], false, 142, 24, -1.5F, -12.5F, 7.0F, 3, 14, 2, 0.0F); // hueso
        box(rig[CHEST], false, 76, 93, -1.5F, -11.0F, -8.4F, 3, 9, 2, 0.0F); // hueso
        for (int i = 0; i < 4; i++) {
            box(rig[CHEST], false, 56, 54, -8.0F, -11.0F + i * 3.0F, -6.0F, 16, 1, 12, 1.4F); // costilla
        }
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            int arm = left ? LEFT_ARM : RIGHT_ARM;
            box(rig[arm + 1], left, 210, 54, -5.0F, -2.8F, -4.5F, 7, 4, 9, 0.2F); // craneal
            box(rig[arm + 1], left, 114, 93, -4.0F, 1.0F, -1.0F, 1, 9, 2, 0.0F); // hueso
            box(rig[arm + 3], left, 96, 68, -4.4F, 0.0F, -1.5F, 1, 10, 3, 0.0F); // hueso
        }
    }

    private static void greaves(CubeListBuilder[] rig) {
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            int leg = left ? LEFT_LEG : RIGHT_LEG;
            box(rig[leg + 1], left, 120, 93, -4.5F, -0.5F, -1.5F, 1, 8, 3, 0.0F); // hueso
            box(rig[leg + 1], left, 104, 114, -3.0F, 1.0F, -3.0F, 6, 1, 6, 1.0F); // costilla
            box(rig[leg + 1], left, 104, 114, -3.0F, 4.0F, -3.0F, 6, 1, 6, 1.0F); // costilla
            box(rig[leg + 3], left, 36, 122, -2.5F, -1.0F, -5.0F, 5, 4, 2, 0.0F); // craneal
        }
    }

    private static void boots(CubeListBuilder[] rig) {
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            int leg = left ? LEFT_LEG : RIGHT_LEG;
            box(rig[leg + 3], left, 0, 104, -3.0F, 4.0F, -3.0F, 6, 4, 6, 1.1F); // craneal
            box(rig[leg + 3], left, 10, 129, -3.0F, 6.0F, -6.5F, 2, 2, 3, 0.0F); // punta
            box(rig[leg + 3], left, 10, 129, 1.0F, 6.0F, -6.5F, 2, 2, 3, 0.0F); // punta
        }
    }

    /** A lo largo del antebrazo derecho: apunta hacia +y. */
    private static void crossbow(CubeListBuilder[] rig) {
        CubeListBuilder arm = rig[RIGHT_ARM + 3];
        box(arm, false, 156, 0, -1.5F, 4.0F, -6.5F, 3, 17, 3, 0.0F); // hueso
        box(arm, false, 24, 104, -2.0F, 3.0F, -5.0F, 4, 7, 3, 0.0F); // craneal
        box(arm, false, 248, 0, -0.5F, 8.0F, -7.4F, 1, 16, 1, 0.0F); // brillo
        box(arm, false, 28, 129, -1.0F, 23.0F, -7.9F, 2, 3, 2, 0.0F); // brillo
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            box(arm, left, 92, 129, -6.5F, 18.0F, -6.0F, 5, 2, 2, 0.0F); // punta
            box(arm, left, 92, 129, -10.5F, 16.5F, -6.0F, 5, 2, 2, 0.0F); // punta
            box(arm, left, 128, 129, -12.5F, 14.0F, -5.5F, 3, 3, 1, 0.0F); // punta
            box(arm, left, 0, 134, -11.0F, 13.5F, -5.4F, 11, 1, 1, -0.25F); // brillo
        }
    }

    // --- Creeper: calabazas lanzacohetes en los brazos ---

    private static void launchers(CubeListBuilder[] rig) {
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            CubeListBuilder arm = rig[(left ? LEFT_ARM : RIGHT_ARM) + 3];
            box(arm, left, 112, 0, -5.5F, 3.0F, -5.5F, 11, 11, 11, 0.0F); // calabaza
            box(arm, left, 106, 81, -4.5F, 14.0F, -4.5F, 9, 3, 9, 0.0F); // boca
            box(arm, left, 104, 104, -3.0F, 15.0F, -3.0F, 6, 3, 6, 0.0F); // cohete
            box(arm, left, 46, 129, -5.5F, 1.0F, -1.0F, 11, 2, 2, 0.0F); // acero
            box(arm, left, 166, 114, -2.0F, 0.0F, -2.0F, 4, 3, 4, 0.0F); // tallo
        }
        box(rig[CHEST], false, 152, 114, -2.5F, -9.0F, -8.0F, 5, 5, 2, 0.0F); // nucleo
        box(rig[CHEST], false, 152, 24, -5.0F, -12.0F, 6.5F, 10, 11, 4, 0.0F); // acero
        box(rig[CHEST], false, 106, 122, -4.0F, -14.0F, 7.0F, 3, 3, 3, 0.0F); // cohete
        box(rig[CHEST], false, 106, 122, 1.0F, -14.0F, 7.0F, 3, 3, 3, 0.0F); // cohete
    }

    // --- Creeper: placas, cables y luces de redstone sobre la armadura ---

    private static void redstone(CubeListBuilder[] rig) {
        box(rig[CHEST], false, 204, 68, -7.0F, -13.9F, -4.0F, 14, 2, 10, 0.1F); // chasis
        box(rig[CHEST], false, 194, 104, -3.5F, -9.5F, 10.4F, 7, 7, 1, 0.0F); // circuito
        box(rig[ABDOMEN], false, 112, 54, -6.0F, -3.5F, -5.0F, 12, 3, 10, 0.1F); // chasis
        box(rig[ABDOMEN], false, 136, 129, -1.5F, -3.5F, -6.0F, 3, 3, 1, 0.1F); // lampara
        box(rig[INNER_HEAD], false, 196, 129, -5.0F, -9.3F, -6.0F, 10, 2, 1, 0.1F); // chasis
        box(rig[INNER_HEAD], false, 228, 129, -1.0F, -9.3F, -6.6F, 2, 2, 1, 0.1F); // lampara
        box(rig[INNER_HEAD], false, 144, 122, 3.6F, -14.0F, 1.0F, 1, 5, 1, 0.0F); // palo
        box(rig[INNER_HEAD], false, 168, 129, 3.1F, -15.5F, 0.5F, 2, 2, 2, 0.0F); // luz
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            int arm = left ? LEFT_ARM : RIGHT_ARM;
            int leg = left ? LEFT_LEG : RIGHT_LEG;
            box(rig[CHEST], left, 64, 93, -7.8F, -11.5F, -7.8F, 5, 10, 1, 0.0F); // circuito
            box(rig[CHEST], left, 28, 54, -6.8F, -14.8F, -5.5F, 1, 1, 13, 0.1F); // cable
            box(rig[CHEST], left, 186, 129, -6.8F, -14.3F, -8.0F, 1, 3, 1, 0.1F); // cable
            box(rig[CHEST], left, 16, 122, -7.5F, -16.5F, 7.5F, 1, 6, 1, 0.0F); // palo
            box(rig[CHEST], left, 168, 129, -8.0F, -18.0F, 7.0F, 2, 2, 2, 0.0F); // luz
            box(rig[INNER_HEAD], left, 40, 114, -6.2F, -6.5F, -2.0F, 1, 4, 4, 0.0F); // chasis
            box(rig[INNER_HEAD], left, 190, 129, -6.8F, -5.5F, -1.0F, 1, 2, 2, 0.0F); // lampara
            box(rig[arm + 1], left, 202, 40, -5.6F, -3.4F, -4.5F, 6, 5, 9, 0.0F); // chasis
            box(rig[arm + 1], left, 148, 122, -6.2F, -2.2F, -1.5F, 1, 3, 3, 0.0F); // lampara
            box(rig[arm + 1], left, 174, 104, -4.6F, 1.5F, -2.5F, 1, 8, 1, 0.1F); // cable
            box(rig[arm + 1], left, 174, 104, -4.6F, 1.5F, 1.5F, 1, 8, 1, 0.1F); // cable
            box(rig[arm + 3], left, 76, 104, -3.5F, -0.5F, -3.5F, 7, 2, 7, 0.3F); // chasis
            box(rig[arm + 3], left, 212, 81, -6.3F, 4.0F, -1.5F, 1, 9, 3, 0.0F); // circuito
            box(rig[leg + 1], left, 48, 104, -4.5F, 0.0F, -2.0F, 1, 6, 4, 0.0F); // circuito
            box(rig[leg + 3], left, 50, 122, -2.5F, -1.0F, -5.2F, 5, 4, 2, 0.0F); // chasis
            box(rig[leg + 3], left, 228, 129, -1.0F, 0.0F, -5.8F, 2, 2, 1, 0.0F); // lampara
            box(rig[leg + 3], left, 212, 93, -3.5F, 5.5F, -5.0F, 7, 2, 8, 0.2F); // chasis
        }
    }

    // --- Enderman: su mano sobre la derecha y cristales morados ---

    private static void ender(CubeListBuilder[] rig) {
        CubeListBuilder arm = rig[RIGHT_ARM + 3];
        box(arm, false, 116, 40, -4.0F, 7.0F, -4.0F, 8, 6, 8, 0.0F); // vacio
        for (int i = 0; i < 3; i++) {
            box(arm, false, 20, 114, -4.0F + i * 3.0F, 13.0F, -4.5F, 2, 6, 2, 0.0F); // vacio
            box(arm, false, 176, 129, -4.0F + i * 3.0F, 19.0F, -4.0F, 2, 3, 1, 0.0F); // morado
        }
        box(arm, false, 242, 114, -1.0F, 12.0F, 2.5F, 2, 5, 2, 0.0F); // vacio
        box(arm, false, 224, 122, -2.0F, 8.0F, -4.6F, 4, 4, 1, 0.0F); // morado
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            box(rig[(left ? LEFT_ARM : RIGHT_ARM) + 1], left, 0, 122, -4.0F, -6.0F, -1.5F, 2, 5, 2, 0.0F); // morado
            box(rig[(left ? LEFT_ARM : RIGHT_ARM) + 1], left, 126, 122, -1.5F, -4.5F, 0.5F, 2, 4, 2, 0.0F); // morado
            box(rig[CHEST], left, 38, 104, -6.0F, -10.0F, 6.5F, 3, 8, 2, 0.0F); // morado
        }
        box(rig[CHEST], false, 224, 122, -2.0F, -9.0F, -7.5F, 4, 4, 1, 0.0F); // morado
    }

    // --- Sueltos ---

    /** Calabaza cohete: avanza hacia -z. */
    private static void rocket(CubeListBuilder part) {
        box(part, false, 98, 24, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F); // calabaza
        box(part, false, 234, 104, -2.0F, -2.0F, 4.0F, 4, 4, 4, 0.0F); // acero
        box(part, false, 144, 129, -1.5F, -1.5F, 7.5F, 3, 3, 1, 0.0F); // nucleo
        for (int side = 0; side < 2; side++) {
            box(part, side == 1, 76, 122, -6.0F, -0.5F, 3.0F, 4, 1, 5, 0.0F); // acero
        }
        box(part, false, 178, 104, -0.5F, -6.0F, 3.0F, 1, 4, 5, 0.0F); // acero
    }

    /** Escarcha, carambanos y bobina del hacha, con el origen del hacha: el mango va hacia -z y el filo hacia +y. */
    private static void axeFrost(CubeListBuilder part) {
        box(part, false, 48, 68, -2.5F, -3.5F, -31.0F, 5, 7, 6, 0.1F); // reactor
        box(part, false, 220, 114, -1.5F, -1.5F, -22.0F, 3, 3, 4, 0.2F); // bobina
        box(part, false, 144, 104, -1.5F, -7.5F, -31.5F, 3, 2, 7, 0.0F); // escarcha
        box(part, false, 0, 54, -1.5F, 3.5F, -33.4F, 3, 3, 11, -0.1F); // escarcha
        box(part, false, 156, 122, -0.5F, 11.0F, -21.5F, 1, 2, 4, 0.0F); // carambano
        box(part, false, 140, 122, -0.5F, 1.0F, -23.0F, 1, 5, 1, 0.0F); // carambano
        box(part, false, 182, 129, -0.5F, 1.0F, -20.5F, 1, 3, 1, 0.0F); // carambano
    }

    /** Huevo mecanizado, centrado: +y es abajo y el nucleo mira hacia -z. */
    private static void egg(CubeListBuilder part) {
        box(part, false, 234, 122, -2.0F, -8.0F, -2.0F, 4, 1, 4, 0.0F); // marco
        box(part, false, 210, 104, -3.0F, -7.0F, -3.0F, 6, 2, 6, 0.0F); // marco
        box(part, false, 0, 93, -4.0F, -5.0F, -4.0F, 8, 3, 8, 0.0F); // cascaron
        box(part, false, 168, 0, -5.0F, -2.0F, -5.0F, 10, 7, 10, 0.0F); // cascaron
        box(part, false, 180, 93, -4.0F, 5.0F, -4.0F, 8, 2, 8, 0.0F); // cascaron
        box(part, false, 128, 114, -3.0F, 7.0F, -3.0F, 6, 1, 6, 0.0F); // marco
        box(part, false, 0, 40, -5.5F, 0.0F, -5.5F, 11, 3, 11, 0.0F); // marco
        box(part, false, 64, 122, -2.5F, -1.0F, -6.5F, 5, 5, 1, 0.0F); // nucleo
        box(part, false, 234, 129, -0.5F, -10.0F, -0.5F, 1, 2, 1, 0.0F); // luz
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            box(part, left, 166, 122, -6.5F, 0.5F, -2.0F, 1, 2, 4, 0.0F); // rejilla
            box(part, left, 190, 104, -5.0F, -5.0F, 1.0F, 1, 8, 1, 0.1F); // cobre
        }
    }

    /** Pies en el origen. */
    private static void mini(CubeListBuilder part) {
        box(part, false, 208, 0, -5.0F, -7.0F, -5.0F, 10, 7, 10, 0.0F); // nieve
        box(part, false, 156, 54, -4.0F, -12.0F, -4.0F, 8, 5, 8, 0.0F); // nieve
        box(part, false, 98, 24, -4.0F, -20.0F, -4.0F, 8, 8, 8, 0.0F); // calabaza
        for (int side = 0; side < 2; side++) {
            boolean left = side == 1;
            box(part, left, 70, 68, -8.0F, -13.0F, -6.0F, 4, 4, 9, 0.0F); // acero
            box(part, left, 152, 129, -7.5F, -12.5F, -7.0F, 3, 3, 1, 0.0F); // cohete
        }
    }
}
