package com.mutantrework.stage;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

import java.util.List;
import java.util.function.Predicate;

/** Ataques del original que el rework quita. En la primera etapa se devuelven: al construirlo aun no se sabe cual es. */
public final class OldGoals {
    private final GoalSelector selector;
    private List<WrappedGoal> removed;

    public OldGoals(GoalSelector selector, Predicate<Goal> old) {
        this.selector = selector;
        this.removed = selector.getAvailableGoals().stream().filter(goal -> old.test(goal.getGoal())).toList();
        selector.removeAllGoals(old);
    }

    public void restore() {
        for (WrappedGoal goal : this.removed) this.selector.addGoal(goal.getPriority(), goal.getGoal());
        this.removed = List.of();
    }
}
