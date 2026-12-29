package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonAnimations;
import com.mutantrework.skeleton.Hover;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ballesta voladora del creeper. Flota junto al hombro del esqueleto y dispara mientras el suelta su rafaga. */
public class CrossbowDrone extends CreeperGadget {
    public static final int IDLE = 0;
    public static final int FIRING = 1;
    private static final int EVERY = 6;
    private static final int WINDUP = 14;

    private static final EntityDataAccessor<Integer> FRIEND = SynchedEntityData.defineId(CrossbowDrone.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> INDEX = SynchedEntityData.defineId(CrossbowDrone.class, EntityDataSerializers.BYTE);

    public CrossbowDrone(EntityType<? extends CrossbowDrone> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public CrossbowDrone(MutantCreeper owner, MutantSkeleton friend, Vec3 from, int index) {
        this(ModEntities.CROSSBOW_DRONE.get(), owner.level());
        this.entityData.set(FRIEND, friend.getId());
        this.entityData.set(INDEX, (byte) index);
        this.setup(owner, from);
        this.health = 20.0F;
        this.setDeltaMovement(0.0, 0.4, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FRIEND, -1);
        builder.define(INDEX, (byte) 0);
    }

    @Override
    protected boolean breakable() {
        return true;
    }

    /** Cuerda tensada, de 0 a 1. Solo cliente. */
    public float draw(float partialTick) {
        if (this.state() != FIRING) return 1.0F;
        float t = this.stateTicks + partialTick - WINDUP;
        return t < 0.0F ? 1.0F : Mth.clamp(t % EVERY / (EVERY - 1.0F), 0.0F, 1.0F);
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (!(level.getEntity(this.entityData.get(FRIEND)) instanceof MutantSkeleton friend) || !friend.isAlive()
                || friend.distanceToSqr(this) > 80.0 * 80.0) {
            this.fizzle(level);
            return;
        }
        LivingEntity target = friend.getTarget();
        this.follow(friend.isInvisible() ? mob : friend);
        Vec3 way = target == null ? friend.getLookAngle() : target.getBoundingBox().getCenter().subtract(this.position());
        if (way.lengthSqr() > 1.0E-4) {
            this.setYRot(Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F, 14.0F));
            this.setXRot(Mth.approachDegrees(this.getXRot(), (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), 10.0F));
        }
        if (this.tickCount % 16 == 0) this.playSound(SoundEvents.BEE_LOOP, 0.4F, 1.5F);
        boolean planted = target != null && (friend.getAnimation() == SkeletonAnimations.BARRAGE || friend.getAnimation() == SkeletonAnimations.BARRAGE_FAST);
        if (planted != (this.state() == FIRING)) {
            this.setState(planted ? FIRING : IDLE);
            if (planted) this.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.5F, 1.3F);
        }
        // Alternadas entre las dos
        if (!planted || this.stateTicks < WINDUP || (this.stateTicks + this.entityData.get(INDEX) * EVERY / 2) % EVERY != 0) return;
        Vec3 dir = Vec3.directionFromRotation(this.getXRot(), this.getYRot())
                .add(this.random.nextGaussian() * 0.03, this.random.nextGaussian() * 0.025, this.random.nextGaussian() * 0.03);
        Vec3 pos = this.getBoundingBox().getCenter().add(dir.scale(0.9));
        level.addFreshEntity(new HunterBolt(friend, HunterBolt.Kind.LIGHT, pos, dir.scale(3.5), ReworkConfig.CROSSBOW_DRONES.damage(1.0)));
        Vfx.send(level, VfxType.MUZZLE, pos, dir, 0.4F, Vfx.REDSTONE, 1, null);
        this.playSound(SoundEvents.CROSSBOW_SHOOT, 0.9F, 1.4F);
    }

    private void follow(LivingEntity host) {
        Vec3 back = Vec3.directionFromRotation(0.0F, host.yBodyRot);
        double side = this.entityData.get(INDEX) == 0 ? 2.1 : -2.1;
        Vec3 goal = host.position().add(back.z * side - back.x * 0.6, Hover.lift(host) + host.getBbHeight() + 0.5 + 0.2 * Math.sin(this.tickCount * 0.11 + side),
                -back.x * side - back.z * 0.6);
        Vec3 way = goal.subtract(this.position());
        double distance = way.length();
        Vec3 want = distance > 1.0E-4 ? way.scale(Math.min(0.55, distance * 0.25) / distance) : Vec3.ZERO;
        this.setDeltaMovement(this.getDeltaMovement().lerp(want, 0.3));
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    @Override
    protected void broken(ServerLevel level) {
        Vfx.send(level, VfxType.FORGE, this.position(), 1.0F, Vfx.LAVA, 1);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.6F);
        this.fizzle(level);
    }
}
