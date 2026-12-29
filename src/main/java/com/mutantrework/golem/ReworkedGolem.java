package com.mutantrework.golem;

import com.mutantrework.ReworkConfig;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Estado anadido al golem de nieve mutante. Lo sincronizado se empaqueta en un entero. */
public interface ReworkedGolem {
    int MAX_LEVEL = 10;
    /** Cinco piezas del esqueleto: calavera, peto, grebas, botas y ballesta. */
    int ALL_PIECES = 31;

    static ReworkedGolem of(MutantSnowGolem golem) {
        return (ReworkedGolem) golem;
    }

    static boolean enabled() {
        return ReworkConfig.GOLEM_REWORK.get();
    }

    static boolean isDowned(@Nullable Entity entity) {
        return entity instanceof MutantSnowGolem golem && of(golem).mutantrework$downed() > 0;
    }

    /** Bits: 0-2 equipo, 3-7 piezas, 8-11 nivel, 12-13 orden, 14 hielo dado, 15 pocion dada. */
    int mutantrework$state();

    void mutantrework$setState(int state);

    default int mutantrework$bits(int shift, int size) {
        return this.mutantrework$state() >> shift & (1 << size) - 1;
    }

    default void mutantrework$setBits(int shift, int size, int value) {
        int mask = (1 << size) - 1 << shift;
        this.mutantrework$setState(this.mutantrework$state() & ~mask | value << shift & mask);
    }

    default GolemGear mutantrework$gear() {
        return GolemGear.byId(this.mutantrework$bits(0, 3));
    }

    default int mutantrework$pieces() {
        return this.mutantrework$bits(3, 5);
    }

    default int mutantrework$level() {
        return this.mutantrework$bits(8, 4);
    }

    default GolemOrder mutantrework$order() {
        return GolemOrder.byId(this.mutantrework$bits(12, 2));
    }

    /** Segundos que le quedan derribado. 0: en pie. */
    int mutantrework$downed();

    void mutantrework$setDowned(int seconds);

    GolemAction mutantrework$action();

    void mutantrework$setAction(GolemAction action);

    /** Ticks de la accion actual, en ambos lados. */
    int mutantrework$actionTick();

    /** Solo servidor. */
    GolemBrain mutantrework$brain();

    boolean mutantrework$snowedOn();
}
