package com.mutantrework.mixin;

import com.mutantrework.coop.Truce;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Ataques en area del original: empujan y dan efectos aunque el golpe no entre, asi que no deben encontrar a otros mutantes. */
@Mixin(targets = {
        "fuzs.mutantmonsters.world.entity.mutant.MutantZombie$RoarGoal",
        "fuzs.mutantmonsters.world.entity.mutant.MutantEnderman$ScreamGoal"
})
abstract class MutantAreaAttacksMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> mutantrework$spareMutants(List<Entity> found) {
        return Truce.filter(((AnimationGoalAccessor) this).mutantrework$mob(), found);
    }
}
