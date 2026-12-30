package com.mutantrework.creeper;

import com.mutantrework.stage.Stage;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.List;

/** Elige un ataque segun la situacion y lo ejecuta hasta el final. */
public class CreeperAttackGoal extends Goal {
    private final MutantCreeper mob;
    private final CreeperBrain brain;
    private final ReworkedCreeper state;
    private final List<CreeperAttack> attacks;
    private CreeperAttack attack;
    private LivingEntity chosen;

    public CreeperAttackGoal(MutantCreeper mob, CreeperBrain brain) {
        this.mob = mob;
        this.brain = brain;
        this.state = ReworkedCreeper.of(mob);
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        this.attacks = List.of(new PhaseChange(mob, brain), new BodyAttacks.Headbutt(mob, brain), new BodyAttacks.Leap(mob, brain),
                new BodyAttacks.Roll(mob, brain), new GadgetAttacks.Silo(mob, brain), new GadgetAttacks.Sticky(mob, brain),
                new GadgetAttacks.Drills(mob, brain), new GadgetAttacks.Drones(mob, brain), new GadgetAttacks.Torches(mob, brain),
                new Guns(mob, brain), new CoopGadgets.Gifts(mob, brain), new CoopGadgets.FriendTorches(mob, brain),
                new CoopGadgets.Crossbows(mob, brain), new CoopGadgets.HeadThrow(mob, brain),
                new BodyAttacks.Cover(mob, brain), new Hop(mob, brain));
        this.attack = this.attacks.getFirst();
    }

    @Override
    public boolean canUse() {
        if (!this.mob.onGround() && !this.mob.isInWater()) return false;
        LivingEntity target = this.mob.getTarget();
        if (target != null && !CreeperCombat.canHarm(this.mob, target)) target = null;
        this.chosen = target;
        if (this.attacks.getFirst().weight(target, 0.0, true) > 0) {
            this.attack = this.attacks.getFirst();
            return true;
        }
        if (this.brain.pause > 0 || target == null) return false;
        double distance = this.mob.distanceTo(target);
        boolean sight = this.mob.hasLineOfSight(target);
        int[] weights = new int[this.attacks.size()];
        int total = 0;
        Stage stage = Stage.of(this.mob);
        for (int i = 1; i < weights.length; i++) {
            if (!this.attacks.get(i).allowed(stage) || !this.attacks.get(i).isReady()) continue;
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
        CreeperAction action = this.state.mutantrework$action();
        return action != CreeperAction.NONE && this.state.mutantrework$actionTick() < action.duration;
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
