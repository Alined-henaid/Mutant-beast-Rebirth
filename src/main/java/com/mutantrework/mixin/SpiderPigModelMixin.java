package com.mutantrework.mixin;

import com.mutantrework.client.pig.PigPoses;
import com.mutantrework.client.pig.PosablePig;
import fuzs.mutantmonsters.client.model.SpiderPigModel;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpiderPigModel.class)
abstract class SpiderPigModelMixin implements PosablePig {
    @Shadow
    @Final
    private ModelPart head;
    @Shadow
    @Final
    private ModelPart innerHead;
    @Shadow
    @Final
    private ModelPart base;
    @Shadow
    @Final
    private ModelPart body1;
    @Shadow
    @Final
    private ModelPart body2;
    @Shadow
    @Final
    private ModelPart butt;
    @Shadow
    @Final
    private ModelPart frontLeg1;
    @Shadow
    @Final
    private ModelPart frontLeg2;

    @Inject(method = "setupAnim(Lfuzs/mutantmonsters/world/entity/mutant/SpiderPig;FFFFF)V", at = @At("TAIL"))
    private void mutantrework$pose(SpiderPig pig, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        PigPoses.pig(this.mutantrework$bones(), this.frontLeg1, this.frontLeg2, pig, ageInTicks);
    }

    @Override
    public ModelPart[] mutantrework$bones() {
        return new ModelPart[]{this.base, this.body2, this.body1, this.head, this.innerHead, this.butt};
    }
}
