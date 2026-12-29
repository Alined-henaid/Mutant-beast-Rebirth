package com.mutantrework.enderman;

import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import org.jetbrains.annotations.Nullable;

/** Lo que MutantEndermanMixin anade a MutantEnderman. */
public interface ReworkedEnderman {
    /** Con rework. Los clones y los del mod original no lo llevan. */
    int ACTIVE = 1;
    /** Invulnerable por los senuelos. */
    int SHIELDED = 2;
    /** Deja imagenes al moverse. */
    int MIRAGE = 4;
    /** Primer bit de los brazos gastados por las cadenas; van seguidos los cuatro. */
    int SPENT = 8;
    /** Lleva la esfera del creeper: su proxima enderquinesis da descargas. */
    int CHARGED = 128;

    static ReworkedEnderman of(MutantEnderman enderman) {
        return (ReworkedEnderman) enderman;
    }

    boolean mutantrework$has(int flag);

    void mutantrework$set(int flag, boolean on);

    EndermanAction mutantrework$action();

    void mutantrework$setAction(EndermanAction action);

    /** Ticks desde que empezo la accion. */
    int mutantrework$actionTick();

    /** Brazo del golpe actual: 0 derecho, 1 izquierdo. */
    int mutantrework$arm();

    /** Nulo en el cliente y cuando el rework esta apagado. */
    @Nullable
    EndermanBrain mutantrework$brain();
}
