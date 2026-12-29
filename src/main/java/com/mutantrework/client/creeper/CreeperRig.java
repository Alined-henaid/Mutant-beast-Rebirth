package com.mutantrework.client.creeper;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.model.geom.ModelPart;

/** Huesos del creeper mutante y lo que la pose le pide al robot y al equipo. El original llama "right" a las patas de +x. */
public final class CreeperRig {
    public final ModelPart pelvis;
    public final ModelPart body;
    public final ModelPart neck;
    public final ModelPart head;
    /** Pares: indice 0 la de +x (izquierda del creeper), 1 la de -x. */
    public final ModelPart[] front = new ModelPart[2];
    public final ModelPart[] frontFore = new ModelPart[2];
    public final ModelPart[] back = new ModelPart[2];
    public final ModelPart[] backFore = new ModelPart[2];
    private final ModelPart[] all;

    /** El modelo del cuerpo, no el del aura del cargado. */
    public boolean main;
    /** 0: piel entera; 1: medio rota; 2: sin piel. */
    public float torn;
    /** La cabeza anda suelta por ahi. */
    public boolean headless;
    public boolean burning;
    /** Pixeles de piel que arden en este cuadro: x, y, z de cada esquina. Los dibuja CreeperBodyLayer. */
    public final FloatArrayList embers = new FloatArrayList();

    /** Pecho abierto, tapas de la espalda abiertas, espada fuera y propulsores encendidos, de 0 a 1. */
    public float chest;
    public float lids;
    public float sword;
    public float jets;
    /** Pixeles que se ha estirado el cuello. */
    public float stretch;
    /** Placas recien puestas: ticks desde que empiezan a encajar. Negativo si no toca. */
    public float plates;
    /** A donde va la energia: brillo extra del pecho, la espalda, las patas y la cabeza. */
    public float powerChest;
    public float powerBack;
    public float powerLegs;
    public float powerHead;
    /** Ametralladoras fuera, de 0 a 1, hacia donde apuntan y si giran los canones. */
    public float guns;
    public float gunPitch;
    public boolean firing;
    /** Luces restantes, de 0 a 1: se apagan al morir. */
    public float lights;

    public CreeperRig(ModelPart pelvis) {
        this.pelvis = pelvis;
        this.body = pelvis.getChild("body");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "right" : "left";
            this.front[i] = pelvis.getChild("front_" + side + "_leg");
            this.frontFore[i] = this.front[i].getChild("front_" + side + "_fore_leg");
            this.back[i] = pelvis.getChild("back_" + side + "_leg");
            this.backFore[i] = this.back[i].getChild("back_" + side + "_fore_leg");
        }
        this.all = new ModelPart[]{this.pelvis, this.body, this.neck, this.head, this.front[0], this.front[1], this.frontFore[0],
                this.frontFore[1], this.back[0], this.back[1], this.backFore[0], this.backFore[1]};
    }

    public void copyFrom(CreeperRig other) {
        for (int i = 0; i < this.all.length; i++) this.all[i].copyFrom(other.all[i]);
    }

    /** El original solo repone los giros que usa. */
    void reset() {
        this.pelvis.x = 0.0F;
        this.pelvis.z = -3.0F;
        this.pelvis.yRot = this.pelvis.zRot = 0.0F;
        this.body.setPos(0.0F, -12.0F, 0.0F);
        this.neck.setPos(0.0F, -11.0F, 1.0F);
        this.head.setPos(0.0F, -12.0F, 1.0F);
        this.body.zRot = this.neck.zRot = this.head.zRot = 0.0F;
        for (int i = 0; i < 2; i++) {
            this.frontFore[i].zRot = this.backFore[i].zRot = this.backFore[i].yRot = 0.0F;
        }
        this.torn = 0.0F;
        this.headless = false;
        this.burning = false;
        this.chest = this.lids = this.sword = this.jets = this.stretch = this.guns = 0.0F;
        this.firing = false;
        this.plates = -1.0F;
        this.powerChest = this.powerBack = this.powerLegs = this.powerHead = 0.0F;
        this.lights = 1.0F;
    }

    /** Baja el cuerpo esos pixeles doblando las patas. */
    void crouch(float down) {
        this.pelvis.y += down;
        float bend = down / 13.0F;
        for (int i = 0; i < 2; i++) {
            this.front[i].xRot -= bend;
            this.frontFore[i].xRot += bend;
            this.back[i].xRot += bend;
            this.backFore[i].xRot -= bend;
        }
    }

    ModelPart[] headChain() {
        return new ModelPart[]{this.pelvis, this.body, this.neck, this.head};
    }
}
