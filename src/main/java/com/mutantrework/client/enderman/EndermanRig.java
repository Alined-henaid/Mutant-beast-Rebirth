package com.mutantrework.client.enderman;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Huesos del Enderman mutante. Brazos: 0 derecho, 1 izquierdo, 2 y 3 los de abajo. */
public final class EndermanRig {
    private static final String[] ARMS = {"right_", "left_", "lower_right_", "lower_left_"};
    private static final int VALUES = 7;

    public final ModelPart pelvis;
    public final ModelPart abdomen;
    public final ModelPart chest;
    public final ModelPart neck;
    public final ModelPart head;
    public final ModelPart mouth;
    public final Arm[] arms = new Arm[4];
    public final ModelPart[] joint = new ModelPart[2];
    public final ModelPart[] leg = new ModelPart[2];
    public final ModelPart[] foreLeg = new ModelPart[2];
    private final List<ModelPart> all;

    public static final class Arm {
        public final ModelPart arm;
        public final ModelPart fore;
        public final ModelPart hand;
        public final ModelPart[] finger = new ModelPart[3];
        public final ModelPart[] foreFinger = new ModelPart[3];
        public final ModelPart thumb;
        /** 1 en los derechos, -1 en los izquierdos: zRot por este signo abre hacia fuera. */
        public final float side;

        public Arm(ModelPart parent, String prefix, float side) {
            this.arm = parent.getChild(prefix + "arm");
            this.fore = this.arm.getChild(prefix + "fore_arm");
            this.hand = this.fore.getChild(prefix + "hand");
            for (int i = 0; i < 3; i++) {
                this.finger[i] = this.hand.getChild(prefix + "finger" + i);
                this.foreFinger[i] = this.finger[i].getChild(prefix + "fore_finger" + i);
            }
            this.thumb = this.hand.getChild(prefix + "thumb");
            this.side = side;
        }

        /** Suma giros al hombro y al codo. */
        void add(float x, float out, float elbow) {
            this.arm.xRot += x;
            this.arm.zRot += out * this.side;
            this.fore.xRot += elbow;
        }

        /** Lleva el brazo a esos giros, segun {@code amount}. */
        void to(float amount, float x, float out, float elbow) {
            this.arm.xRot += (x - this.arm.xRot) * amount;
            this.arm.yRot -= this.arm.yRot * amount;
            this.arm.zRot += (out * this.side - this.arm.zRot) * amount;
            this.fore.xRot += (elbow - this.fore.xRot) * amount;
            this.fore.zRot -= this.fore.zRot * amount;
        }

        /** Positivo cierra la mano; negativo la abre. */
        void grip(float amount) {
            for (int i = 0; i < 3; i++) {
                this.finger[i].zRot += amount * 0.7F * this.side;
                this.foreFinger[i].zRot -= amount * 0.9F * this.side;
            }
            this.thumb.zRot -= amount * 0.6F * this.side;
        }
    }

    public EndermanRig(ModelPart pelvis) {
        this.pelvis = pelvis;
        this.abdomen = pelvis.getChild("abdomen");
        this.chest = this.abdomen.getChild("chest");
        this.neck = this.chest.getChild("neck");
        this.head = this.neck.getChild("head");
        this.mouth = this.head.getChild("mouth");
        for (int i = 0; i < 4; i++) this.arms[i] = new Arm(this.chest, ARMS[i], i % 2 == 0 ? 1.0F : -1.0F);
        for (int i = 0; i < 2; i++) {
            this.joint[i] = this.abdomen.getChild("leg_joint" + (i + 1));
            this.leg[i] = this.joint[i].getChild("leg" + (i + 1));
            this.foreLeg[i] = this.leg[i].getChild("fore_leg" + (i + 1));
        }
        this.all = new ArrayList<>(pelvis.getAllParts().toList());
    }

    /** El original solo repone los giros que usa. */
    void reset() {
        this.pelvis.x = 0.0F;
        this.pelvis.z = 8.0F;
        this.pelvis.xRot = this.pelvis.yRot = this.pelvis.zRot = 0.0F;
        this.pelvis.xScale = this.pelvis.yScale = this.pelvis.zScale = 1.0F;
        this.abdomen.yRot = this.abdomen.zRot = 0.0F;
        this.neck.yRot = 0.0F;
        this.mouth.yRot = this.mouth.zRot = 0.0F;
        for (int i = 0; i < 2; i++) {
            this.joint[i].yRot = this.joint[i].zRot = 0.0F;
            this.foreLeg[i].yRot = 0.0F;
        }
    }

    /** Baja el cuerpo esos pixeles doblando las piernas. */
    void crouch(float down) {
        this.pelvis.y += down;
        float bend = down / 24.0F;
        for (int i = 0; i < 2; i++) {
            this.leg[i].xRot -= bend;
            this.foreLeg[i].xRot += bend * 1.75F;
        }
    }

    float[] save() {
        float[] pose = new float[this.all.size() * VALUES];
        int i = 0;
        for (ModelPart part : this.all) {
            pose[i++] = part.x;
            pose[i++] = part.y;
            pose[i++] = part.z;
            pose[i++] = part.xRot;
            pose[i++] = part.yRot;
            pose[i++] = part.zRot;
            pose[i++] = part.xScale;
        }
        return pose;
    }

    /** Acerca la pose actual a la guardada. */
    void load(float[] pose, float amount) {
        int i = 0;
        for (ModelPart part : this.all) {
            part.x += (pose[i++] - part.x) * amount;
            part.y += (pose[i++] - part.y) * amount;
            part.z += (pose[i++] - part.z) * amount;
            part.xRot += (pose[i++] - part.xRot) * amount;
            part.yRot += (pose[i++] - part.yRot) * amount;
            part.zRot += (pose[i++] - part.zRot) * amount;
            part.xScale += (pose[i++] - part.xScale) * amount;
            part.yScale = part.zScale = part.xScale;
        }
    }

    /** Deja la pila en ese brazo sin aplicar todavia el hombro. */
    void toChest(PoseStack pose) {
        this.pelvis.translateAndRotate(pose);
        this.abdomen.translateAndRotate(pose);
        this.chest.translateAndRotate(pose);
    }

    void toHead(PoseStack pose) {
        this.toChest(pose);
        this.neck.translateAndRotate(pose);
        this.head.translateAndRotate(pose);
    }

    void toHand(PoseStack pose, int arm) {
        this.toChest(pose);
        this.arms[arm].arm.translateAndRotate(pose);
        this.arms[arm].fore.translateAndRotate(pose);
        this.arms[arm].hand.translateAndRotate(pose);
    }

    /** Punto del modelo, en pixeles, en el espacio en que esta la pila. */
    static Vec3 point(PoseStack pose, float x, float y, float z) {
        Vector3f at = pose.last().pose().transformPosition(x / 16.0F, y / 16.0F, z / 16.0F, new Vector3f());
        return new Vec3(at);
    }
}
