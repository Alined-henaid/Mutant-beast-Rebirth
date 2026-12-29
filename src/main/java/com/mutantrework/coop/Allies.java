package com.mutantrework.coop;

import com.mutantrework.ReworkConfig;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.Staged;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** Los otros mutantes de la ultima etapa que tiene cerca. Solo servidor. */
public final class Allies {
    private static final double RANGE = 36.0;
    private static final int EVERY = 20;

    private final Mob mob;
    @Nullable
    private MutantZombie zombie;
    @Nullable
    private MutantSkeleton skeleton;
    @Nullable
    private MutantCreeper creeper;
    @Nullable
    private MutantEnderman enderman;

    public Allies(Mob mob) {
        this.mob = mob;
    }

    /** Cada tick; solo busca una vez por segundo. */
    public void tick() {
        if ((this.mob.tickCount + this.mob.getId()) % EVERY != 0) return;
        this.zombie = null;
        this.skeleton = null;
        this.creeper = null;
        this.enderman = null;
        if (!ReworkConfig.COOP.get() || !Stage.isEnd(this.mob)) return;
        for (Mob other : this.mob.level().getEntitiesOfClass(Mob.class, this.mob.getBoundingBox().inflate(RANGE),
                found -> found != this.mob && found instanceof Staged && found.isAlive() && Stage.isEnd(found))) {
            if (other instanceof MutantZombie found) this.zombie = this.nearest(this.zombie, found);
            else if (other instanceof MutantSkeleton found) this.skeleton = this.nearest(this.skeleton, found);
            else if (other instanceof MutantCreeper found) this.creeper = this.nearest(this.creeper, found);
            else if (other instanceof MutantEnderman found) this.enderman = this.nearest(this.enderman, found);
        }
    }

    private <T extends Entity> T nearest(@Nullable T old, T found) {
        return old == null || found.distanceToSqr(this.mob) < old.distanceToSqr(this.mob) ? found : old;
    }

    @Nullable
    private static <T extends Entity> T present(@Nullable T ally) {
        return ally != null && ally.isAlive() ? ally : null;
    }

    @Nullable
    public MutantZombie zombie() {
        return present(this.zombie);
    }

    @Nullable
    public MutantSkeleton skeleton() {
        return present(this.skeleton);
    }

    @Nullable
    public MutantCreeper creeper() {
        return present(this.creeper);
    }

    @Nullable
    public MutantEnderman enderman() {
        return present(this.enderman);
    }
}
