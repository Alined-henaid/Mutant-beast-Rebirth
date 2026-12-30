package com.mutantrework.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mutantrework.coop.Feud;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** El original no deja que otro enderman mutante lo dane: si otro mod los enfrenta, si. */
@Mixin(MutantEnderman.class)
abstract class MutantEndermanDuelMixin {
    /** La segunda lectura es la que busca a otro como el; la primera, al dragon. */
    @ModifyExpressionValue(method = "hurt", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity mutantrework$rivalsHurt(Entity attacker) {
        return Feud.fights(attacker, (Entity) (Object) this) ? null : attacker;
    }
}
