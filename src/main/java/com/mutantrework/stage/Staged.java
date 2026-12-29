package com.mutantrework.stage;

import net.minecraft.world.entity.Entity;

/** Lo que tienen en comun los cuatro mutantes: su etapa y sus mejoras permanentes. */
public interface Staged {
    /** Donde se guarda, en los datos persistentes de la entidad. */
    String TAG = "MutantReworkTraits";

    /** Los dos primeros bits son la etapa; los demas, mejoras. Sincronizado. */
    int mutantrework$traits();

    /** Solo cambia lo sincronizado. Para que se conserve hay que usar {@link #set}. */
    void mutantrework$syncTraits(int traits);

    /** Servidor, al entrar en el mundo: ajusta sus ataques a la etapa. */
    void mutantrework$applyStage();

    static void set(Entity entity, int traits) {
        entity.getPersistentData().putInt(TAG, traits);
        ((Staged) entity).mutantrework$syncTraits(traits);
    }
}
