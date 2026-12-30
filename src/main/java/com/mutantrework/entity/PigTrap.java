package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.pig.PigBrain;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** Cepo de hueso, o hilo que suelta un tronco. El tronco cruza hacia donde mira la entidad. */
public class PigTrap extends Entity {
    /** Medio largo del hilo. */
    public static final double THREAD = 3.0;
    public static final double THREAD_HEIGHT = 0.35;
    /** Del pivote al tronco. */
    public static final double ROPE = 6.0;
    /** Ticks de crujido antes de que baje, y los que tarda en cruzar. */
    public static final int CREAK = 10;
    public static final int SWING = 18;
    private static final float ANGLE = 1.25F;
    private static final int LIFE = 600;
    private static final int ARM_TICKS = 12;

    private static final EntityDataAccessor<Boolean> LOG = SynchedEntityData.defineId(PigTrap.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPRUNG = SynchedEntityData.defineId(PigTrap.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private SpiderPig owner;
    private final Set<Entity> hurt = new HashSet<>();
    /** Ticks desde que salto. */
    public int sprung;

    public PigTrap(EntityType<? extends PigTrap> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    private PigTrap(SpiderPig mob, Vec3 spot, boolean log) {
        this(ModEntities.PIG_TRAP.get(), mob.level());
        this.owner = mob;
        this.entityData.set(LOG, log);
        this.setPos(spot);
    }

    public static void jaw(ServerLevel level, SpiderPig mob, Vec3 spot) {
        PigTrap trap = new PigTrap(mob, spot, false);
        trap.setYRot(mob.getRandom().nextFloat() * 360.0F);
        level.addFreshEntity(trap);
        PigBrain brain = ReworkedPig.of(mob).mutantrework$brain();
        if (brain != null) brain.addTrap(trap);
        Vfx.send(level, VfxType.SMOKE_BURST, spot, 0.5F, Vfx.DUST, 1);
        trap.playSound(SoundEvents.BONE_BLOCK_PLACE, 1.0F, 0.8F);
    }

    /** @param way horizontal y unitaria: por donde cruza el tronco */
    public static PigTrap log(SpiderPig mob, Vec3 spot, Vec3 way) {
        PigTrap trap = new PigTrap(mob, spot, true);
        trap.setYRot((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG));
        return trap;
    }

    public boolean isLog() {
        return this.entityData.get(LOG);
    }

    public boolean isSprung() {
        return this.entityData.get(SPRUNG);
    }

    public Vec3 way() {
        return Vec3.directionFromRotation(0.0F, this.getYRot());
    }

    /** Angulo de la cuerda: negativo antes de pasar por abajo. */
    public static float angle(float swing) {
        float t = Mth.clamp((swing - CREAK) / SWING, 0.0F, 1.0F);
        return -ANGLE * Mth.cos(t * Mth.PI);
    }

    /** Centro del tronco respecto a la entidad. */
    public static Vec3 logAt(Vec3 way, float angle) {
        return way.scale(Mth.sin(angle) * ROPE).add(0.0, 0.8 + ROPE - Mth.cos(angle) * ROPE, 0.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isSprung()) this.sprung++;
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.owner == null || this.tickCount > LIFE || this.owner.isRemoved() && !this.isSprung()) {
            this.discard();
            return;
        }
        if (!this.isSprung()) {
            if (this.tickCount > ARM_TICKS && this.tickCount % 2 == 0) this.watch(level);
        } else if (this.isLog()) {
            if (this.sprung > CREAK + SWING + 6) this.discard();
            else if (this.sprung > CREAK && this.sprung <= CREAK + SWING) this.swing();
        } else if (this.sprung > 30) {
            this.discard();
        }
    }

    private void watch(ServerLevel level) {
        Vec3 side = new Vec3(-this.way().z, 0.0, this.way().x).scale(THREAD);
        Vec3 from = this.position().add(side).add(0.0, THREAD_HEIGHT, 0.0);
        Vec3 to = this.position().subtract(side).add(0.0, THREAD_HEIGHT, 0.0);
        AABB zone = this.isLog() ? new AABB(from, to).inflate(0.3) : this.getBoundingBox().inflate(0.1, 0.2, 0.1);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, zone, other -> PigCombat.canHarm(this.owner, other))) {
            AABB box = living.getBoundingBox();
            if (this.isLog() && !box.contains(from) && box.clip(from, to).isEmpty()) continue;
            this.spring(level, living);
            return;
        }
    }

    private void spring(ServerLevel level, LivingEntity living) {
        this.entityData.set(SPRUNG, true);
        if (this.isLog()) {
            Vec3 way = this.way();
            Vfx.send(level, VfxType.LINE, this.position().subtract(way.scale(5.0)), way.scale(10.0), 1.1F, Vfx.DANGER, CREAK + SWING / 2, null);
            Vfx.send(level, VfxType.SILK_CUT, this.position().add(0.0, THREAD_HEIGHT, 0.0), new Vec3(-way.z, 0.0, way.x).scale(THREAD * 2.0), 1.0F, 0xF4F4F0, 12, null);
            this.playSound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 1.8F, 0.5F);
            this.playSound(SoundEvents.LEASH_KNOT_BREAK, 1.6F, 0.6F);
            return;
        }
        PigCombat.hit(this.owner, this, living, ReworkConfig.PIG_TRAP.damage(1.0), Vec3.ZERO);
        PigCombat.wound(living);
        Vec3 at = this.position().add(0.0, 0.35, 0.0);
        Vfx.send(level, VfxType.CLASH, at, 0.9F, 0xFFFFFF, 6);
        Vfx.send(level, VfxType.CHIPS, at, 0.5F, Vfx.SKELETON, 12);
        this.playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.4F, 1.2F);
    }

    private void swing() {
        Vec3 way = this.way();
        Vec3 at = this.position().add(logAt(way, angle(this.sprung)));
        Vec3 side = new Vec3(Math.abs(way.z) * 1.3 + 0.6, 0.7, Math.abs(way.x) * 1.3 + 0.6);
        if (this.sprung == CREAK + SWING / 2) this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, 0.5F);
        for (LivingEntity living : this.level().getEntitiesOfClass(LivingEntity.class, new AABB(at.subtract(side), at.add(side)).inflate(0.3), other -> PigCombat.canHarm(this.owner, other))) {
            if (!this.hurt.add(living)) continue;
            PigCombat.hit(this.owner, this, living, ReworkConfig.PIG_LOG.damage(1.0), way.scale(1.5).add(0.0, 0.45, 0.0));
            this.playSound(SoundEvents.WOOD_BREAK, 2.0F, 0.6F);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.isLog() ? this.getBoundingBox().inflate(ROPE + 1.5) : super.getBoundingBoxForCulling();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LOG, false);
        builder.define(SPRUNG, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
