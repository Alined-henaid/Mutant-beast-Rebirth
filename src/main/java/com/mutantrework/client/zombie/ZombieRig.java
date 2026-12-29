package com.mutantrework.client.zombie;

import net.minecraft.client.model.geom.ModelPart;

import java.util.List;
import java.util.Map;

/**
 * Huesos del zombie mutante. El 1 es el lado derecho. {@code axe} no existe en su modelo: guarda como inclina
 * el hacha en la mano (xRot) y cuanto la gira sobre el mango (zRot).
 */
public record ZombieRig(ModelPart pelvis, ModelPart waist, ModelPart chest, ModelPart head,
                        ModelPart arm1, ModelPart arm2, ModelPart forearm1, ModelPart forearm2,
                        ModelPart leg1, ModelPart leg2, ModelPart foreleg1, ModelPart foreleg2, ModelPart axe) {
    /** Lee los huesos de un modelo con los nombres del original. */
    public static ZombieRig of(ModelPart root) {
        ModelPart pelvis = root.getChild("pelvis");
        ModelPart waist = pelvis.getChild("waist");
        ModelPart chest = waist.getChild("chest");
        ModelPart arm1 = chest.getChild("arm1");
        ModelPart arm2 = chest.getChild("arm2");
        ModelPart forearm1 = arm1.getChild("fore_arm1");
        ModelPart leg1 = pelvis.getChild("leg1");
        ModelPart leg2 = pelvis.getChild("leg2");
        return new ZombieRig(pelvis, waist, chest, chest.getChild("head"), arm1, arm2, forearm1,
                arm2.getChild("fore_arm2"), leg1, leg2, leg1.getChild("fore_leg1"), leg2.getChild("fore_leg2"),
                forearm1.hasChild("axe") ? forearm1.getChild("axe") : new ModelPart(List.of(), Map.of()));
    }

    void copyFrom(ZombieRig other) {
        this.pelvis.copyFrom(other.pelvis);
        this.waist.copyFrom(other.waist);
        this.chest.copyFrom(other.chest);
        this.head.copyFrom(other.head);
        this.arm1.copyFrom(other.arm1);
        this.arm2.copyFrom(other.arm2);
        this.forearm1.copyFrom(other.forearm1);
        this.forearm2.copyFrom(other.forearm2);
        this.leg1.copyFrom(other.leg1);
        this.leg2.copyFrom(other.leg2);
        this.foreleg1.copyFrom(other.foreleg1);
        this.foreleg2.copyFrom(other.foreleg2);
        this.axe.xRot = other.axe.xRot;
        if (this.axe.hasChild("roll")) this.axe.getChild("roll").zRot = other.axe.zRot;
    }
}
