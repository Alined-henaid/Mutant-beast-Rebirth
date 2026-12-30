package com.mutantrework.creeper;

import com.mutantrework.coop.Hunt;
import net.minecraft.world.phys.Vec3;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Se acerca al objetivo entre ataques y se planta delante. */
public class CreeperChaseGoal extends Goal {
    private final MutantCreeper mob;
    private final CreeperBrain brain;
    private int repath;

    public CreeperChaseGoal(MutantCreeper mob, CreeperBrain brain) {
        this.mob = mob;
        this.brain = brain;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return CreeperCombat.canHarm(this.mob, this.mob.getTarget());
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
        Vec3 refuge = this.brain.refuge(target);
        if (refuge != null) this.mob.getNavigation().moveTo(refuge.x, refuge.y, refuge.z, 1.4);
        else if (this.mob.distanceToSqr(target) < 6.0) this.mob.getNavigation().stop();
        else Hunt.approach(this.mob, target, this.brain.phase() == 3 ? 1.45 : 1.2);
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }
}
