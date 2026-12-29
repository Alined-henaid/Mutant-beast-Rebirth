package com.mutantrework.mixin;

import com.mutantrework.client.enderman.EndermanPoses;
import com.mutantrework.client.enderman.EndermanRig;
import com.mutantrework.client.enderman.PosableEnderman;
import fuzs.mutantmonsters.client.model.MutantEndermanModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses nuevas del Enderman mutante. Su aspecto no cambia. */
@Mixin(MutantEndermanModel.class)
public abstract class MutantEndermanModelMixin implements PosableEnderman {
    @Shadow
    @Final
    private ModelPart pelvis;
    @Unique
    private EndermanRig mutantrework$rig;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mutantrework$readBones(ModelPart root, CallbackInfo ci) {
        this.mutantrework$rig = new EndermanRig(this.pelvis);
    }

    @Inject(method = "setupAnim(Lfuzs/mutantmonsters/world/entity/mutant/MutantEnderman;FFFFF)V", at = @At("TAIL"))
    private void mutantrework$pose(MutantEnderman mob, float limbSwing, float limbSwingAmount, float ageInTicks,
                                   float netHeadYaw, float headPitch, CallbackInfo ci) {
        EndermanPoses.apply(this.mutantrework$rig, mob, ageInTicks);
    }

    @Override
    public EndermanRig mutantrework$rig() {
        return this.mutantrework$rig;
    }
}
