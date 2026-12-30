package com.mutantrework.pig;

import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Quieto por orden de su dueno. El del juego exige estar en el suelo, y este tambien se queda en paredes y techos. */
public final class StayGoal extends Goal {
    private final SpiderPig mob;

    public StayGoal(SpiderPig mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.mob.isInSittingPose();
    }

    @Override
    public void start() {
        this.mob.getNavigation().stop();
    }
}
