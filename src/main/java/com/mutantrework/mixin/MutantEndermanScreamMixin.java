package com.mutantrework.mixin;

import com.mutantrework.coop.Truce;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Grito y muerte del enderman: capturan a los de alrededor. */
@Mixin(fuzs.mutantmonsters.world.entity.mutant.MutantEnderman.class)
abstract class MutantEndermanScreamMixin {
    @ModifyExpressionValue(method = {"updateScreamEntities", "tickDeath"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> mutantrework$spareMutants(List<Entity> found) {
        return Truce.filter((Entity) (Object) this, found);
    }
}
