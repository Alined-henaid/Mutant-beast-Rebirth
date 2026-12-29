package com.mutantrework.entity;

import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ReworkedZombie;
import com.mutantrework.zombie.ZombieBrain;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Ancla con la que el esqueleto engancha a un zombie mutante y lo lanza sobre el jugador. */
public class Anchor extends Projectile {
    private static final double SPEED = 2.2;
    private static final int MAX_FLIGHT = 20;
    /** Lo que tarda el zombie en agacharse y despegar. */
    private static final int HOLD = 16;
    /** Mutante al que esta enganchada, o -1. */
    private static final EntityDataAccessor<Integer> HOOKED = SynchedEntityData.defineId(Anchor.class, EntityDataSerializers.INT);

    @Nullable
    private MutantZombie zombie;
    @Nullable
    private LivingEntity prey;
    private int held;

    public Anchor(EntityType<? extends Anchor> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public Anchor(MutantSkeleton owner, MutantZombie zombie, LivingEntity prey, Vec3 pos) {
        this(ModEntities.ANCHOR.get(), owner.level());
        this.setOwner(owner);
        this.zombie = zombie;
        this.prey = prey;
        this.setPos(pos);
        this.home();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HOOKED, -1);
    }

    public boolean isHooked() {
        return this.entityData.get(HOOKED) >= 0;
    }

    private static Vec3 chest(Entity zombie) {
        return zombie.position().add(0.0, zombie.getBbHeight() * 0.62, 0.0);
    }

    private double home() {
        Vec3 way = chest(this.zombie).subtract(this.position());
        double distance = way.length();
        Vec3 dir = SkeletonCombat.aim(this.position(), chest(this.zombie), this.zombie);
        this.setDeltaMovement(dir.scale(Math.min(SPEED, distance)));
        this.setYRot((float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG));
        return distance;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantSkeleton mob) || !mob.isAlive() || this.zombie == null || !this.zombie.isAlive()
                    || this.tickCount > MAX_FLIGHT + HOLD + 4) {
                this.discard();
                return;
            }
            if (this.isHooked()) {
                if (++this.held > HOLD) this.discard();
                return;
            }
            if (this.tickCount > MAX_FLIGHT) {
                this.discard();
                return;
            }
            if (this.home() < 1.4) this.hook(level, this.zombie);
        } else if (this.isHooked()) {
            Entity hooked = this.level().getEntity(this.entityData.get(HOOKED));
            if (hooked != null) this.setPos(chest(hooked));
            return;
        }
        if (!this.isHooked()) this.setPos(this.position().add(this.getDeltaMovement()));
    }

    private void hook(ServerLevel level, MutantZombie zombie) {
        this.setPos(chest(zombie));
        this.setDeltaMovement(Vec3.ZERO);
        this.entityData.set(HOOKED, zombie.getId());
        ZombieBrain brain = ReworkedZombie.of(zombie).mutantrework$brain();
        if (brain != null && this.prey != null) brain.fling(this.prey);
        Vfx.send(level, VfxType.FORGE, this.position(), 1.6F, Vfx.PURPLE_FIRE, 1);
        this.playSound(SoundEvents.TRIDENT_HIT, 2.0F, 0.5F);
        this.playSound(SoundEvents.CHAIN_PLACE, 2.0F, 0.5F);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Entity owner = this.getOwner();
        return owner == null ? super.getBoundingBoxForCulling() : super.getBoundingBoxForCulling().minmax(owner.getBoundingBox());
    }
}
