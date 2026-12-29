package com.mutantrework.mixin;

import com.mutantrework.client.skeleton.PosableSkeleton;
import com.mutantrework.client.skeleton.SkeletonPoses;
import com.mutantrework.client.skeleton.SkeletonRig;
import fuzs.mutantmonsters.client.model.MutantSkeletonModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses del esqueleto cazador y acceso a los huesos para la ropa y la ballesta. */
@Mixin(MutantSkeletonModel.class)
public abstract class MutantSkeletonModelMixin implements PosableSkeleton {
    @Shadow
    @Final
    private ModelPart skeleBase;
    @Shadow
    private float partialTick;
    @Unique
    private SkeletonRig mutantrework$rig;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mutantrework$readBones(ModelPart root, ModelPart crossbow, CallbackInfo ci) {
        this.mutantrework$rig = new SkeletonRig(this.skeleBase);
    }

    @Inject(method = "setupAnim(Lfuzs/mutantmonsters/world/entity/mutant/MutantSkeleton;FFFFF)V", at = @At("TAIL"))
    private void mutantrework$pose(MutantSkeleton skeleton, float limbSwing, float limbSwingAmount, float ageInTicks,
                                   float netHeadYaw, float headPitch, CallbackInfo ci) {
        SkeletonPoses.apply(this.mutantrework$rig, skeleton, ageInTicks, netHeadYaw, headPitch, this.partialTick);
    }

    @Override
    public SkeletonRig mutantrework$rig() {
        return this.mutantrework$rig;
    }
}
