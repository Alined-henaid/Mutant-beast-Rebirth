package com.mutantrework.zombie;

import com.mutantrework.stage.Stage;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.EnumSet;
import java.util.List;

/** Elige un ataque segun la distancia y lo ejecuta hasta el final. */
public class ZombieAttackGoal extends AnimationGoal<MutantZombie> {
    private final ZombieBrain brain;
    private final List<ZombieAttack> attacks;
    private ZombieAttack attack;

    public ZombieAttackGoal(MutantZombie mob, ZombieBrain brain) {
        super(mob);
        this.brain = brain;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        this.attacks = List.of(
                new RoarAttacks.Armor(mob, brain), new RoarAttacks.Horde(mob, brain),
                new MeleeAttacks.Punch(mob, brain), new MeleeAttacks.FistSlam(mob, brain),
                new MeleeAttacks.AxeSlam(mob, brain), new MeleeAttacks.Cleave(mob, brain),
                new MeleeAttacks.Spin(mob, brain),
                new RangedAttacks.Rock(mob, brain), new RangedAttacks.AxeThrow(mob, brain),
                new AerialAttacks.Leap(mob, brain), new AerialAttacks.Combo(mob, brain),
                new GrabAttack(mob, brain), new AxePass(mob, brain),
                new CoreAttacks.Buster(mob, brain), new CoreAttacks.HeatAxe(mob, brain));
        this.attack = this.attacks.getFirst();
    }

    @Override
    protected EntityAnimation getAnimation() {
        return this.attack.animation();
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.mob.getTarget();
        if (this.brain.pause > 0 || this.mob.isAnimationPlaying() || target == null || !target.isAlive()
                || !this.mob.onGround() && !this.mob.isInWater()) return false;
        double distance = this.mob.distanceTo(target);
        if (distance < 8.0) this.brain.rocks = 0;
        int[] weights = new int[this.attacks.size()];
        int total = 0;
        Stage stage = Stage.of(this.mob);
        boolean sight = this.mob.hasLineOfSight(target);
        for (int i = 0; i < weights.length; i++) {
            ZombieAttack candidate = this.attacks.get(i);
            weights[i] = candidate.allowed(stage) && candidate.isReady() && (sight || !candidate.needsSight()) ? candidate.weight(target, distance) : 0;
            total += weights[i];
        }
        if (total <= 0) return false;
        int roll = this.mob.getRandom().nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) {
                this.attack = this.attacks.get(i);
                this.attack.begin(target);
                return true;
            }
        }
        return false;
    }

    @Override
    public void start() {
        super.start();
        this.mob.getNavigation().stop();
        if (this.mob.level() instanceof ServerLevel level) this.attack.start(level);
    }

    @Override
    public void tick() {
        if (this.mob.level() instanceof ServerLevel level) this.attack.tick(level, this.mob.getAnimationTick());
    }

    @Override
    public void stop() {
        super.stop();
        this.attack.end();
    }
}
