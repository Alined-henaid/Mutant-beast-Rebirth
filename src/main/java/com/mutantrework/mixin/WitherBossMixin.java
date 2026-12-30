package com.mutantrework.mixin;

import com.mutantrework.coop.Feud;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** El Wither es inmune a los no muertos, y el zombie y el esqueleto mutantes lo son: con quien pelea, no. */
@Mixin(WitherBoss.class)
abstract class WitherBossMixin {
    @ModifyExpressionValue(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity mutantrework$rivalsHurt(Entity attacker) {
        // Solo afecta a esa comprobacion: el dano sigue llevando a su autor
        return attacker != null && Feud.fights(attacker, (WitherBoss) (Object) this) ? null : attacker;
    }
}
