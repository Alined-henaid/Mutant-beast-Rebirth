package com.mutantrework.mixin;

import com.mutantrework.client.pig.PigTilt;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inclina al cerdo en paredes y techos. SpiderPigRenderer hereda este metodo sin tocarlo. */
@Mixin(LivingEntityRenderer.class)
abstract class PigTiltMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void mutantrework$tilt(LivingEntity entity, PoseStack pose, float bob, float bodyYaw, float partialTick, float scale, CallbackInfo ci) {
        if (entity instanceof SpiderPig pig) PigTilt.apply(pig, pose, bodyYaw, partialTick);
    }
}
