package com.mutantrework.client.creeper;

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
 * Robot, equipo militar y artilugios del creeper mutante. El comentario al final de cada {@code box} es su material:
 * scripts/texturas_creeper.py lee este archivo, reparte las coordenadas de textura y pinta.
 * Tras cambiar un cubo hay que volver a ejecutarlo.
 * <p>
 * En la cabeza y el cuello del creeper, -y es adelante y +z es arriba. El lado derecho del creeper es -x.
 * Lo que empieza por "late" solo se ve sin piel ni disfraz.
 */
public enum CreeperModels {
    ROBOT(CreeperModels::robot),
    GEAR(CreeperModels::gear),
    ARMOR(CreeperModels::armor),
    HEAVY_HELMET(() -> loose(0.0F, 7.0F, -3.0F, CreeperModels::heavyHelmet)),
    HEAVY_KNEE(() -> loose(0.0F, -3.0F, 6.0F, part -> heavyKnee(part, false))),
    LOOSE_HELMET(() -> loose(3.0F, 6.0F, -4.0F, CreeperModels::helmet)),
    LOOSE_PACK(() -> loose(0.0F, 5.0F, -6.0F, CreeperModels::pack)),
    LOOSE_BOOT(() -> loose(0.0F, -16.0F, 0.0F, CreeperModels::boot)),
    LOOSE_PLATE(() -> loose(0.0F, -5.0F, 1.0F, CreeperModels::chestPlate)),
    LOOSE_SIDE(() -> loose(1.5F, -6.0F, 0.0F, part -> sidePlate(part, false))),
    LOOSE_COG(() -> loose(0.0F, 0.0F, 0.0F, CreeperModels::cog)),
    LOOSE_NUT(() -> loose(0.0F, 0.0F, 0.0F, CreeperModels::nut)),
    SILO(CreeperModels::silo),
    HATCH(CreeperModels::hatch),
    DRILL(CreeperModels::drill),
    DRONE(CreeperModels::drone),
    PARACHUTE(CreeperModels::parachute),
    TORCH(CreeperModels::torch);

    public static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/creeper_gear.png");
    /** Solo las partes que brillan, sobre negro. */
    public static final ResourceLocation GLOW = MutantRework.id("textures/entity/creeper_gear_glow.png");
    private static final ResourceLocation END_TEXTURE = MutantRework.id("textures/entity/creeper_gear_end.png");
    private static final ResourceLocation END_GLOW = MutantRework.id("textures/entity/creeper_gear_end_glow.png");

    /** @param end netherite, redstone y morado */
    public static ResourceLocation texture(boolean end) {
        return end ? END_TEXTURE : TEXTURE;
    }

    public static ResourceLocation glow(boolean end) {
        return end ? END_GLOW : GLOW;
    }
    private static final int TEXTURE_SIZE = 256;
    private static final boolean[] SIDES = {false, true};

    public final ModelLayerLocation layer = new ModelLayerLocation(MutantRework.id("creeper_gear"), this.name().toLowerCase(java.util.Locale.ROOT));
    private final Supplier<MeshDefinition> mesh;

    CreeperModels(Supplier<MeshDefinition> mesh) {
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

    private interface Shape {
        void add(CubeListBuilder part);
    }

    /** Pieza suelta, con su centro en el origen. */
    private static MeshDefinition loose(float x, float y, float z, Shape shape) {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder part = cubes();
        shape.add(part);
        mesh.getRoot().addOrReplaceChild("piece", part, PartPose.offset(x, y, z));
        return mesh;
    }

    // --- Huesos: mismos nombres y posiciones que el creeper mutante ---

    private record Bones(MeshDefinition mesh, PartDefinition pelvis, PartDefinition body, PartDefinition neck, PartDefinition head) {
        static Bones of(CubeListBuilder pelvis, CubeListBuilder body, CubeListBuilder neck, CubeListBuilder head) {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition hip = mesh.getRoot().addOrReplaceChild("pelvis", pelvis, PartPose.offset(0.0F, 14.0F, -3.0F));
            PartDefinition trunk = hip.addOrReplaceChild("body", body, PartPose.offset(0.0F, -12.0F, 0.0F));
            PartDefinition throat = trunk.addOrReplaceChild("neck", neck, PartPose.offset(0.0F, -11.0F, 1.0F));
            return new Bones(mesh, hip, trunk, throat, throat.addOrReplaceChild("head", head, PartPose.offset(0.0F, -12.0F, 1.0F)));
        }

        /** En el original, la pata "right" es la de +x. */
        PartDefinition leg(boolean front, boolean mirror, CubeListBuilder cubes) {
            float side = mirror ? -1.0F : 1.0F;
            return this.pelvis.addOrReplaceChild((front ? "front_" : "back_") + (mirror ? "left_leg" : "right_leg"), cubes,
                    front ? PartPose.offset(3.0F * side, 0.0F, 0.0F) : PartPose.offset(2.0F * side, -2.0F, 4.0F));
        }

        static PartDefinition foreLeg(PartDefinition leg, boolean front, boolean mirror, CubeListBuilder cubes) {
            return leg.addOrReplaceChild((front ? "front_" : "back_") + (mirror ? "left_fore_leg" : "right_fore_leg"), cubes,
                    PartPose.offset(0.0F, -4.0F, front ? -14.0F : 14.0F));
        }
    }

    // --- Robot: cabe entero debajo de la piel, menos lo que empieza por late y las placas ---

    private static MeshDefinition robot() {
        CubeListBuilder pelvis = cubes();
        box(pelvis, false, 20, 0, -4.5F, -13.5F, -3.5F, 9, 13, 7, 0.0F); // acero
        box(pelvis, false, 212, 51, -4.5F, -4.0F, -3.5F, 9, 3, 7, 0.25F); // cobre

        CubeListBuilder body = cubes();
        box(body, false, 204, 0, -4.0F, -13.5F, 1.0F, 8, 15, 2, 0.0F); // circuito
        for (boolean m : SIDES) {
            box(body, m, 194, 0, -4.0F, -13.5F, -2.4F, 1, 15, 4, 0.02F); // acero
        }
        box(body, false, 32, 81, -3.0F, -13.5F, -2.4F, 6, 4, 4, 0.0F); // acero
        box(body, false, 96, 96, -3.0F, 0.8F, -2.4F, 6, 1, 4, 0.0F); // acero

        CubeListBuilder neck = cubes();
        box(neck, false, 214, 62, -3.5F, -4.0F, -2.5F, 7, 4, 5, 0.0F); // acero
        box(neck, false, 202, 81, -2.5F, -7.0F, -2.0F, 5, 3, 4, 0.0F); // cobre

        CubeListBuilder head = cubes();
        box(head, false, 52, 0, -4.5F, -11.5F, -4.5F, 9, 11, 9, 0.0F); // craneo
        box(head, false, 156, 81, -3.0F, -0.6F, -2.5F, 6, 2, 5, 0.0F); // madera

        Bones bones = Bones.of(pelvis, body, neck, head);
        robotHips(bones.pelvis);
        robotChest(bones.body);
        robotBack(bones.body);
        robotNeck(bones.neck);
        robotHead(bones.head);
        for (boolean m : SIDES) {
            robotFrontLeg(bones, m);
            robotBackLeg(bones, m);
        }
        plates(bones.body);
        for (boolean m : SIDES) gun(bones.body, m, m ? "gun1" : "gun0", PartPose.offset(m ? -8.6F : 8.6F, -10.5F, -2.0F));
        return bones.mesh;
    }

    private static void robotHips(PartDefinition pelvis) {
        CubeListBuilder hips = cubes();
        for (boolean m : SIDES) {
            box(hips, m, 132, 62, -5.6F, -11.0F, -2.5F, 1, 5, 5, 0.0F); // engranaje
            box(hips, m, 144, 62, -5.2F, -5.0F, -3.0F, 1, 4, 6, 0.0F); // chapa
        }
        box(hips, false, 88, 89, -3.5F, -9.0F, -4.3F, 7, 5, 1, 0.0F); // rejilla
        pelvis.addOrReplaceChild("late_hips", hips, PartPose.ZERO);
    }

    private static void robotChest(PartDefinition body) {
        CubeListBuilder core = cubes();
        box(core, false, 0, 96, -1.5F, -1.5F, -1.5F, 3, 3, 3, 0.0F); // nucleo
        body.addOrReplaceChild("core", core, PartPose.offset(0.0F, -4.3F, -0.6F));
        CubeListBuilder coils = cubes();
        box(coils, false, 148, 96, -1.5F, -9.4F, -2.0F, 3, 2, 3, 0.0F); // bobina
        box(coils, false, 148, 96, -1.5F, -1.2F, -2.0F, 3, 2, 3, 0.0F); // bobina
        body.addOrReplaceChild("coils", coils, PartPose.ZERO);
        // Se abren como una flor: bisagra en el borde de fuera
        for (int i = 0; i < 4; i++) {
            boolean left = i % 2 == 1;
            CubeListBuilder petal = cubes();
            box(petal, left, 182, 89, 0.0F, 0.0F, -1.0F, 4, 5, 1, 0.0F); // petalo
            body.addOrReplaceChild("petal" + i, petal, PartPose.offset(left ? 4.0F : -4.0F, i < 2 ? -9.4F : -4.3F, -2.4F));
        }
    }

    private static void robotBack(PartDefinition body) {
        CubeListBuilder frame = cubes();
        for (boolean m : SIDES) {
            box(frame, m, 244, 22, -5.5F, -10.0F, -2.0F, 1, 11, 3, 0.0F); // riel
            box(frame, m, 52, 81, 2.6F, -18.0F, -1.0F, 2, 6, 2, 0.0F); // chimenea
        }
        PartDefinition back = body.addOrReplaceChild("late_back", frame, PartPose.offset(0.0F, 0.0F, 3.2F));
        CubeListBuilder barrels = cubes();
        for (int i = 0; i < 6; i++) {
            box(barrels, false, 180, 51, -4.0F + i % 3 * 3, -5.0F, i / 3 * 3, 2, 9, 2, 0.0F); // tubo
        }
        box(barrels, false, 208, 72, -4.5F, -1.0F, -0.5F, 9, 2, 6, 0.0F); // chapa
        PartDefinition tubes = back.addOrReplaceChild("tubes", barrels, PartPose.offsetAndRotation(0.0F, -6.0F, 0.0F, -0.4F, 0.0F, 0.0F));
        for (int i = 0; i < 6; i++) {
            CubeListBuilder lid = cubes();
            box(lid, false, 86, 102, 0.0F, -1.0F, 0.0F, 2, 1, 2, 0.15F); // tapa
            tubes.addOrReplaceChild("lid" + i, lid, PartPose.offset(-4.0F + i % 3 * 3, -5.0F, i / 3 * 3));
        }
        CubeListBuilder launcher = cubes();
        box(launcher, false, 192, 38, -1.5F, -1.5F, -7.0F, 3, 3, 9, 0.0F); // tubo
        box(launcher, false, 32, 102, -1.0F, -1.0F, -9.0F, 2, 2, 2, 0.0F); // broca
        box(launcher, false, 220, 81, -2.0F, 0.5F, -2.0F, 4, 3, 4, 0.0F); // chapa
        back.addOrReplaceChild("launcher", launcher, PartPose.offset(-6.0F, -14.0F, -2.0F));
    }

    private static void robotNeck(PartDefinition neck) {
        CubeListBuilder rod = cubes();
        box(rod, false, 168, 51, -1.5F, -8.0F, -1.5F, 3, 8, 3, 0.0F); // varilla
        neck.addOrReplaceChild("rod", rod, PartPose.offset(0.0F, -5.0F, 0.0F));
        for (int i = 0; i < 2; i++) {
            CubeListBuilder hose = cubes();
            box(hose, i == 1, 188, 51, -0.5F, -10.0F, -0.5F, 1, 10, 1, 0.0F); // manguera
            neck.addOrReplaceChild("hose" + i, hose, PartPose.offset(i == 0 ? -2.9F : 2.9F, -3.0F, 1.0F));
        }
    }

    private static void robotHead(PartDefinition head) {
        for (int i = 0; i < 2; i++) {
            CubeListBuilder eye = cubes();
            box(eye, i == 1, 244, 96, -1.5F, -0.4F, -1.5F, 3, 1, 3, 0.0F); // ojo
            head.addOrReplaceChild("eye" + i, eye, PartPose.offset(i == 0 ? -2.5F : 2.5F, -11.5F, 1.5F));
            // El de la izquierda asoma por la piel rota
            CubeListBuilder brow = cubes();
            box(brow, i == 1, 76, 102, -4.4F, -12.9F, 3.0F, 4, 2, 1, 0.0F); // claro
            box(brow, i == 1, 158, 62, -5.0F, -12.4F, -4.0F, 1, 3, 7, 0.0F); // claro
            head.addOrReplaceChild(i == 0 ? "late_brow" : "brow", brow, PartPose.ZERO);
        }
        CubeListBuilder hatch = cubes();
        box(hatch, false, 146, 102, -2.0F, -0.8F, -0.5F, 4, 1, 1, 0.0F); // tapa
        head.addOrReplaceChild("late_hatch", hatch, PartPose.offset(0.0F, -11.5F, 4.4F));
        CubeListBuilder nut = cubes();
        nut(nut);
        head.addOrReplaceChild("late_nut", nut, PartPose.offset(-2.0F, -4.0F, 5.0F));
        CubeListBuilder jaw = cubes();
        for (boolean m : SIDES) {
            box(jaw, m, 182, 72, -5.3F, -8.0F, -2.0F, 1, 5, 4, 0.0F); // engranaje
        }
        box(jaw, false, 60, 72, -3.0F, -11.0F, -5.3F, 6, 8, 1, 0.0F); // chapa
        head.addOrReplaceChild("late_jaw", jaw, PartPose.ZERO);

        CubeListBuilder sword = cubes();
        box(sword, false, 96, 62, -1.0F, -3.0F, -1.0F, 2, 8, 2, 0.0F); // varilla
        box(sword, false, 192, 89, -2.0F, -5.0F, -2.0F, 4, 2, 4, 0.0F); // madera
        box(sword, false, 72, 102, -0.5F, -8.0F, -0.5F, 1, 3, 1, 0.0F); // mango
        box(sword, false, 132, 102, -3.0F, -9.0F, -0.5F, 6, 1, 1, 0.1F); // hoja
        box(sword, false, 238, 38, -1.0F, -20.0F, -0.5F, 2, 11, 1, 0.0F); // hoja
        box(sword, false, 156, 102, -0.5F, -21.0F, -0.5F, 1, 1, 1, 0.0F); // hoja
        head.addOrReplaceChild("sword", sword, PartPose.offset(0.0F, -11.0F, 3.6F));
    }

    /** Ametralladora de la etapa End. Sale por fuera de la pata o del hombro; -z es hacia donde apunta. */
    private static void gun(PartDefinition parent, boolean m, String name, PartPose pose) {
        CubeListBuilder body = cubes();
        box(body, m, 216, 38, -1.5F, -2.0F, -4.0F, 3, 4, 8, 0.0F); // acero
        box(body, m, 138, 72, 1.2F, -1.0F, -2.5F, 2, 5, 4, 0.0F); // chapa
        box(body, m, 120, 102, 1.7F, -1.6F, -1.5F, 1, 1, 2, 0.0F); // luz
        box(body, m, 0, 89, -0.5F, -3.0F, -3.0F, 1, 1, 6, 0.0F); // varilla
        PartDefinition gun = parent.addOrReplaceChild(name, body, pose);
        CubeListBuilder barrels = cubes();
        for (int i = 0; i < 4; i++) {
            box(barrels, false, 174, 62, i % 2 == 0 ? -1.2F : 0.2F, i < 2 ? -1.2F : 0.2F, -9.0F, 1, 1, 9, 0.05F); // varilla
        }
        box(barrels, false, 0, 102, -1.5F, -1.5F, -7.5F, 3, 3, 1, 0.1F); // cobre
        box(barrels, false, 94, 102, -1.0F, -1.0F, -9.2F, 2, 2, 1, 0.0F); // propulsor
        gun.addOrReplaceChild("barrels", barrels, PartPose.offset(0.0F, 0.0F, -4.0F));
    }

    private static void robotFrontLeg(Bones bones, boolean m) {
        CubeListBuilder upper = cubes();
        box(upper, m, 148, 22, -2.5F, -3.5F, -13.5F, 5, 3, 13, 0.0F); // acero
        PartDefinition leg = bones.leg(true, m, upper);
        CubeListBuilder ram = cubes();
        box(ram, m, 150, 72, -1.0F, -5.4F, -11.0F, 2, 2, 7, 0.0F); // varilla
        box(ram, m, 236, 81, -1.5F, -6.0F, -5.0F, 3, 3, 4, 0.0F); // cobre
        leg.addOrReplaceChild(m ? "late_ram" : "ram", ram, PartPose.ZERO);
        gun(leg, m, "gun", PartPose.offset(m ? -4.4F : 4.4F, -4.0F, -6.0F));

        CubeListBuilder lower = cubes();
        box(lower, m, 156, 0, -2.0F, 0.5F, -2.5F, 4, 14, 5, 0.0F); // circuito
        box(lower, m, 166, 38, -3.0F, 14.0F, -3.5F, 6, 5, 7, 0.0F); // pie
        PartDefinition fore = Bones.foreLeg(leg, true, m, lower);
        gear(fore, m, 2.85F, 2.0F);
        CubeListBuilder jet = cubes();
        box(jet, m, 208, 89, -2.0F, 18.8F, -2.5F, 4, 1, 5, 0.0F); // propulsor
        fore.addOrReplaceChild("jet", jet, PartPose.ZERO);
        CubeListBuilder shin = cubes();
        box(shin, m, 168, 72, -1.0F, 2.0F, -4.6F, 2, 7, 2, 0.0F); // varilla
        box(shin, m, 126, 72, -1.5F, 8.0F, -5.0F, 3, 6, 3, 0.0F); // cobre
        box(shin, m, 136, 81, -3.5F, 16.0F, -5.4F, 7, 4, 3, 0.0F); // pie
        fore.addOrReplaceChild(m ? "late_shin" : "shin", shin, PartPose.ZERO);
    }

    private static void robotBackLeg(Bones bones, boolean m) {
        CubeListBuilder upper = cubes();
        box(upper, m, 184, 22, -1.5F, -3.5F, 0.5F, 3, 3, 13, 0.0F); // acero
        PartDefinition leg = bones.leg(false, m, upper);
        CubeListBuilder ram = cubes();
        box(ram, m, 192, 51, -0.5F, -5.0F, 3.0F, 1, 2, 9, 0.0F); // varilla
        leg.addOrReplaceChild("late_ram", ram, PartPose.ZERO);

        CubeListBuilder lower = cubes();
        box(lower, m, 224, 0, -1.5F, 0.5F, -2.0F, 3, 13, 4, 0.0F); // circuito
        box(lower, m, 74, 72, -2.5F, 13.0F, -2.5F, 5, 4, 5, 0.0F); // pie
        PartDefinition fore = Bones.foreLeg(leg, false, m, lower);
        gear(fore, m, 2.35F, 1.8F);
        CubeListBuilder jet = cubes();
        box(jet, m, 8, 102, -1.5F, 16.8F, -1.5F, 3, 1, 3, 0.0F); // propulsor
        fore.addOrReplaceChild("jet", jet, PartPose.ZERO);
        CubeListBuilder shin = cubes();
        box(shin, m, 176, 72, -1.0F, 2.0F, 2.0F, 2, 8, 1, 0.0F); // varilla
        box(shin, m, 104, 89, -3.0F, 14.5F, -3.8F, 6, 3, 3, 0.0F); // pie
        fore.addOrReplaceChild("late_shin", shin, PartPose.ZERO);
    }

    /** Engranaje de rodilla: dos cuadrados cruzados en la cara de fuera. */
    private static void gear(PartDefinition fore, boolean mirror, float x, float y) {
        CubeListBuilder one = cubes();
        box(one, mirror, 60, 81, -0.5F, -2.0F, -2.0F, 1, 4, 4, 0.0F); // engranaje
        PartDefinition wheel = fore.addOrReplaceChild("gear", one, PartPose.offset(mirror ? -x : x, y, 0.0F));
        CubeListBuilder two = cubes();
        box(two, mirror, 60, 81, -0.5F, -2.0F, -2.0F, 1, 4, 4, -0.05F); // engranaje
        wheel.addOrReplaceChild("cross", two, PartPose.rotation((float) Math.PI / 4.0F, 0.0F, 0.0F));
    }

    // --- Placas, por el orden de ReworkedCreeper: pecho, espalda, derecha e izquierda ---

    private static void plates(PartDefinition body) {
        for (int side = 0; side < 4; side++) {
            CubeListBuilder solid = cubes();
            CubeListBuilder first = cubes();
            CubeListBuilder second = cubes();
            boolean left = side == 3;
            PartPose pose;
            switch (side) {
                case 0 -> {
                    chestPlate(solid);
                    box(first, false, 0, 51, -5.0F, 0.0F, -1.8F, 10, 10, 1, 0.03F); // grieta
                    box(second, false, 0, 51, -5.0F, 0.0F, -1.8F, 10, 10, 1, 0.05F); // grieta
                    pose = PartPose.offset(0.0F, -9.0F, -3.4F);
                }
                case 1 -> {
                    box(solid, false, 0, 38, -5.5F, 0.0F, 0.0F, 11, 12, 1, 0.0F); // placa
                    for (boolean m : SIDES) {
                        box(solid, m, 192, 72, -5.0F, 4.0F, -7.0F, 1, 2, 7, 0.0F); // acero
                    }
                    box(first, false, 24, 38, -5.5F, 0.0F, 0.0F, 11, 12, 1, 0.03F); // grieta
                    box(second, false, 24, 38, -5.5F, 0.0F, 0.0F, 11, 12, 1, 0.05F); // grieta
                    pose = PartPose.offset(0.0F, -11.0F, 9.6F);
                }
                default -> {
                    sidePlate(solid, left);
                    box(first, left, 88, 0, -2.0F, 0.0F, -4.0F, 1, 12, 8, 0.03F); // grieta
                    box(second, left, 88, 0, -2.0F, 0.0F, -4.0F, 1, 12, 8, 0.05F); // grieta
                    pose = PartPose.offset(left ? 5.0F : -5.0F, -11.0F, 0.0F);
                }
            }
            PartDefinition plate = body.addOrReplaceChild("plate" + side, solid, pose);
            plate.addOrReplaceChild("crack1", first, PartPose.ZERO);
            plate.addOrReplaceChild("crack2", second, PartPose.ZERO);
        }
    }

    private static void chestPlate(CubeListBuilder part) {
        box(part, false, 22, 51, -5.0F, 0.0F, -1.8F, 10, 10, 1, 0.0F); // placa
        box(part, false, 228, 96, -3.0F, 9.0F, -2.6F, 6, 2, 2, 0.0F); // placa
    }

    private static void sidePlate(CubeListBuilder part, boolean mirror) {
        box(part, mirror, 106, 0, -2.0F, 0.0F, -4.0F, 1, 12, 8, 0.0F); // placa
        box(part, mirror, 72, 62, -2.6F, -1.6F, -4.0F, 4, 2, 8, 0.0F); // placa
    }

    // --- Equipo militar ---

    private static MeshDefinition gear() {
        CubeListBuilder head = cubes();
        helmet(head);
        Bones bones = Bones.of(cubes(), cubes(), cubes(), head);
        CubeListBuilder mast = cubes();
        box(mast, false, 174, 62, -0.5F, -0.5F, 0.0F, 1, 1, 9, -0.15F); // varilla
        box(mast, false, 160, 102, -0.5F, -0.5F, 9.0F, 1, 1, 1, 0.25F); // luz
        bones.head.addOrReplaceChild("antenna", mast, PartPose.offset(-4.0F, -3.0F, 6.0F));

        CubeListBuilder pack = cubes();
        pack(pack);
        PartDefinition bag = bones.body.addOrReplaceChild("pack", pack, PartPose.ZERO);
        CubeListBuilder flap = cubes();
        box(flap, false, 106, 81, -5.0F, -2.0F, 0.0F, 10, 2, 5, 0.1F); // solapa
        bag.addOrReplaceChild("flap", flap, PartPose.offset(0.0F, -11.0F, 3.6F));
        for (int i = 0; i < 2; i++) {
            CubeListBuilder strap = cubes();
            box(strap, i == 1, 0, 0, -4.0F, -14.1F, -4.0F, 2, 14, 8, 0.05F); // correa
            bones.body.addOrReplaceChild("strap" + i, strap, PartPose.ZERO);
        }
        for (boolean m : SIDES) {
            CubeListBuilder boots = cubes();
            boot(boots);
            PartDefinition front = Bones.foreLeg(bones.leg(true, m, cubes()), true, m, boots);
            CubeListBuilder pad = cubes();
            box(pad, m, 122, 89, -3.0F, 1.0F, -5.2F, 6, 5, 1, 0.0F); // rodillera
            box(pad, m, 0, 72, -3.5F, 3.0F, -4.0F, 7, 1, 8, 0.25F); // correa
            front.addOrReplaceChild("pad", pad, PartPose.ZERO);

            CubeListBuilder low = cubes();
            box(low, m, 48, 38, -3.5F, 11.0F, -3.5F, 7, 6, 7, 0.0F); // bota
            box(low, m, 30, 72, -3.5F, 17.2F, -4.0F, 7, 1, 8, 0.0F); // suela
            PartDefinition back = Bones.foreLeg(bones.leg(false, m, cubes()), false, m, low);
            CubeListBuilder small = cubes();
            box(small, m, 116, 96, -2.5F, 1.0F, 3.1F, 5, 4, 1, 0.0F); // rodillera
            box(small, m, 178, 81, -3.0F, 2.5F, -3.0F, 6, 1, 6, 0.25F); // correa
            back.addOrReplaceChild("pad", small, PartPose.ZERO);
        }
        return bones.mesh;
    }

    // --- Casco y rodilleras que le traen los zombies ---

    private static MeshDefinition armor() {
        CubeListBuilder head = cubes();
        heavyHelmet(head);
        Bones bones = Bones.of(cubes(), cubes(), cubes(), head);
        for (boolean m : SIDES) {
            CubeListBuilder front = cubes();
            heavyKnee(front, m);
            Bones.foreLeg(bones.leg(true, m, cubes()), true, m, front);
            CubeListBuilder back = cubes();
            box(back, m, 194, 62, -4.0F, -1.0F, 3.5F, 8, 7, 2, 0.0F); // chapa
            box(back, m, 128, 96, -2.0F, 0.0F, 5.5F, 4, 4, 1, 0.0F); // cobre
            box(back, m, 0, 62, -4.0F, 2.0F, -4.0F, 8, 2, 8, 0.3F); // acero
            Bones.foreLeg(bones.leg(false, m, cubes()), false, m, back);
        }
        return bones.mesh;
    }

    private static void heavyHelmet(CubeListBuilder part) {
        box(part, false, 124, 0, -6.0F, -13.5F, 3.0F, 12, 15, 4, 0.2F); // chapa
        box(part, false, 238, 0, -1.5F, -14.5F, 7.0F, 3, 15, 2, 0.0F); // cobre
        box(part, false, 36, 96, -6.0F, -15.5F, 2.5F, 12, 2, 3, 0.2F); // cobre
        box(part, false, 100, 102, -1.0F, -16.5F, 3.0F, 2, 1, 2, 0.0F); // nucleo
        box(part, false, 70, 81, -6.0F, 0.5F, -3.0F, 12, 1, 6, 0.2F); // chapa
        for (boolean m : SIDES) {
            box(part, m, 174, 0, -7.5F, -11.5F, -4.0F, 2, 11, 8, 0.0F); // chapa
            box(part, m, 104, 62, -7.0F, -14.0F, -5.0F, 2, 4, 6, 0.0F); // cobre
            box(part, m, 14, 89, -8.0F, -9.0F, -1.0F, 1, 6, 1, 0.0F); // luz
        }
    }

    private static void heavyKnee(CubeListBuilder part, boolean m) {
        box(part, m, 84, 51, -4.5F, -1.5F, -6.5F, 9, 9, 2, 0.0F); // chapa
        box(part, m, 136, 89, -3.0F, 0.0F, -7.5F, 6, 5, 1, 0.0F); // cobre
        box(part, m, 108, 102, -1.0F, 1.5F, -8.0F, 2, 2, 1, 0.0F); // luz
        box(part, m, 106, 51, -4.0F, 2.0F, -4.5F, 8, 2, 9, 0.3F); // acero
    }

    private static void helmet(CubeListBuilder part) {
        box(part, false, 56, 22, -5.5F, -12.5F, 3.2F, 11, 13, 3, 0.0F); // casco
        box(part, false, 204, 96, -5.5F, -15.0F, 3.2F, 11, 3, 1, 0.0F); // casco
        box(part, false, 220, 22, -5.5F, -12.5F, 3.4F, 11, 13, 1, 0.2F); // correa
        for (boolean m : SIDES) {
            box(part, m, 76, 38, -6.0F, -9.0F, -1.0F, 1, 8, 5, 0.0F); // casco
        }
        box(part, false, 66, 96, -5.5F, 0.0F, 0.0F, 11, 1, 4, 0.0F); // casco
    }

    private static void pack(CubeListBuilder part) {
        box(part, false, 84, 22, -5.0F, -11.0F, 3.6F, 10, 11, 5, 0.0F); // mochila
        for (boolean m : SIDES) {
            box(part, m, 120, 62, -7.0F, -7.0F, 4.2F, 2, 6, 4, 0.0F); // bolsa
        }
        box(part, false, 42, 89, -5.0F, 0.0F, 4.0F, 10, 3, 3, 0.0F); // lona
    }

    private static void boot(CubeListBuilder part) {
        box(part, false, 114, 22, -4.0F, 12.0F, -4.5F, 8, 7, 9, 0.0F); // bota
        box(part, false, 68, 89, -4.0F, 15.5F, -6.0F, 8, 4, 2, 0.0F); // metal
        box(part, false, 128, 38, -4.0F, 19.2F, -6.0F, 8, 1, 11, 0.0F); // suela
    }

    // --- Restos y artilugios ---

    private static void cog(CubeListBuilder part) {
        box(part, false, 150, 89, -2.5F, -2.5F, -0.5F, 5, 5, 1, 0.0F); // engranaje
    }

    private static void nut(CubeListBuilder part) {
        box(part, false, 114, 102, -1.0F, -1.0F, -0.5F, 2, 2, 1, 0.0F); // cobre
    }

    /** Mini creeper con aletas. De pie, con los pies en y = 0. */
    private static MeshDefinition silo() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 32, 62, -2.5F, -13.0F, -2.5F, 5, 5, 5, 0.0F); // cara
        box(body, false, 94, 72, -2.0F, -8.0F, -1.5F, 4, 6, 3, 0.0F); // creeper
        for (boolean m : SIDES) {
            box(body, m, 40, 102, -2.0F, -2.0F, -3.0F, 2, 2, 2, 0.0F); // creeper
            box(body, m, 40, 102, -2.0F, -2.0F, 1.0F, 2, 2, 2, 0.0F); // creeper
            box(body, m, 160, 96, -5.0F, -6.0F, -0.5F, 3, 4, 1, 0.0F); // chapa
        }
        box(body, false, 48, 102, -1.0F, -2.0F, -1.0F, 2, 2, 2, 0.0F); // tubo
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        return mesh;
    }

    /** Punto enterrado: cuatro compuertas al ras del suelo y una luz. */
    private static MeshDefinition hatch() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder rim = cubes();
        box(rim, false, 44, 51, -5.0F, -0.6F, -5.0F, 10, 1, 10, 0.0F); // rejilla
        mesh.getRoot().addOrReplaceChild("rim", rim, PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            PartDefinition turn = mesh.getRoot().addOrReplaceChild("turn" + i, cubes(),
                    PartPose.rotation(0.0F, i * (float) Math.PI / 2.0F, 0.0F));
            CubeListBuilder door = cubes();
            box(door, false, 162, 89, -4.5F, -1.0F, -5.0F, 5, 1, 5, 0.0F); // tapa
            turn.addOrReplaceChild("door", door, PartPose.offset(0.0F, -0.3F, 5.0F));
        }
        CubeListBuilder lamp = cubes();
        box(lamp, false, 56, 102, -1.0F, -2.2F, -1.0F, 2, 2, 2, 0.0F); // luz
        mesh.getRoot().addOrReplaceChild("lamp", lamp, PartPose.ZERO);
        return mesh;
    }

    /** Apunta hacia -z. */
    private static MeshDefinition drill() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 52, 62, -2.5F, -2.5F, -2.0F, 5, 5, 5, 0.0F); // franjas
        box(body, false, 108, 72, -2.0F, -2.0F, 3.0F, 4, 4, 5, 0.0F); // dinamita
        for (boolean m : SIDES) {
            box(body, m, 168, 96, -5.0F, -0.5F, 1.0F, 3, 1, 4, 0.0F); // chapa
        }
        box(body, false, 18, 89, -0.5F, -5.0F, 1.0F, 1, 3, 4, 0.0F); // chapa
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        CubeListBuilder bit = cubes();
        box(bit, false, 226, 89, -2.0F, -2.0F, -4.0F, 4, 4, 2, 0.0F); // broca
        box(bit, false, 182, 96, -1.5F, -1.5F, -6.0F, 3, 3, 2, 0.0F); // broca
        box(bit, false, 32, 102, -1.0F, -1.0F, -8.0F, 2, 2, 2, 0.0F); // broca
        box(bit, false, 126, 102, -0.5F, -0.5F, -10.0F, 1, 1, 2, 0.0F); // broca
        mesh.getRoot().addOrReplaceChild("bit", bit, PartPose.ZERO);
        return mesh;
    }

    private static MeshDefinition drone() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 140, 51, -3.0F, -1.5F, -4.0F, 6, 3, 8, 0.0F); // casco
        box(body, false, 238, 89, -2.0F, -2.5F, -2.0F, 4, 1, 5, 0.0F); // chapa
        box(body, false, 108, 102, -1.0F, -0.5F, -4.8F, 2, 2, 1, 0.0F); // luz
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        CubeListBuilder load = cubes();
        box(load, false, 12, 96, -1.5F, 1.5F, -1.5F, 3, 3, 3, 0.0F); // dinamita
        mesh.getRoot().addOrReplaceChild("load", load, PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            float angle = (i + 0.5F) * (float) Math.PI / 2.0F;
            CubeListBuilder arm = cubes();
            box(arm, false, 28, 89, -0.5F, -1.0F, 2.0F, 1, 1, 6, 0.0F); // acero
            box(arm, false, 64, 102, -1.0F, -2.0F, 7.0F, 2, 2, 2, 0.0F); // cobre
            PartDefinition part = mesh.getRoot().addOrReplaceChild("arm" + i, arm, PartPose.rotation(0.0F, angle, 0.0F));
            CubeListBuilder disc = cubes();
            box(disc, false, 0, 81, -4.0F, 0.0F, -4.0F, 8, 0, 8, 0.0F); // disco
            part.addOrReplaceChild("disc", disc, PartPose.offset(0.0F, -2.4F, 8.0F));
        }
        return mesh;
    }

    /** Va encima del mini creeper. */
    private static MeshDefinition parachute() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder cloth = cubes();
        box(cloth, false, 0, 22, -7.0F, -26.0F, -7.0F, 14, 2, 14, 0.0F); // lona
        box(cloth, false, 88, 38, -5.0F, -28.0F, -5.0F, 10, 2, 10, 0.0F); // lona
        mesh.getRoot().addOrReplaceChild("cloth", cloth, PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            CubeListBuilder cord = cubes();
            box(cord, false, 216, 22, -0.5F, -14.0F, -0.5F, 1, 14, 1, -0.3F); // manguera
            float x = i % 2 == 0 ? -1.0F : 1.0F;
            float z = i < 2 ? -1.0F : 1.0F;
            mesh.getRoot().addOrReplaceChild("cord" + i, cord, PartPose.offsetAndRotation(x * 1.5F, -11.5F, z * 1.5F, z * -0.35F, 0.0F, x * 0.35F));
        }
        return mesh;
    }

    /** Antorcha voladora, con el foco hacia arriba. */
    private static MeshDefinition torch() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder body = cubes();
        box(body, false, 244, 38, -1.0F, -4.0F, -1.0F, 2, 10, 2, 0.0F); // madera
        box(body, false, 20, 102, -1.5F, -4.5F, -1.5F, 3, 1, 3, 0.0F); // cobre
        box(body, false, 192, 96, -1.5F, 6.0F, -1.5F, 3, 2, 3, 0.0F); // chimenea
        for (boolean m : SIDES) {
            box(body, m, 138, 96, -5.0F, 1.0F, -0.5F, 4, 4, 1, 0.0F); // chapa
        }
        mesh.getRoot().addOrReplaceChild("body", body, PartPose.ZERO);
        CubeListBuilder flame = cubes();
        box(flame, false, 24, 96, -1.5F, -8.0F, -1.5F, 3, 3, 3, 0.0F); // brasa
        mesh.getRoot().addOrReplaceChild("flame", flame, PartPose.ZERO);
        return mesh;
    }
}
