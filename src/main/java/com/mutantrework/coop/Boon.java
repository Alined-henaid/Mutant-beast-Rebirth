package com.mutantrework.coop;

import com.mutantrework.stage.StageEvents;
import com.mutantrework.stage.Staged;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Mejora permanente que un mutante recibe de otro. Se guarda y se sincroniza junto a su etapa. */
public enum Boon {
    /** Lleva en la espalda el brazo de un esqueleto. */
    TURRET(MutantZombie.class, 4),
    /** Nucleo de energia: armadura de robot, escudo, vision termica y canon. */
    CORE(MutantZombie.class, 8),
    PAULDRONS(MutantSkeleton.class, 4),
    KNEES(MutantSkeleton.class, 8),
    ARROWS(MutantSkeleton.class, 16),
    /** Disparar ya no lo descubre. */
    CLOAK(MutantSkeleton.class, 32),
    BOOTS(MutantSkeleton.class, 64),
    GREAVES(MutantCreeper.class, 4),
    HELMET(MutantCreeper.class, 8);

    private static final Boon[] ALL = values();

    private final Class<? extends LivingEntity> type;
    private final int bit;

    Boon(Class<? extends LivingEntity> type, int bit) {
        this.type = type;
        this.bit = bit;
    }

    public static Boon byId(int id) {
        return ALL[Math.floorMod(id, ALL.length)];
    }

    public boolean fits(@Nullable Entity entity) {
        return this.type.isInstance(entity);
    }

    /** Si la tiene. Sirve en ambos lados. */
    public boolean in(@Nullable Entity entity) {
        return this.fits(entity) && (((Staged) entity).mutantrework$traits() & this.bit) != 0;
    }

    /** Servidor. */
    public void give(LivingEntity mob) {
        if (!this.fits(mob) || this.in(mob)) return;
        Staged.set(mob, ((Staged) mob).mutantrework$traits() | this.bit);
        StageEvents.refresh(mob);
    }
}
