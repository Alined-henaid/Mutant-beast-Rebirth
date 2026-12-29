package com.mutantrework.skeleton;

import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import org.jetbrains.annotations.Nullable;

/** Lo que MutantSkeletonMixin anade a MutantSkeleton. */
public interface ReworkedSkeleton {
    /** Banderas sincronizadas. Sin REWORKED se ve y pelea como el original. */
    int REWORKED = 1;
    /** Descubrio a un jugador: ojo encendido. */
    int EYE = 2;
    /** Le falta el brazo derecho; usa la segunda ballesta con el izquierdo. */
    int ARM_LOST = 4;
    /** Lleva el brazo arrancado en la mano izquierda. */
    int HOLDS_ARM = 8;
    int ON_WALL = 16;
    int ON_CEILING = 32;
    /** Camuflaje puesto o cubriendolo. Invisible de verdad solo cuando termina de cubrirlo. */
    int CLOAKED = 64;
    /** Pelea con el hacha de un zombie mutante. */
    int HOLDS_AXE = 128;
    /** No es una bandera sino un bit de sus rasgos: el hacha que lleva es la robotica. Solo cuenta con HOLDS_AXE. */
    int ROBOT_AXE = 128;

    static ReworkedSkeleton of(MutantSkeleton skeleton) {
        return (ReworkedSkeleton) skeleton;
    }

    boolean mutantrework$flag(int flag);

    void mutantrework$setFlag(int flag, boolean on);

    /** Servidor: muestra el gesto de desviar un proyectil. */
    void mutantrework$parry();

    /** Cliente: ticks que quedan del gesto de desviar un proyectil. */
    int mutantrework$parryTicks();

    /** Cliente: cuanto lo cubre el camuflaje, de 0 a 1. */
    float mutantrework$camo(float partialTick);

    /** Cuanto lo elevan las botas, en bloques. */
    float mutantrework$lift(float partialTick);

    /** Cliente: mientras se dibuja el camuflaje, el juego debe tratarlo como visible. */
    void mutantrework$setGhost(boolean ghost);

    /** Nulo en el cliente y cuando el rework esta apagado. */
    @Nullable
    SkeletonBrain mutantrework$brain();
}
