package com.mutantrework.creeper;

import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import org.jetbrains.annotations.Nullable;

/** Lo que MutantCreeperMixin anade a MutantCreeper. */
public interface ReworkedCreeper {
    int CHEST = 0;
    int BACK = 1;
    int RIGHT = 2;
    int LEFT = 3;

    static ReworkedCreeper of(MutantCreeper creeper) {
        return (ReworkedCreeper) creeper;
    }

    /** 0: original, sin rework. 1: militar. 2: medio robot. 3: robot entero. */
    int mutantrework$phase();

    void mutantrework$setPhase(int phase);

    /** Estado de una placa: 0 rota o sin poner, 1 casi rota, 2 agrietada, 3 entera. */
    int mutantrework$plate(int side);

    void mutantrework$setPlate(int side, int stage);

    /** Lanzo su cabeza y todavia no ha vuelto. */
    boolean mutantrework$isHeadless();

    void mutantrework$setHeadless(boolean headless);

    /** Escudos que lo rodean, de 0 a 4. */
    int mutantrework$shields();

    void mutantrework$setShields(int count);

    CreeperAction mutantrework$action();

    void mutantrework$setAction(CreeperAction action);

    /** Ticks desde que empezo la accion. */
    int mutantrework$actionTick();

    /** Nulo en el cliente y cuando el rework esta apagado. */
    @Nullable
    CreeperBrain mutantrework$brain();
}
