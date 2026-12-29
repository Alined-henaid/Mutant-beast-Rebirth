package com.mutantrework.mixin;

import com.mutantrework.creeper.ReworkedCreeper;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Avisos del creeper mutante original, con el rework apagado: donde caera el salto y la explosion al morir. */
@Mixin(MutantCreeper.class)
public abstract class MutantCreeperVfxMixin {
    @Shadow
    private int jumpTick;

    @Inject(method = "tick", at = @At("TAIL"))
    private void mutantrework$markLanding(CallbackInfo ci) {
        MutantCreeper self = (MutantCreeper) (Object) this;
        if (this.jumpTick != 1 || !self.isJumpAttacking() || !(self.level() instanceof ServerLevel level)) return;
        Vec3 pos = self.position();
        Vec3 motion = self.getDeltaMovement();
        // En el aire sigue girando hacia su ruta con poca fuerza (LivingEntity.getFlyingSpeed); en 33 ticks son 1.5 bloques
        Path path = self.getNavigation().getPath();
        int node = path == null || path.isDone() ? Integer.MAX_VALUE : path.getNextNodeIndex();
        double steer = 0.02 * Math.min(1.0, 0.98 * self.getMoveControl().getSpeedModifier()
                * self.getAttributeValue(Attributes.MOVEMENT_SPEED));
        // Misma caida que LivingEntity.travel en el aire, hasta tocar suelo o agua
        for (int tick = 1; tick <= 100; tick++) {
            if (path != null && node < path.getNodeCount()) {
                Vec3 goal = path.getEntityPosAtNode(self, node);
                Vec3 toGoal = new Vec3(goal.x - pos.x, 0.0, goal.z - pos.z);
                double distance = toGoal.length();
                if (distance > 1.0E-3) motion = motion.add(toGoal.scale(steer / distance));
                if (pos.y > goal.y && Mth.floor(pos.x) == Mth.floor(goal.x) && Mth.floor(pos.z) == Mth.floor(goal.z)) {
                    node++;
                }
            }
            Vec3 next = pos.add(motion);
            HitResult hit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, self));
            if (hit.getType() != HitResult.Type.MISS && motion.y < 0.0) {
                Vfx.warning(level, hit.getLocation(), self.isCharged() ? 7.0F : 5.0F, tick, self);
                return;
            }
            if (hit.getType() != HitResult.Type.MISS) motion = new Vec3(0.0, motion.y, 0.0);
            else pos = next;
            motion = new Vec3(motion.x * 0.91, (motion.y - self.getGravity()) * 0.98, motion.z * 0.91);
        }
    }

    @Inject(method = "tickDeath", at = @At("HEAD"))
    private void mutantrework$warnDeath(CallbackInfo ci) {
        MutantCreeper self = (MutantCreeper) (Object) this;
        if (self.deathTime == 0 && ReworkedCreeper.of(self).mutantrework$phase() == 0 && self.level() instanceof ServerLevel level) {
            int color = self.isCharged() ? Vfx.CREEPER_CHARGED : Vfx.CREEPER;
            Vfx.warning(level, self.position(), self.isCharged() ? 12.0F : 9.0F, 100, self);
            Vfx.send(level, VfxType.IMPLOSION, self.position(), Vec3.ZERO, 4.0F, color, 100, self);
        }
    }
}
