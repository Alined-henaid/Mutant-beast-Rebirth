package com.mutantrework.mixin;

import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Oculta la ballesta original: el cazador lleva la suya. */
@Mixin(targets = "fuzs.mutantmonsters.client.renderer.entity.MutantSkeletonRenderer$CrossbowLayer")
abstract class MutantSkeletonCrossbowMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILfuzs/mutantmonsters/world/entity/mutant/MutantSkeleton;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void mutantrework$hide(PoseStack pose, MultiBufferSource buffers, int light, MutantSkeleton skeleton, float limbSwing,
                                   float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch,
                                   CallbackInfo ci) {
        if (ReworkedSkeleton.of(skeleton).mutantrework$flag(ReworkedSkeleton.REWORKED)) ci.cancel();
    }
}
