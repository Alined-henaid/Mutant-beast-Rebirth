package com.mutantrework.mixin;

import com.mutantrework.coop.Feud;
import com.mutantrework.coop.Truce;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Los mutantes no buscan mobs ni se vengan de ellos, y los mobs a los que les rebotan los golpes tampoco los buscan. Va aqui y no en el evento de cambio de objetivo porque un goal
 * cuyo objetivo se cancela sigue activo y no deja elegir al jugador.
 */
@Mixin(TargetingConditions.class)
abstract class TargetingConditionsMixin {
    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void mutantrework$onlyPlayers(@Nullable LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (attacker != null && (Truce.ignores(attacker, target) || Feud.refuses(attacker, target))) cir.setReturnValue(false);
    }
}
