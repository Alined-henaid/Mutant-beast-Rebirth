package com.mutantrework.mixin;

import com.mutantrework.coop.Truce;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

import java.util.List;

/** Golpe al teletransportarse. El jugador usa el mismo con la mano de ender, y ese si afecta a los mutantes. */
@Mixin(MutantEnderman.class)
abstract class MutantEndermanTeleportMixin {
    @ModifyExpressionValue(method = "teleportAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<Entity> mutantrework$spareMutants(List<Entity> found, @Local(argsOnly = true) LivingEntity attacker) {
        return Truce.isHostile(attacker) ? Truce.filter(attacker, found) : found;
    }
}
