package com.mutantrework.mixin;

import com.mutantrework.client.WitheredTexture;
import com.mutantrework.stage.Stage;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.mutantmonsters.client.renderer.entity.MutantSkeletonRenderer;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** En la ultima etapa es un esqueleto wither. */
@Mixin(MutantSkeletonRenderer.class)
abstract class MutantSkeletonRendererMixin {
    @ModifyReturnValue(method = "getTextureLocation(Lfuzs/mutantmonsters/world/entity/mutant/MutantSkeleton;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"))
    private ResourceLocation mutantrework$withered(ResourceLocation original, MutantSkeleton mob) {
        return Stage.isEnd(mob) ? WitheredTexture.get() : original;
    }
}
