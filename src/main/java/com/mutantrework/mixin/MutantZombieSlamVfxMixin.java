package com.mutantrework.mixin;

import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Aviso y onda visibles del golpe al suelo. No cambia el dano ni los tiempos del original. */
@Mixin(targets = "fuzs.mutantmonsters.world.entity.mutant.MutantZombie$SlamGroundGoal")
public abstract class MutantZombieSlamVfxMixin extends AnimationGoal<MutantZombie> {
    @Shadow
    private double dirX;
    @Shadow
    private double dirZ;

    private MutantZombieSlamVfxMixin(MutantZombie mob) {
        super(mob);
    }

    @Inject(method = "start", at = @At("TAIL"))
    private void mutantrework$warn(CallbackInfo ci) {
        if (this.mob.level() instanceof ServerLevel level) {
            // El golpe cae en el tick 12 y alcanza 8 bloques
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, 8.0F, Vfx.DANGER, 12, this.mob);
        }
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lfuzs/mutantmonsters/world/level/SeismicWave;createWaves(Lnet/minecraft/world/level/Level;Ljava/util/List;IIIII)V"))
    private void mutantrework$impact(CallbackInfo ci) {
        if (this.mob.level() instanceof ServerLevel level && Double.isFinite(this.dirX) && Double.isFinite(this.dirZ)) {
            Vfx.slam(level, this.mob.position().add(this.dirX * 2.0, 0.0, this.dirZ * 2.0), this.dirX, this.dirZ,
                    3.5F, Vfx.ZOMBIE);
        }
    }
}
