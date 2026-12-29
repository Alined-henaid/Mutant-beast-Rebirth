package com.mutantrework.skeleton;

import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Sin presa conocida recorre su territorio en tramos largos, y asi reparte las trampas. */
public class PatrolGoal extends RandomStrollGoal {
    private final SkeletonBrain brain;

    public PatrolGoal(MutantSkeleton mob, SkeletonBrain brain) {
        super(mob, 1.0, 60, false);
        this.brain = brain;
    }

    @Override
    public boolean canUse() {
        return this.brain.isCalm() && super.canUse();
    }

    @Override
    @Nullable
    protected Vec3 getPosition() {
        Vec3 far = LandRandomPos.getPos(this.mob, 24, 7);
        return far != null ? far : LandRandomPos.getPos(this.mob, 10, 7);
    }
}
