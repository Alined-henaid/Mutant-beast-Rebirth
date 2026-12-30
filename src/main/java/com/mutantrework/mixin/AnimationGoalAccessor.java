package com.mutantrework.mixin;

import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Quien ejecuta un ataque del original. */
@Mixin(AnimationGoal.class)
public interface AnimationGoalAccessor {
    @Accessor("mob")
    Mob mutantrework$mob();
}
