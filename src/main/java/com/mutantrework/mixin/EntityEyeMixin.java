package com.mutantrework.mixin;

import com.mutantrework.pig.PigCrawler;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Los ojos de quien monta un cerdo por paredes y techos: de ahi salen la mira y el alcance, en los dos lados. */
@Mixin(Entity.class)
abstract class EntityEyeMixin {
    @Shadow
    private Entity vehicle;

    @ModifyReturnValue(method = {"getEyePosition()Lnet/minecraft/world/phys/Vec3;", "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"}, at = @At("RETURN"))
    private Vec3 mutantrework$riderEye(Vec3 original) {
        return this.vehicle instanceof SpiderPig pig && (Object) this instanceof Player rider ? PigCrawler.riderEye(rider, pig, original) : original;
    }
}
