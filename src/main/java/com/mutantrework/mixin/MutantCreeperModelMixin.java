package com.mutantrework.mixin;

import com.mutantrework.client.creeper.CreeperPoses;
import com.mutantrework.client.creeper.CreeperRig;
import com.mutantrework.client.creeper.PosableCreeper;
import com.mutantrework.client.creeper.TornSkin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.client.model.MutantCreeperModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses del creeper mutante y piel que se rasga para dejar ver el robot. */
@Mixin(MutantCreeperModel.class)
public abstract class MutantCreeperModelMixin implements PosableCreeper {
    @Shadow
    @Final
    private ModelPart pelvis;
    @Unique
    private CreeperRig mutantrework$rig;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mutantrework$readBones(ModelPart root, CallbackInfo ci) {
        this.mutantrework$rig = new CreeperRig(this.pelvis);
    }

    @Inject(method = "setupAnim(Lfuzs/mutantmonsters/world/entity/mutant/MutantCreeper;FFFFF)V", at = @At("TAIL"))
    private void mutantrework$pose(MutantCreeper creeper, float limbSwing, float limbSwingAmount, float ageInTicks,
                                   float netHeadYaw, float headPitch, CallbackInfo ci) {
        CreeperPoses.apply(this.mutantrework$rig, creeper, limbSwing, limbSwingAmount, ageInTicks);
    }

    @Inject(method = "renderToBuffer", at = @At("HEAD"), cancellable = true)
    private void mutantrework$tornSkin(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        // El modelo del aura del cargado se dibuja entero
        if (!this.mutantrework$rig.main || this.mutantrework$rig.torn <= 0.0F) return;
        TornSkin.render(this.mutantrework$rig, pose, buffer, light, overlay, color);
        ci.cancel();
    }

    @Override
    public CreeperRig mutantrework$rig() {
        return this.mutantrework$rig;
    }
}
