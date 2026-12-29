package com.mutantrework.vfx;

/** Entidad que elige la estela que deja. Se consulta al dibujar: sus datos llegan al cliente despues que ella. */
public interface Trailed {
    /** 0: sin estela. */
    float trailWidth();

    int trailColor();
}
