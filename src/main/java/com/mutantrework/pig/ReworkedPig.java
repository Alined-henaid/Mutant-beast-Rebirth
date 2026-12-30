package com.mutantrework.pig;

import com.mutantrework.entity.PigHunter;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Lo que el mixin anade al cerdo arana. */
public interface ReworkedPig {
    /** Cuelga del techo sin haber visto a nadie. */
    int HIDING = 1;
    /** Se quedo sin jinete: debil y domable. */
    int WEAK = 2;
    /** Huye hasta desaparecer. */
    int SCARED = 4;
    /** Ya recibio la pocion de curacion. */
    int CURED = 8;
    /** Ya comio la chuleta. */
    int FED = 16;
    /** Cuelga de una cuerda de seda. */
    int HANGING = 32;
    /** Nacio en la etapa End: mas rapido y con piezas de acero. */
    int STEEL = 64;

    static ReworkedPig of(SpiderPig pig) {
        return (ReworkedPig) pig;
    }

    RiderRole mutantrework$role();

    /** Lo convierte en cazador y le da su vida. */
    void mutantrework$setRole(RiderRole role);

    boolean mutantrework$has(int flag);

    void mutantrework$set(int flag, boolean on);

    /** Lado del bloque en que se apoya: DOWN en el suelo, UP en el techo. */
    Direction mutantrework$surface();

    void mutantrework$setSurface(Direction surface);

    /** Cazador con jinete o domado. */
    boolean mutantrework$canClimb();

    PigAction mutantrework$action();

    void mutantrework$setAction(PigAction action);

    int mutantrework$actionTick();

    /** Hacia donde lo mueve su cerebro cuando va por una pared o techo. */
    void mutantrework$setWish(Vec3 wish);

    @Nullable
    PigHunter mutantrework$hunter();

    /** Rumbo que mantiene quien lo conduce tras cambiar de superficie, o nulo. */
    @Nullable
    Vec3 mutantrework$held();

    void mutantrework$setHeld(@Nullable Vec3 way, int keys);

    /** Hacia donde es arriba en la pantalla de quien lo conduce. Solo en su cliente; nulo si su camara no gira con el cerdo. */
    @Nullable
    Vec3 mutantrework$viewUp();

    void mutantrework$setViewUp(@Nullable Vec3 up);

    /** Teclas con las que tomo ese rumbo. */
    int mutantrework$heldKeys();

    /** La pelea a la que pertenece, o nulo. */
    @Nullable
    UUID mutantrework$pack();

    void mutantrework$setPack(@Nullable UUID pack);

    /** Solo en el servidor y si es o fue un cazador. */
    @Nullable
    PigBrain mutantrework$brain();

    /** Deja de ser cazador: comportamiento del original, sin silla. */
    void mutantrework$release();
}
