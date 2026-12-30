package com.mutantrework.mixin;

import com.mutantrework.coop.Truce;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Golpes de cerca del original que barren alrededor. */
@Mixin(targets = {"fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton$MeleeGoal", "fuzs.mutantmonsters.world.entity.mutant.MutantEnderman$MeleeGoal"})
abstract class MutantMeleeAreaMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> mutantrework$spareMutants(List<LivingEntity> found) {
        return Truce.filter(((AnimationGoalAccessor) this).mutantrework$mob(), found);
    }
}
