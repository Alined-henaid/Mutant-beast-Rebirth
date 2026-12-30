package com.mutantrework.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mutantrework.coop.Feud;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** El original no deja que otro esqueleto mutante lo dane: si otro mod los enfrenta, si. */
@Mixin(MutantSkeleton.class)
abstract class MutantSkeletonDuelMixin {
    @ModifyExpressionValue(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity mutantrework$rivalsHurt(Entity attacker) {
        // Solo afecta a esa comprobacion: el dano sigue llevando a su autor
        return Feud.fights(attacker, (Entity) (Object) this) ? null : attacker;
    }
}
