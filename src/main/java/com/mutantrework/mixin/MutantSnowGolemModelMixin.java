package com.mutantrework.mixin;

import com.mutantrework.client.golem.GolemPoses;
import com.mutantrework.client.golem.PosableGolem;
import fuzs.mutantmonsters.client.model.MutantSnowGolemModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MutantSnowGolemModel.class)
abstract class MutantSnowGolemModelMixin implements PosableGolem {
    @Shadow
    @Final
    private ModelPart pelvis;
    @Shadow
    @Final
    private ModelPart abdomen;
    @Shadow
    @Final
    private ModelPart chest;
    @Shadow
    @Final
    private ModelPart head;
    @Shadow
    @Final
    private ModelPart innerHead;
    @Shadow
    @Final
    private ModelPart arm1;
    @Shadow
    @Final
    private ModelPart innerArm1;
    @Shadow
    @Final
    private ModelPart foreArm1;
    @Shadow
    @Final
    private ModelPart innerForeArm1;
    @Shadow
    @Final
    private ModelPart arm2;
    @Shadow
    @Final
    private ModelPart innerArm2;
    @Shadow
    @Final
    private ModelPart foreArm2;
    @Shadow
    @Final
    private ModelPart innerForeArm2;
    @Shadow
    @Final
    private ModelPart leg1;
    @Shadow
    @Final
    private ModelPart innerLeg1;
    @Shadow
    @Final
    private ModelPart foreLeg1;
    @Shadow
    @Final
    private ModelPart innerForeLeg1;
    @Shadow
    @Final
    private ModelPart leg2;
    @Shadow
    @Final
    private ModelPart innerLeg2;
    @Shadow
    @Final
    private ModelPart foreLeg2;
    @Shadow
    @Final
    private ModelPart innerForeLeg2;
    @Shadow
    private float partialTick;
    @Unique
    private ModelPart[] mutantrework$bones;

    @Inject(method = "setupAnim(Lfuzs/mutantmonsters/world/entity/mutant/MutantSnowGolem;FFFFF)V", at = @At("TAIL"))
    private void mutantrework$pose(MutantSnowGolem golem, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        // El original no reinicia este giro y la pose si lo usa
        this.head.yRot = 0.0F;
        GolemPoses.apply(this.mutantrework$bones(), golem, this.partialTick);
    }

    @Override
    public ModelPart[] mutantrework$bones() {
        if (this.mutantrework$bones == null) {
            this.mutantrework$bones = new ModelPart[]{this.pelvis, this.abdomen, this.chest, this.head, this.innerHead,
                    this.arm1, this.innerArm1, this.foreArm1, this.innerForeArm1, this.arm2, this.innerArm2, this.foreArm2, this.innerForeArm2,
                    this.leg1, this.innerLeg1, this.foreLeg1, this.innerForeLeg1, this.leg2, this.innerLeg2, this.foreLeg2, this.innerForeLeg2};
        }
        return this.mutantrework$bones;
    }
}
