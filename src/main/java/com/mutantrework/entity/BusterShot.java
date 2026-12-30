package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/** Disparo cargado del canon del zombie. Atraviesa a cualquier numero de entidades y estalla contra el primer bloque. */
public class BusterShot extends Projectile implements Trailed {
    private static final int MAX_AGE = 40;
    private static final float BLAST_RADIUS = 3.4F;
    private static final EntityDataAccessor<Vector3f> MOTION = SynchedEntityData.defineId(BusterShot.class, EntityDataSerializers.VECTOR3);

    /** A quien ya golpeo. Lo comparten los disparos de una misma descarga. */
    private Set<Integer> struck = new HashSet<>();

    public BusterShot(EntityType<? extends BusterShot> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public BusterShot(MutantZombie owner, Vec3 from, Vec3 motion, Set<Integer> struck) {
        this(ModEntities.BUSTER_SHOT.get(), owner.level());
        this.struck = struck;
        this.setOwner(owner);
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

    // En vuelo el cliente lo mueve solo

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    public float trailWidth() {
        return 1.35F;
    }

    @Override
    public int trailColor() {
        return Vfx.CREEPER_CHARGED;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = this.getDeltaMovement();
        Vec3 next = this.position().add(motion);
        Vec3 center = this.getBoundingBox().getCenter();
        BlockHitResult wall = this.level().clip(new ClipContext(center, center.add(motion), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean stopped = wall.getType() != HitResult.Type.MISS;
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantZombie mob) || this.tickCount > MAX_AGE) {
                this.discard();
                return;
            }
            // Hasta la pared: lo que hay detras esta a cubierto
            this.pierce(level, mob, stopped ? wall.getLocation().subtract(center) : motion);
            if (stopped) {
                this.burst(level, mob, wall.getLocation());
                return;
            }
        } else if (stopped) {
            next = this.position().add(wall.getLocation().subtract(center));
            this.setDeltaMovement(Vec3.ZERO);
        }
        this.setPos(next);
    }

    private void pierce(ServerLevel level, MutantZombie mob, Vec3 motion) {
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(motion), other -> ZombieCombat.canHarm(this.getOwner(), other))) {
            if (!this.struck.add(living.getId())) continue;
            Vec3 push = ZombieCombat.flat(Vec3.ZERO, this.getDeltaMovement(), mob).scale(0.9).add(0.0, 0.3, 0.0);
            ZombieCombat.hit(mob, this, living, ReworkConfig.BUSTER.damage(1.0), push);
            Vfx.send(level, VfxType.PIERCE, living.getBoundingBox().getCenter(), this.getDeltaMovement().normalize(), 1.7F, Vfx.CREEPER_CHARGED, 10, null);
            this.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 1.6F);
        }
    }

    private void burst(ServerLevel level, MutantZombie mob, Vec3 pos) {
        for (LivingEntity living : ZombieCombat.around(mob, pos, BLAST_RADIUS, 1.5, 2.0)) {
            if (this.struck.add(living.getId())) ZombieCombat.hit(mob, this, living, ReworkConfig.BUSTER.damage(0.5), Vec3.ZERO);
        }
        Vfx.send(level, VfxType.SHELL, pos, BLAST_RADIUS, Vfx.CREEPER_CHARGED, 7);
        Vfx.send(level, VfxType.FORGE, pos, 1.8F, Vfx.CREEPER_CHARGED, 1);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.4F);
        this.discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }
}
