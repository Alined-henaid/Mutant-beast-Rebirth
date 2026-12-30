package com.mutantrework.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mutantrework.coop.Feud;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.world.damagesource.DamageSource;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** El original no deja que un zombie, mutante o no, lo dane: si otro mod los enfrenta, si. */
@Mixin(MutantZombie.class)
abstract class MutantZombieDuelMixin {
    @ModifyExpressionValue(method = "hurt", at = @At(value = "INVOKE", target = "Lfuzs/mutantmonsters/world/entity/mutant/MutantZombie;canHarm(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mutantrework$rivalsHurt(boolean original, @Local(argsOnly = true) DamageSource source) {
        return original || Feud.fights(source.getEntity(), (Entity) (Object) this);
    }
}
