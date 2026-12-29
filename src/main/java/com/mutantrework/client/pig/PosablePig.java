package com.mutantrework.client.pig;

import net.minecraft.client.model.geom.ModelPart;

/** Huesos del modelo original a los que se sujeta la armadura. */
public interface PosablePig {
    /** base, body2, body1, head, inner_head y butt, en ese orden. */
    ModelPart[] mutantrework$bones();
}
