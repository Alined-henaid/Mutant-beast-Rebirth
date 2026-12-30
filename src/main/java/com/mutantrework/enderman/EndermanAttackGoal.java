package com.mutantrework.enderman;

import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.List;

/** Elige un ataque segun la situacion y lo ejecuta hasta el final. */
public class EndermanAttackGoal extends Goal {
    private final MutantEnderman mob;
    private final EndermanBrain brain;
    private final ReworkedEnderman state;
    private final List<EndermanAttack> attacks;
    private EndermanAttack attack;
    private LivingEntity chosen;

    public EndermanAttackGoal(MutantEnderman mob, EndermanBrain brain) {
        this.mob = mob;
        this.brain = brain;
        this.state = ReworkedEnderman.of(mob);
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        this.attacks = List.of(new BodyAttacks.Emerge(mob, brain), new BodyAttacks.Fist(mob, brain), new BodyAttacks.Roar(mob, brain),
                new SummonAttacks.Portals(mob, brain), new SummonAttacks.Decoys(mob, brain), new SummonAttacks.Chains(mob, brain),
                new SummonAttacks.Blocks(mob, brain), new SummonAttacks.Copy(mob, brain),
                new GrabAttacks.Kinesis(mob, brain), new GrabAttacks.Kidnap(mob, brain));
        this.attack = this.attacks.getFirst();
    }

    @Override
    public boolean canUse() {
        if (this.mob.isAnimationPlaying()) return false;
        LivingEntity target = this.mob.getTarget();
        if (target != null && !EndermanCombat.canHarm(this.mob, target)) target = null;
        this.chosen = target;
        if (this.attacks.getFirst().weight(target, 0.0, true) > 0) {
            this.attack = this.attacks.getFirst();
            return true;
        }
        if (this.brain.pause > 0 || target == null || !this.mob.onGround() && !this.mob.isInWater()) return false;
        double distance = this.mob.distanceTo(target);
        boolean sight = this.mob.hasLineOfSight(target);
        int[] weights = new int[this.attacks.size()];
        int total = 0;
        for (int i = 1; i < weights.length; i++) {
            if (!this.attacks.get(i).isReady()) continue;
            weights[i] = this.attacks.get(i).weight(target, distance, sight);
            total += weights[i];
        }
        if (total <= 0) return false;
        int roll = this.mob.getRandom().nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) {
                this.attack = this.attacks.get(i);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        EndermanAction action = this.state.mutantrework$action();
        return action != EndermanAction.NONE && this.state.mutantrework$actionTick() < action.duration;
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.mob.getNavigation().stop();
        if (this.mob.level() instanceof ServerLevel level) this.attack.begin(level, this.chosen);
    }

    @Override
    public void tick() {
        if (this.mob.level() instanceof ServerLevel level) this.attack.tick(level, this.state.mutantrework$actionTick());
    }

    @Override
    public void stop() {
        this.attack.end();
    }
}
