package com.mutantrework.entity;

import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.HuntPack;
import com.mutantrework.pig.RiderRole;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Esqueleto que monta un cerdo arana. Atado a la silla comparte su vida: lo que recibe lo recibe el cerdo. */
public class PigHunter extends Monster {
    private static final EntityDataAccessor<Byte> ROLE =
            SynchedEntityData.defineId(PigHunter.class, EntityDataSerializers.BYTE);
    /** Momento del mundo en que su baliza dispara la bengala. 0 si no lleva. */
    private static final EntityDataAccessor<Integer> BEACON =
            SynchedEntityData.defineId(PigHunter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STEEL =
            SynchedEntityData.defineId(PigHunter.class, EntityDataSerializers.BOOLEAN);
    public static final int BACK_TICKS = 400;

    @Nullable
    private UUID pack;
    /** Cerdo del que salto y al que vuelve. */
    @Nullable
    private SpiderPig leaping;
    private boolean fleeing;

    public PigHunter(EntityType<? extends PigHunter> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public PigHunter(SpiderPig pig, RiderRole role) {
        this(ModEntities.PIG_HUNTER.get(), pig.level());
        this.entityData.set(ROLE, (byte) role.ordinal());
        if (ReworkedPig.of(pig).mutantrework$has(ReworkedPig.STEEL)) {
            this.entityData.set(STEEL, true);
            PigCombat.hasten(this);
        }
        this.moveTo(pig.getX(), pig.getY() + 1.0, pig.getZ(), pig.getYRot(), 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, (byte) RiderRole.SHOOTER.ordinal());
        builder.define(BEACON, 0);
        builder.define(STEEL, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Role", (byte) this.role().ordinal());
        if (this.pack != null) tag.putUUID("Pack", this.pack);
        tag.putBoolean("Fleeing", this.fleeing);
        tag.putBoolean("Steel", this.isSteel());
        if (this.hasBeacon()) tag.putInt("Beacon", Math.round(this.beaconLeft(0.0F)));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(ROLE, tag.getByte("Role"));
        this.pack = tag.hasUUID("Pack") ? tag.getUUID("Pack") : null;
        this.fleeing = tag.getBoolean("Fleeing");
        this.entityData.set(STEEL, tag.getBoolean("Steel"));
        if (tag.contains("Beacon")) this.lightBeacon(tag.getInt("Beacon"));
    }

    public RiderRole role() {
        return RiderRole.byId(this.entityData.get(ROLE));
    }

    /** Nacio en la etapa End. */
    public boolean isSteel() {
        return this.entityData.get(STEEL);
    }

    /** El cerdo al que va atado, o nulo si va a pie. */
    public SpiderPig pig() {
        return this.getVehicle() instanceof SpiderPig pig ? pig : null;
    }

    public void setPack(@Nullable UUID pack) {
        this.pack = pack;
    }

    // --- Baliza en la espalda ---

    private void lightBeacon(int ticks) {
        this.entityData.set(BEACON, Math.max(1, (int) this.level().getGameTime() + ticks));
    }

    public boolean hasBeacon() {
        return this.entityData.get(BEACON) != 0;
    }

    /** Ticks hasta la bengala. */
    public float beaconLeft(float partialTick) {
        return Math.max(0.0F, this.entityData.get(BEACON) - (int) this.level().getGameTime() - partialTick);
    }

    // --- Relevo ---

    /** Salta de la silla. Desde aqui lo mueve el ataque con {@link #glide}. */
    public void leapFrom(SpiderPig pig) {
        Vec3 at = this.position();
        this.leaping = pig;
        this.stopRiding();
        this.setPos(at);
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public void glide(Vec3 pos, Vec3 lookAt) {
        this.setPos(pos);
        this.setDeltaMovement(Vec3.ZERO);
        this.fallDistance = 0.0F;
        Vec3 way = lookAt.subtract(pos);
        if (way.horizontalDistanceSqr() < 1.0E-2) return;
        this.setYRot((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG));
        this.yBodyRot = this.getYRot();
        this.setYHeadRot(this.getYRot());
    }

    public void returnTo(SpiderPig pig) {
        if (this.leaping == null) return;
        this.leaping = null;
        this.setNoGravity(false);
        this.noPhysics = false;
        if (this.isAlive() && pig.isAlive()) this.startRiding(pig, true);
    }

    // --- Arrancado de la silla ---

    /** Sale volando con la vida que le quedaba al cerdo, enciende su baliza y huye. */
    public void tearOff(ServerLevel level, SpiderPig pig, Vec3 motion) {
        this.leaping = null;
        this.stopRiding();
        this.setNoGravity(false);
        this.noPhysics = false;
        this.setHealth(Mth.clamp(pig.getHealth(), 1.0F, this.getMaxHealth()));
        this.setDeltaMovement(motion);
        this.hasImpulse = true;
        this.fallDistance = -10.0F;
        this.fleeing = true;
        this.lightBeacon(BACK_TICKS);
        Vfx.send(level, VfxType.TRAIL, this.position(), Vec3.ZERO, 0.5F, 0xF2F4F6, 1, this);
    }

    private void flee(ServerLevel level) {
        this.setTarget(null);
        if (this.hasBeacon()) {
            int left = (int) this.beaconLeft(0.0F);
            if (left % (left < 100 ? 6 : 20) == 0) this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 1.2F, left < 100 ? 1.8F : 1.2F);
            if (left <= 0) {
                this.entityData.set(BEACON, 0);
                level.addFreshEntity(new Flare(level, this.position().add(0.0, 2.0, 0.0), this.pack, false));
                this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 3.0F, 0.7F);
            }
        }
        if (!this.onGround() || this.tickCount % 10 != 0) return;
        Player near = level.getNearestPlayer(this, 40.0);
        if (near == null && !this.getNavigation().isDone()) return;
        Vec3 way = near == null ? Vec3.directionFromRotation(0.0F, this.random.nextFloat() * 360.0F)
                : ZombieCombat.flat(near.position(), this.position(), this);
        // Un poco en zigzag, y si no hay camino prueba hacia otro lado
        for (int i = 0; i < 3; i++) {
            float turn = (this.random.nextFloat() - 0.5F) * (0.8F + i * 1.2F);
            Vec3 to = this.position().add(way.yRot(turn).scale(10.0));
            double ground = ZombieCombat.ground(level, to.x, to.y, to.z, 4, 6);
            if (!Double.isNaN(ground) && this.getNavigation().moveTo(to.x, ground, to.z, 1.15)) return;
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(this.level() instanceof ServerLevel level) || !this.hasBeacon()) return;
        this.entityData.set(BEACON, 0);
        Vfx.send(level, VfxType.BEACON_CUT, this.position().add(0.0, 1.6, 0.0), 0.12F, Vfx.REDSTONE, 14);
        this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.8F);
    }

    @Override
    protected void customServerAiStep() {
        if (this.leaping != null) {
            if (this.leaping.isRemoved()) this.returnTo(this.leaping);
            return;
        }
        SpiderPig pig = this.pig();
        if (pig == null) {
            if (this.pack != null) HuntPack.of(this.pack).seen(this);
            if (this.level() instanceof ServerLevel level) this.flee(level);
            return;
        }
        LivingEntity target = pig == null ? null : pig.getTarget();
        this.setTarget(target);
        if (target != null) this.getLookControl().setLookAt(target, 30.0F, 60.0F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        SpiderPig pig = this.leaping != null ? this.leaping : this.pig();
        if (pig == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        // Entre paredes solo cuenta la caja del cerdo
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) return false;
        boolean hurt = pig.hurt(source, amount);
        if (hurt) {
            this.hurtTime = this.hurtDuration = 10;
            this.level().broadcastDamageEvent(this, source);
        }
        return hurt;
    }

    /** El cerdo murio con el encima. */
    public void dieWithPig(DamageSource source) {
        this.leaping = null;
        this.noPhysics = false;
        this.setNoGravity(false);
        this.stopRiding();
        this.setHealth(0.0F);
        this.die(source);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return super.isAlliedTo(other) || other instanceof PigHunter || other == this.getVehicle();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return this.getVehicle() == null && this.leaping == null && !this.hasBeacon();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }
}
