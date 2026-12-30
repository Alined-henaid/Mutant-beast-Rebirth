package com.mutantrework.skeleton;

import com.mutantrework.entity.Courier;
import com.mutantrework.stage.Stage;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;

/** Elige un ataque segun la situacion y lo ejecuta hasta el final. */
public class SkeletonAttackGoal extends AnimationGoal<MutantSkeleton> {
    private final SkeletonBrain brain;
    private final List<SkeletonAttack> attacks;
    private final SkeletonAttack fetch;
    private final SkeletonAttack arrival;
    private SkeletonAttack attack;

    public SkeletonAttackGoal(MutantSkeleton mob, SkeletonBrain brain) {
        super(mob);
        this.brain = brain;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        this.fetch = new CoopAttacks.Fetch(mob, brain);
        this.arrival = new MasterArrival(mob, brain);
        this.attacks = List.of(
                this.arrival, new ArmAttacks.Detect(mob, brain), new ArmAttacks.Reattach(mob, brain), new ArmAttacks.Throw(mob, brain),
                new CloseAttacks.Strike(mob, brain), new CloseAttacks.Net(mob, brain), new CloseAttacks.Hook(mob, brain),
                new ShotAttacks.Heavy(mob, brain), new ShotAttacks.Explosive(mob, brain), new ShotAttacks.Barrage(mob, brain),
                new ShotAttacks.Grenades(mob, brain), new ShotAttacks.Sculk(mob, brain), new StalkAttack(mob, brain), new ShotAttacks.OldHeavy(mob, brain),
                new CoopAttacks.Chop(mob, brain), new CoopAttacks.Toss(mob, brain), new CoopAttacks.Fling(mob, brain),
                this.fetch);
        this.attack = this.attacks.getFirst();
    }

    @Override
    protected EntityAnimation getAnimation() {
        return this.attack.animation();
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.mob.getTarget();
        if (this.brain.pause > 0 || this.mob.isAnimationPlaying() || !this.mob.onGround() && !this.mob.isInWater()) return false;
        if (target == null || !SkeletonCombat.canHarm(this.mob, target)) return this.arriveOnly() || this.fetchOnly();
        double distance = this.mob.distanceTo(target);
        boolean sight = this.mob.hasLineOfSight(target);
        boolean netted = this.brain.isNetting(target);
        boolean aloft = this.brain.isAloft();
        int[] weights = new int[this.attacks.size()];
        int total = 0;
        Stage stage = Stage.of(this.mob);
        for (int i = 0; i < weights.length; i++) {
            SkeletonAttack candidate = this.attacks.get(i);
            if (!candidate.allowed(stage) || !candidate.isReady() || aloft && candidate.needsGround() || !sight && candidate.needsSight() || netted && !candidate.worksOnNet()
                    || this.brain.isAwaitingAxe() && !candidate.usesAxe() || this.brain.holdsAxe() && !candidate.usesAxe() && !candidate.worksWithAxe()) continue;
            weights[i] = candidate.weight(target, distance);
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

    /** Llego ante alguien en creativo: atrapa la bengala y ruge igual, aunque luego no lo ataque. */
    private boolean arriveOnly() {
        if (this.brain.caught == null) return false;
        Player viewer = this.mob.level().getNearestPlayer(this.mob.getX(), this.mob.getY(), this.mob.getZ(), 64.0, EntitySelector.NO_SPECTATORS);
        this.attack = this.arrival;
        this.attack.begin(viewer == null ? this.mob : viewer);
        return true;
    }

    /** Sin nadie a quien atacar tambien va a buscar la pieza que le traen. */
    private boolean fetchOnly() {
        Courier parcel = this.brain.isAxeBusy() ? null : this.brain.parcel();
        if (parcel == null || !this.fetch.allowed(Stage.of(this.mob)) || this.fetch.weight(parcel, 0.0) <= 0) return false;
        this.attack = this.fetch;
        this.attack.begin(parcel);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.attack.isFinished() && super.canContinueToUse();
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
