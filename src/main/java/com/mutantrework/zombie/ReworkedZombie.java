package com.mutantrework.zombie;

import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Lo que MutantZombieMixin anade a MutantZombie. */
public interface ReworkedZombie {
    static ReworkedZombie of(MutantZombie zombie) {
        return (ReworkedZombie) zombie;
    }

    /** Mascara de {@link Gear} puesto. Sincronizada. */
    int mutantrework$gear();

    void mutantrework$setGear(int worn);

    /** Piezas que se ven: las puestas menos las perdidas al caer, que siguen protegiendo. */
    int mutantrework$shownGear();

    void mutantrework$loseGear(Gear gear);

    /** Vuelven a verse todas las piezas. */
    void mutantrework$restoreGear();

    /** Lo que queda del escudo de energia, de 0 a 1. Sincronizado. */
    float mutantrework$shield();

    void mutantrework$setShield(float part);

    /** Bloques del escombro que sostiene; aire si no tiene. Sincronizados. */
    BlockState mutantrework$rockTop();

    BlockState mutantrework$rockBase();

    void mutantrework$setRock(BlockState top, BlockState base);

    /** Nulo en el cliente y cuando el rework esta apagado. */
    @Nullable
    ZombieBrain mutantrework$brain();

    /** Hace salir un zombie del suelo tras {@code delay} ticks, con el sistema del original. */
    void mutantrework$raise(BlockPos ground, int delay);
}
