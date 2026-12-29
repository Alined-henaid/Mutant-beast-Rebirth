package com.mutantrework.client.skeleton;

import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;

/** Huesos del esqueleto mutante, por los nombres del original, y como lleva la ballesta. El 1 es el lado derecho. */
public final class SkeletonRig {
    public final ModelPart base;
    public final ModelPart pelvis;
    public final ModelPart waist;
    public final ModelPart[] spine = new ModelPart[3];
    public final ModelPart neck;
    public final ModelPart head;
    public final ModelPart skull;
    public final ModelPart jaw;
    /** Pares: indice 0 derecha, 1 izquierda. */
    public final ModelPart[] shoulder = new ModelPart[2];
    public final ModelPart[] arm = new ModelPart[2];
    public final ModelPart[] upperArm = new ModelPart[2];
    public final ModelPart[] elbow = new ModelPart[2];
    public final ModelPart[] forearm = new ModelPart[2];
    public final ModelPart[] leg = new ModelPart[2];
    public final ModelPart[] thigh = new ModelPart[2];
    public final ModelPart[] knee = new ModelPart[2];
    public final ModelPart[] shin = new ModelPart[2];
    private final ModelPart[] all;

    /** 0: la ballesta cuelga de la mano; 1: apunta exactamente hacia {@code aimYaw} y {@code aimPitch}. */
    public float aim;
    public float aimYaw;
    public float aimPitch;
    /** Cuerda tensada, de 0 a 1. */
    public float draw;
    /** Hay una flecha puesta. */
    public boolean loaded;
    /** Tinte de esa flecha y si brilla. */
    public int arrowColor = -1;
    public boolean arrowGlow;
    /** Mano que lleva la ballesta: 0 derecha, 1 izquierda. */
    public int hand;

    /** @param base hueso raiz del esqueleto, o de la ropa */
    public SkeletonRig(ModelPart base) {
        this.base = base;
        this.pelvis = this.base.getChild("pelvis");
        this.waist = this.pelvis.getChild("waist");
        ModelPart part = this.waist;
        for (int i = 0; i < 3; i++) this.spine[i] = part = part.getChild("middle" + (i + 1));
        this.neck = part.getChild("neck");
        this.head = this.neck.getChild("head");
        this.skull = this.head.getChild("inner_head");
        this.jaw = this.skull.getChild("jaw");
        for (int i = 0; i < 2; i++) {
            String n = "" + (i + 1);
            this.shoulder[i] = part.getChild("shoulder" + n);
            this.arm[i] = this.shoulder[i].getChild("arm" + n);
            this.upperArm[i] = this.arm[i].getChild("inner_arm" + n);
            this.elbow[i] = this.upperArm[i].getChild("fore_arm" + n);
            this.forearm[i] = this.elbow[i].getChild("inner_fore_arm" + n);
            this.leg[i] = this.pelvis.getChild("leg" + n);
            this.thigh[i] = this.leg[i].getChild("inner_leg" + n);
            this.knee[i] = this.thigh[i].getChild("fore_leg" + n);
            this.shin[i] = this.knee[i].getChild("inner_fore_leg" + n);
        }
        this.all = new ModelPart[]{this.base, this.pelvis, this.waist, this.spine[0], this.spine[1], this.spine[2], this.neck,
                this.head, this.skull, this.jaw, this.shoulder[0], this.shoulder[1], this.arm[0], this.arm[1], this.upperArm[0],
                this.upperArm[1], this.elbow[0], this.elbow[1], this.forearm[0], this.forearm[1], this.leg[0], this.leg[1],
                this.thigh[0], this.thigh[1], this.knee[0], this.knee[1], this.shin[0], this.shin[1]};
    }

    public void copyFrom(SkeletonRig other) {
        for (int i = 0; i < this.all.length; i++) {
            this.all[i].copyFrom(other.all[i]);
            this.all[i].visible = other.all[i].visible;
        }
    }

    /** De la raiz a la mano. */
    ModelPart[] armChain(int side) {
        return new ModelPart[]{this.base, this.pelvis, this.waist, this.spine[0], this.spine[1], this.spine[2], this.shoulder[side],
                this.arm[side], this.upperArm[side], this.elbow[side], this.forearm[side]};
    }

    ModelPart[] shoulderChain(int side) {
        return new ModelPart[]{this.base, this.pelvis, this.waist, this.spine[0], this.spine[1], this.spine[2], this.shoulder[side]};
    }

    ModelPart[] shinChain(int side) {
        return new ModelPart[]{this.base, this.pelvis, this.leg[side], this.thigh[side], this.knee[side], this.shin[side]};
    }

    ModelPart[] headChain() {
        return new ModelPart[]{this.base, this.pelvis, this.waist, this.spine[0], this.spine[1], this.spine[2], this.neck, this.head, this.skull};
    }

    /** Giro de la ballesta dentro de la mano. En reposo sigue al antebrazo; apuntando compensa todos los huesos. */
    Quaternionf weaponTurn() {
        Quaternionf rest = new Quaternionf().rotationX((float) Math.PI / 2.0F);
        if (this.aim <= 0.0F) return rest;
        return rest.slerp(aimed(this.armChain(this.hand), this.aimYaw, this.aimPitch), Math.min(1.0F, this.aim));
    }

    /** Giro que, al final de {@code chain}, deja la ballesta mirando a esos angulos. */
    static Quaternionf aimed(ModelPart[] chain, float yaw, float pitch) {
        Quaternionf hand = new Quaternionf();
        for (ModelPart part : chain) hand.mul(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        return hand.invert().mul(new Quaternionf().rotationZYX(0.0F, yaw, pitch));
    }
}
