package com.mutantrework.coop;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.stage.Stage;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Va a por el brazo que un esqueleto dejo clavado y se lo pone en la espalda. */
public class FetchArmGoal extends Goal {
    private static final double RANGE = 22.0;
    private static final double REACH = 3.2;
    private static final int MAX_TICKS = 160;

    private final MutantZombie mob;
    @Nullable
    private SeveredArm arm;
    private int ticks;
    private int nextLook;

    public FetchArmGoal(MutantZombie mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.mob.tickCount < this.nextLook || !Stage.isEnd(this.mob) || !ReworkConfig.COOP.get() || !ReworkConfig.BACK_TURRET.get()
                || Boon.TURRET.in(this.mob)) return false;
        this.nextLook = this.mob.tickCount + 10;
        this.arm = null;
        for (SeveredArm found : this.mob.level().getEntitiesOfClass(SeveredArm.class, this.mob.getBoundingBox().inflate(RANGE),
                arm -> arm.isAlive() && arm.isPlanted() && arm.isSteel())) {
            if (this.arm == null || found.distanceToSqr(this.mob) < this.arm.distanceToSqr(this.mob)) this.arm = found;
        }
        return this.arm != null && !this.isBusy();
    }

    /** Con el jugador encima primero se defiende, salvo que el brazo este a un paso. */
    private boolean isBusy() {
        LivingEntity target = this.mob.getTarget();
        return target != null && this.arm != null && this.mob.distanceToSqr(target) < 16.0 && this.mob.distanceToSqr(this.arm) > 64.0;
    }

    @Override
    public boolean canContinueToUse() {
        return this.arm != null && this.arm.isAlive() && this.ticks < MAX_TICKS && !this.isBusy();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.ticks = 0;
    }

    @Override
    public void tick() {
        if (this.arm == null) return;
        this.mob.getLookControl().setLookAt(this.arm, 30.0F, 30.0F);
        if (this.mob.distanceToSqr(this.arm) < REACH * REACH) {
            this.arm.claim(this.mob);
            this.arm = null;
        } else if (this.ticks++ % 10 == 0) {
            this.mob.getNavigation().moveTo(this.arm, 1.35);
        }
    }

    @Override
    public void stop() {
        this.arm = null;
        this.mob.getNavigation().stop();
        this.nextLook = this.mob.tickCount + 60;
    }
}
