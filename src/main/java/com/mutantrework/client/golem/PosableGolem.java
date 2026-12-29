package com.mutantrework.client.golem;

import net.minecraft.client.model.geom.ModelPart;

/** Huesos del modelo original a los que se sujeta el equipo. El orden esta en GolemModels. */
public interface PosableGolem {
    ModelPart[] mutantrework$bones();
}
