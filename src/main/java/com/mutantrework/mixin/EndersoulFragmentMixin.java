package com.mutantrework.mixin;

import com.mutantrework.coop.Truce;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fuzs.mutantmonsters.world.entity.EndersoulFragment;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Fragmentos que suelta el enderman. Los que ha domado un jugador si empujan a los mutantes. */
@Mixin(EndersoulFragment.class)
abstract class EndersoulFragmentMixin {
    @ModifyExpressionValue(method = "explode", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> mutantrework$spareMutants(List<Entity> found) {
        return Truce.isHostile((Entity) (Object) this) ? Truce.filter((Entity) (Object) this, found) : found;
    }
}
