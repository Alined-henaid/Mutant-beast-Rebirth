package com.mutantrework.entity;

import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import com.mutantrework.stage.Staged;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.coop.Boon;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Brazo arrancado: vuela, se clava y dispara como una torreta hasta que lo destruyan. */
public class SeveredArm extends Mob implements Enemy {
    public static final double GRAVITY = 0.05;
    private static final int RELOAD = 50;
    /** Ticks antes del disparo en los que tensa la cuerda. */
    private static final int LOAD = 16;
    private static final double RANGE = 26.0;

    private static final EntityDataAccessor<Boolean> PLANTED = SynchedEntityData.defineId(SeveredArm.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LOADED = SynchedEntityData.defineId(SeveredArm.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> STEEL = SynchedEntityData.defineId(SeveredArm.class, EntityDataSerializers.BOOLEAN);
    @Nullable
    private MutantSkeleton owner;
    private int reload = RELOAD;
    private boolean struck;
    private float aimYaw;
    private float aimPitch;
    /** Cliente: retroceso del ultimo disparo. */
    public int recoil;

    public SeveredArm(EntityType<? extends SeveredArm> type, Level level) {
        super(type, level);
    }

    public SeveredArm(MutantSkeleton owner, Vec3 pos, Vec3 motion) {
        this(ModEntities.SEVERED_ARM.get(), owner.level());
        this.owner = owner;
        this.entityData.set(STEEL, Stage.isEnd(owner));
        this.moveTo(pos.x, pos.y, pos.z, owner.getYHeadRot(), 0.0F);
        this.yHeadRot = this.yBodyRot = this.aimYaw = this.getYRot();
        this.setDeltaMovement(motion);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(ReworkConfig.SKELETON_ARM_HEALTH.get());
        this.setHealth(this.getMaxHealth());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PLANTED, false);
        builder.define(LOADED, false);
        builder.define(STEEL, false);
    }

    /** Era de un esqueleto en la ultima etapa. */
    public boolean isSteel() {
        return this.entityData.get(STEEL);
    }

    public boolean isPlanted() {
        return this.entityData.get(PLANTED);
    }

    public boolean isLoaded() {
        return this.entityData.get(LOADED);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (LOADED.equals(key) && this.level().isClientSide() && !this.isLoaded() && this.isPlanted()) this.recoil = 6;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.recoil > 0) this.recoil--;
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        MutantSkeleton mob = this.owner;
        if (mob == null || !mob.isAlive() || mob.level() != level) {
            this.discard();
            return;
        }
        if (this.isPlanted()) this.shoot(level, mob);
        else this.fall(level, mob);
        // Los controles de Mob enderezan la cabeza cada tick: se vuelve a poner
        this.setYRot(this.aimYaw);
        this.setXRot(this.aimPitch);
        this.yHeadRot = this.yBodyRot = this.aimYaw;
    }

    /** El zombie se lo pone en la espalda. */
    public void claim(MutantZombie zombie) {
        SkeletonBrain brain = this.owner == null ? null : ReworkedSkeleton.of(this.owner).mutantrework$brain();
        if (brain == null || !(this.level() instanceof ServerLevel level)) return;
        brain.giveArm(zombie);
        Boon.TURRET.give(zombie);
        Vfx.send(level, VfxType.FORGE, zombie.position().add(0.0, 2.8, 0.0), 1.8F, Vfx.HUNTER, 1);
        zombie.playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 2.0F, 0.6F);
        zombie.playSound(SoundEvents.BONE_BLOCK_PLACE, 2.0F, 0.6F);
        this.discard();
    }

    private void fall(ServerLevel level, MutantSkeleton mob) {
        if (!this.struck) {
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.3), other -> SkeletonCombat.canHarm(mob, other))) {
                this.struck = true;
                Vec3 push = ZombieCombat.flat(Vec3.ZERO, this.getDeltaMovement(), mob).scale(0.8).add(0.0, 0.3, 0.0);
                SkeletonCombat.hit(mob, this, living, ReworkConfig.ARM_THROW.damage(1.0), push);
            }
        }
        if (!this.onGround() && this.tickCount < 80) return;
        this.entityData.set(PLANTED, true);
        this.setDeltaMovement(Vec3.ZERO);
        Vfx.slam(level, this.position(), 0.0, 0.0, 2.2F, Vfx.SKELETON);
        this.playSound(SoundEvents.TRIDENT_HIT_GROUND, 2.0F, 0.5F);
        this.playSound(SoundEvents.BONE_BLOCK_BREAK, 2.0F, 0.6F);
    }

    private void shoot(ServerLevel level, MutantSkeleton mob) {
        LivingEntity target = mob.getTarget();
        boolean sees = target != null && SkeletonCombat.canHarm(mob, target) && this.distanceToSqr(target) < RANGE * RANGE
                && this.hasLineOfSight(target);
        if (!sees) {
            this.reload = Math.max(this.reload, LOAD + 1);
            this.entityData.set(LOADED, false);
            return;
        }
        Vec3 from = this.getEyePosition();
        Vec3 way = target.getBoundingBox().getCenter().subtract(from);
        // Gira despacio: moverse alrededor la hace fallar
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        this.aimYaw = Mth.approachDegrees(this.aimYaw, yaw, 7.0F);
        this.aimPitch = Mth.approachDegrees(this.aimPitch, pitch, 7.0F);
        this.reload--;
        if (this.reload == LOAD) {
            this.entityData.set(LOADED, true);
            this.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.5F, 0.8F);
        } else if (this.reload <= 0) {
            this.reload = RELOAD;
            this.entityData.set(LOADED, false);
            Vec3 dir = Vec3.directionFromRotation(this.aimPitch, this.aimYaw);
            level.addFreshEntity(new HunterBolt(mob, HunterBolt.Kind.HEAVY, from.add(dir.scale(0.8)), dir.scale(6.0), ReworkConfig.ARM_THROW.damage(0.5)));
            this.playSound(SoundEvents.CROSSBOW_SHOOT, 1.5F, 0.8F);
            Vfx.send(level, VfxType.MUZZLE, from.add(dir.scale(1.4)), dir, 0.8F, Vfx.HUNTER, 1, null);
        }
    }

    /** No camina: en el aire sigue su parabola y clavado solo cae si le quitan el suelo. */
    @Override
    public void travel(Vec3 input) {
        if (this.level().isClientSide()) return;
        Vec3 motion = this.isPlanted() ? new Vec3(0.0, -0.3, 0.0) : this.getDeltaMovement();
        this.move(MoverType.SELF, motion);
        if (!this.isPlanted()) this.setDeltaMovement(motion.x, motion.y - GRAVITY, motion.z);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || source.getEntity() instanceof Staged
                || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL);
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSoundEvents.ENTITY_MUTANT_SKELETON_HURT_SOUND_EVENT.value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BONE_BLOCK_BREAK;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
