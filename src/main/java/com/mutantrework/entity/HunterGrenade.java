package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Granada que rebota en los bloques y explota al agotarse la mecha. Cliente y servidor calculan el mismo rebote. */
public class HunterGrenade extends Projectile {
    public static final int FUSE = 56;
    /** Ticks finales en los que parpadea y se ve el circulo. */
    public static final int BLINK = 20;
    public static final double GRAVITY = 0.05;
    private static final double RADIUS = 3.4;
    private static final double HALF = 0.14;

    public HunterGrenade(EntityType<? extends HunterGrenade> type, Level level) {
        super(type, level);
    }

    public HunterGrenade(MutantSkeleton owner, Vec3 pos, Vec3 motion) {
        this(ModEntities.HUNTER_GRENADE.get(), owner.level());
        this.setOwner(owner);
        this.setPos(pos);
        this.setDeltaMovement(motion);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = this.getDeltaMovement().add(0.0, -GRAVITY, 0.0);
        Vec3 pos = this.position().add(0.0, HALF, 0.0);
        Vec3 left = motion;
        for (int i = 0; i < 3 && left.lengthSqr() > 1.0E-6; i++) {
            BlockHitResult hit = this.level().clip(new ClipContext(pos, pos.add(left), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() == HitResult.Type.MISS) {
                pos = pos.add(left);
                break;
            }
            Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            double into = motion.dot(normal);
            if (into < -0.12) this.playSound(SoundEvents.CHAIN_PLACE, 0.8F, 1.2F);
            // Un bote frena mucho mas que rodar: si no, pasaria de largo del objetivo
            boolean rolls = into > -0.09;
            Vec3 along = motion.subtract(normal.scale(into)).scale(rolls ? 0.75 : 0.4);
            motion = rolls ? along : along.add(normal.scale(-into * 0.4));
            pos = hit.getLocation().add(normal.scale(0.02));
            left = motion.scale(0.3);
        }
        this.setDeltaMovement(motion);
        this.setPos(pos.x, pos.y - HALF, pos.z);
        if (this.level() instanceof ServerLevel level) this.burn(level);
    }

    private void burn(ServerLevel level) {
        if (!(this.getOwner() instanceof MutantSkeleton mob) || !mob.isAlive()) {
            this.discard();
        } else if (this.tickCount >= FUSE) {
            this.discard();
            SkeletonCombat.blast(level, mob, this, this.position().add(0.0, 0.2, 0.0), RADIUS, ReworkConfig.GRENADE.damage(1.0), Vfx.LAVA);
        } else if (this.tickCount == FUSE - BLINK) {
            Vfx.warning(level, this.position().add(this.getDeltaMovement().multiply(4.0, 0.0, 4.0)), (float) RADIUS, BLINK, this);
        } else if (this.tickCount > FUSE - BLINK && this.tickCount % 4 == 0) {
            this.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 1.8F);
        }
    }
}
