package com.mutantrework.mixin;

import com.mutantrework.enderman.EndermanDeath;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.client.renderer.entity.MutantEndermanRenderer;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Quita el desvanecido y el temblor del original: la muerte y el rugido nuevos traen los suyos. */
@Mixin(MutantEndermanRenderer.class)
abstract class MutantEndermanRendererMixin {
    @Inject(method = "render(Lfuzs/mutantmonsters/world/entity/mutant/MutantEnderman;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void mutantrework$broken(MutantEnderman mob, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (mob.deathTime >= EndermanDeath.BREAK && ReworkedEnderman.of(mob).mutantrework$has(ReworkedEnderman.ACTIVE)) ci.cancel();
    }

    @Inject(method = "hasAlternateRender(Lfuzs/mutantmonsters/world/entity/mutant/MutantEnderman;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void mutantrework$noFade(MutantEnderman mob, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfoReturnable<Boolean> cir) {
        if (ReworkedEnderman.of(mob).mutantrework$has(ReworkedEnderman.ACTIVE)) cir.setReturnValue(false);
    }

    @Inject(method = "getRenderOffset(Lfuzs/mutantmonsters/world/entity/mutant/MutantEnderman;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true)
    private void mutantrework$noShake(MutantEnderman mob, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (ReworkedEnderman.of(mob).mutantrework$has(ReworkedEnderman.ACTIVE)) cir.setReturnValue(Vec3.ZERO);
    }

    /** De cristal: solo lo dibuja EndermanBodyLayer. */
    @Inject(method = "getRenderType(Lfuzs/mutantmonsters/world/entity/mutant/MutantEnderman;ZZZ)Lnet/minecraft/client/renderer/RenderType;",
            at = @At("HEAD"), cancellable = true)
    private void mutantrework$crystal(MutantEnderman mob, boolean visible, boolean translucent, boolean glowing, CallbackInfoReturnable<RenderType> cir) {
        if (mob.deathTime >= EndermanDeath.SNAP && ReworkedEnderman.of(mob).mutantrework$has(ReworkedEnderman.ACTIVE)) cir.setReturnValue(null);
    }
}
