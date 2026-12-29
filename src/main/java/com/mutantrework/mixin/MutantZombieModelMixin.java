package com.mutantrework.mixin;

import com.mutantrework.client.zombie.PosableModel;
import com.mutantrework.client.zombie.ZombiePoses;
import com.mutantrework.client.zombie.ZombieRig;
import fuzs.mutantmonsters.client.model.MutantZombieModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses de los ataques nuevos y acceso a los huesos para la capa de armadura. */
@Mixin(MutantZombieModel.class)
public abstract class MutantZombieModelMixin implements PosableModel {
    @Shadow
    private float partialTick;
    @Unique
    private ZombieRig mutantrework$rig;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mutantrework$readBones(ModelPart root, CallbackInfo ci) {
        this.mutantrework$rig = ZombieRig.of(root);
    }

    @Inject(method = "setupAnim(Lfuzs/mutantmonsters/world/entity/mutant/MutantZombie;FFFFF)V", at = @At("TAIL"))
    private void mutantrework$pose(MutantZombie zombie, float limbSwing, float limbSwingAmount, float ageInTicks,
                                   float netHeadYaw, float headPitch, CallbackInfo ci) {
        ZombiePoses.apply(this.mutantrework$rig, zombie, this.partialTick);
    }

    @Override
    public ZombieRig mutantrework$rig() {
        return this.mutantrework$rig;
    }
}
