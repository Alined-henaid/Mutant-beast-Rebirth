package com.mutantrework.entity;

import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.creeper.Guns;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Bala de las ametralladoras del creeper. Solo se ve su estela. */
public class GunBullet extends Projectile implements Trailed {
    private static final int MAX_AGE = 24;
    private static final EntityDataAccessor<Vector3f> MOTION = SynchedEntityData.defineId(GunBullet.class, EntityDataSerializers.VECTOR3);

    private float damage;
    @Nullable
    private Guns guns;

    public GunBullet(EntityType<? extends GunBullet> type, Level level) {
        super(type, level);
    }

    public GunBullet(MutantCreeper mob, Guns guns, Vec3 from, Vec3 motion, float damage) {
        this(ModEntities.GUN_BULLET.get(), mob.level());
        this.setOwner(mob);
        this.guns = guns;
        this.damage = damage;
        this.setPos(from);
        this.setDeltaMovement(motion);
        this.entityData.set(MOTION, motion.toVector3f());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MOTION, new Vector3f());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (this.level().isClientSide() && MOTION.equals(key)) this.setDeltaMovement(new Vec3(this.entityData.get(MOTION)));
    }

    // En vuelo el cliente la mueve solo

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    public float trailWidth() {
        return 0.11F;
    }

    @Override
    public int trailColor() {
        return 0xE0A8FF;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 next = this.position().add(this.getDeltaMovement());
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantCreeper mob) || this.tickCount > MAX_AGE) {
                this.discard();
                return;
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
                // Muchas balas flojas: sin esto solo contaria una de cada cinco
                living.invulnerableTime = 0;
                CreeperCombat.hit(mob, mob.damageSources().mobProjectile(this, mob), living, this.damage, Vec3.ZERO);
                this.discard();
                return;
            }
            if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
                Vfx.send(level, VfxType.FORGE, blockHit.getLocation(), 0.25F, 0xE0A8FF, 1);
                if (this.guns != null) this.guns.chip(level, blockHit.getBlockPos());
                this.discard();
                return;
            }
        } else {
            BlockHitResult wall = this.level().clip(new ClipContext(this.position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (wall.getType() == HitResult.Type.BLOCK) {
                next = wall.getLocation();
                this.setDeltaMovement(Vec3.ZERO);
            }
        }
        this.setPos(next);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != this.getOwner() && CreeperCombat.canHarm(this.getOwner(), target);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
