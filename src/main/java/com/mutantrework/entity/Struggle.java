package com.mutantrework.entity;

import net.minecraft.world.entity.Entity;

import java.util.function.Predicate;

/** Entidad que sujeta a un jugador hasta que pulsa bastantes teclas de movimiento. */
public interface Struggle {
    boolean holds(Entity entity);

    /** Una tecla de movimiento, de 0 a 3. */
    void struggle(int key);

    /** Avance para soltarse, de 0 a 1. */
    float progress();

    /** Tiempo que queda, de 1 a 0. */
    float timeLeft(float partialTick);

    /** Color de la barra. */
    int color();

    /** Sigue sujetando a esa entidad. */
    default boolean isActive(Entity entity) {
        return this instanceof Entity self && !self.isRemoved() && self.level() == entity.level() && this.holds(entity);
    }

    static Predicate<Entity> holding(Entity victim) {
        return entity -> entity instanceof Struggle struggle && struggle.holds(victim);
    }
}
