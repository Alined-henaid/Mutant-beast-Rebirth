package com.mutantrework.client.skeleton;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Dobla hombro y codo para que la mano llegue a un punto. Las posiciones van en pixeles del modelo entero. */
final class ArmReach {
    private static final float UPPER = 11.0F;
    static final float FORE = 12.0F;

    private ArmReach() {
    }

    /** Lugar y giro del ultimo hueso de la cadena, en pixeles. */
    static Matrix4f follow(ModelPart... chain) {
        PoseStack pose = new PoseStack();
        pose.scale(16.0F, 16.0F, 16.0F);
        for (ModelPart part : chain) part.translateAndRotate(pose);
        // Las cajas y desplazamientos se miden en pixeles
        return pose.last().pose().scale(1.0F / 16.0F);
    }

    /** Articulacion del hombro. */
    static Vector3f joint(SkeletonRig rig, int side) {
        return shoulder(rig, side).getTranslation(new Vector3f());
    }

    private static Matrix4f shoulder(SkeletonRig rig, int side) {
        ModelPart arm = rig.arm[side];
        return follow(rig.base, rig.pelvis, rig.waist, rig.spine[0], rig.spine[1], rig.spine[2], rig.shoulder[side]).translate(arm.x, arm.y, arm.z);
    }

    /**
     * @param weight 0 deja la pose que ya tenia, 1 lleva la mano al punto
     * @param hint   hacia donde apunta el codo
     */
    static void reach(SkeletonRig rig, int side, Vector3f target, Vector3f hint, float weight) {
        if (weight <= 0.0F) return;
        Matrix4f toLocal = shoulder(rig, side).invert();
        Vector3f way = toLocal.transformPosition(new Vector3f(target));
        float distance = way.length();
        if (distance < 1.0E-3F) return;
        way.div(distance);
        distance = Mth.clamp(distance, FORE - UPPER + 2.0F, FORE + UPPER - 0.2F);
        Vector3f out = toLocal.transformDirection(new Vector3f(hint));
        out.sub(new Vector3f(way).mul(out.dot(way)));
        if (out.length() < 1.0E-3F) return;
        out.normalize();
        float cos = Mth.clamp((UPPER * UPPER + distance * distance - FORE * FORE) / (2.0F * UPPER * distance), -1.0F, 1.0F);
        float sin = Mth.sqrt(1.0F - cos * cos);
        float inside = Mth.clamp((UPPER * UPPER + FORE * FORE - distance * distance) / (2.0F * UPPER * FORE), -1.0F, 1.0F);
        float bend = Mth.PI - (float) Math.acos(inside);
        // El codo queda del lado de la pista y el antebrazo se dobla hacia el frente del brazo (-z)
        Vector3f y = new Vector3f(way).mul(cos).add(new Vector3f(out).mul(sin));
        Vector3f z = new Vector3f(way).mul(-sin).add(new Vector3f(out).mul(cos));
        Vector3f x = new Vector3f(y).cross(z);
        Quaternionf wanted = new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, y, z));

        ModelPart arm = rig.arm[side];
        ModelPart upper = rig.upperArm[side];
        ModelPart elbow = rig.elbow[side];
        ModelPart fore = rig.forearm[side];
        Vector3f angles = turn(arm).mul(turn(upper)).slerp(wanted, Math.min(1.0F, weight)).getEulerAnglesZYX(new Vector3f());
        arm.setRotation(0.0F, 0.0F, 0.0F);
        upper.setRotation(angles.x, angles.y, angles.z);
        fore.setRotation(Mth.lerp(Math.min(1.0F, weight), elbow.xRot + fore.xRot, -bend), 0.0F, 0.0F);
        elbow.setRotation(0.0F, 0.0F, 0.0F);
    }

    private static Quaternionf turn(ModelPart part) {
        return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
    }
}
