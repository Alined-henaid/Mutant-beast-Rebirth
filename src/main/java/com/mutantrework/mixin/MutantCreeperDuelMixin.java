package com.mutantrework.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mutantrework.coop.Feud;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.world.damagesource.DamageSource;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Las explosiones lo curan, pero no las de otro creeper al que lo haya enfrentado otro mod: si no, no acabarian nunca. */
@Mixin(MutantCreeper.class)
abstract class MutantCreeperDuelMixin {
    @ModifyExpressionValue(method = "hurt", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/damagesource/DamageSource;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean mutantrework$rivalsHurt(boolean explosion, @Local(argsOnly = true) DamageSource source) {
        return explosion && !Feud.isForced((Entity) (Object) this, source.getEntity());
    }
}
