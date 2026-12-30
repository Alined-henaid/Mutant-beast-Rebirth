package com.mutantrework.enderman;

import com.mutantrework.coop.Hunt;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Se acerca al objetivo entre ataques y se planta delante. */
public class EndermanChaseGoal extends Goal {
    private final MutantEnderman mob;
    private int repath;

    public EndermanChaseGoal(MutantEnderman mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return EndermanCombat.canHarm(this.mob, this.mob.getTarget());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.repath = 0;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) return;
        this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--this.repath > 0) return;
        this.repath = 10;
        if (this.mob.distanceToSqr(target) < 9.0) this.mob.getNavigation().stop();
        else Hunt.approach(this.mob, target, 1.35);
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }
}
