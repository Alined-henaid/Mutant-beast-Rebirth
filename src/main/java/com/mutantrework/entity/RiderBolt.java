package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.pig.HuntPack;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import org.joml.Vector3f;

/** Virotes de los jinetes y escupitajo del cerdo. Su dueno es el cerdo. */
public class RiderBolt extends Projectile implements Trailed {
    public enum Kind {
        MARKER, RAIN, HEAVY, EXPLOSIVE, BOUNCE, SPIT
    }

    public static final double SPIT_GRAVITY = 0.05;
    private static final int MAX_AGE = 50;
    private static final int FUSE = 40;
    private static final int BOUNCES = 3;
    private static final double BLAST = 3.0;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(RiderBolt.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(RiderBolt.class, EntityDataSerializers.BOOLEAN);
    /** Velocidad real: los paquetes de Minecraft la recortan. Cambia en cada rebote. */
    private static final EntityDataAccessor<Vector3f> MOTION = SynchedEntityData.defineId(RiderBolt.class, EntityDataSerializers.VECTOR3);

    private float damage;
    private int stuckTicks;
    private int bounces;

    public RiderBolt(EntityType<? extends RiderBolt> type, Level level) {
        super(type, level);
    }

    public RiderBolt(SpiderPig mob, Kind kind, Vec3 from, Vec3 motion, float damage) {
        this(ModEntities.RIDER_BOLT.get(), mob.level());
        this.setOwner(mob);
        this.setPos(from);
        this.entityData.set(KIND, (byte) kind.ordinal());
        this.damage = damage;
        // La lluvia ya cae calculada y el escupitajo es del cerdo
        boolean fast = kind != Kind.RAIN && kind != Kind.SPIT && ReworkedPig.of(mob).mutantrework$has(ReworkedPig.STEEL);
        this.launch(fast ? motion.scale(1.4) : motion);
    }

    private void launch(Vec3 motion) {
        this.setDeltaMovement(motion);
        this.face(motion);
        this.entityData.set(MOTION, motion.toVector3f());
    }

    private void face(Vec3 motion) {
        if (motion.lengthSqr() < 1.0E-4) return;
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
        builder.define(STUCK, false);
        builder.define(MOTION, new Vector3f());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!this.level().isClientSide() || !MOTION.equals(key)) return;
        Vec3 motion = new Vec3(this.entityData.get(MOTION));
        if (motion.lengthSqr() < 1.0E-4) return;
        this.setDeltaMovement(motion);
        this.face(motion);
    }

    // En vuelo el cliente lo mueve solo

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (this.isStuck()) this.setPos(x, y, z);
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    public Kind kind() {
        return Kind.values()[this.entityData.get(KIND)];
    }

    public boolean isStuck() {
        return this.entityData.get(STUCK);
    }

    @Override
    public float trailWidth() {
        return switch (this.kind()) {
            case MARKER -> 0.3F;
            case RAIN -> 0.16F;
            case HEAVY -> 0.5F;
            case EXPLOSIVE -> 0.28F;
            case BOUNCE -> 0.26F;
            case SPIT -> 0.4F;
        };
    }

    @Override
    public int trailColor() {
        return switch (this.kind()) {
            case MARKER, EXPLOSIVE -> PigCombat.ORANGE;
            case SPIT -> PigCombat.VENOM;
            default -> 0xF2F4F6;
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isStuck()) {
            if (this.level() instanceof ServerLevel level && --this.stuckTicks <= 0) this.expire(level);
            return;
        }
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof SpiderPig mob) || this.tickCount > MAX_AGE) {
                this.discard();
                return;
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
                this.strike(level, mob, living);
                return;
            }
            if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
                this.land(level, mob, blockHit);
                return;
            }
        }
        Vec3 next = this.position().add(this.getDeltaMovement());
        if (this.level().isClientSide()) {
            BlockHitResult wall = this.level().clip(new ClipContext(this.position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (wall.getType() == HitResult.Type.BLOCK) {
                next = wall.getLocation();
                this.setDeltaMovement(Vec3.ZERO);
            }
        }
        this.setPos(next);
        if (this.kind() == Kind.SPIT && this.getDeltaMovement().lengthSqr() > 1.0E-4) {
            this.setDeltaMovement(this.getDeltaMovement().subtract(0.0, SPIT_GRAVITY, 0.0));
            this.face(this.getDeltaMovement());
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != this.getOwner() && PigCombat.canHarm(this.getOwner(), target);
    }

    private void strike(ServerLevel level, SpiderPig mob, LivingEntity living) {
        Vec3 way = this.getDeltaMovement();
        Vec3 push = way.lengthSqr() < 1.0E-4 ? Vec3.ZERO : way.normalize().scale(this.kind() == Kind.HEAVY ? 0.9 : 0.25);
        switch (this.kind()) {
            case MARKER -> {
                PigCombat.hit(mob, this, living, this.damage, push);
                PigCombat.wound(living);
                int ticks = Math.max(40, ReworkConfig.PIG_WOUND_TICKS.get());
                living.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
                Vfx.send(level, VfxType.HUNT_MARK, living.position(), Vec3.ZERO, 0.8F, PigCombat.ORANGE, ticks, living);
                if (ReworkedPig.of(mob).mutantrework$pack() != null) HuntPack.of(ReworkedPig.of(mob).mutantrework$pack()).rush(ticks);
            }
            case EXPLOSIVE -> {
                // Cae a sus pies y espera la mecha
                this.stick(level, PigCombat.floor(this, living.position().add(0.0, 0.2, 0.0)));
                return;
            }
            case SPIT -> {
                if (PigCombat.hit(mob, this, living, this.damage, push)) PigCombat.wound(living);
                this.puddle(level, mob, PigCombat.floor(this, living.position().add(0.0, 0.2, 0.0)));
            }
            default -> {
                if (this.kind() == Kind.RAIN) living.invulnerableTime = 0;
                PigCombat.hit(mob, this, living, this.damage, push);
                if (this.kind() == Kind.HEAVY) Vfx.send(level, VfxType.CLASH, living.getBoundingBox().getCenter(), 1.3F, 0xF2F4F6, 7);
            }
        }
        this.playSound(this.kind() == Kind.SPIT ? SoundEvents.SLIME_ATTACK : SoundEvents.CROSSBOW_HIT, 1.2F, 0.9F);
        this.discard();
    }

    private void land(ServerLevel level, SpiderPig mob, BlockHitResult hit) {
        Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        if (this.kind() == Kind.SPIT) {
            this.puddle(level, mob, PigCombat.floor(this, hit.getLocation().add(normal.scale(0.2))));
            this.playSound(SoundEvents.SLIME_SQUISH, 1.4F, 0.7F);
            this.discard();
            return;
        }
        if (this.kind() == Kind.BOUNCE && this.bounces < BOUNCES) {
            this.bounces++;
            this.tickCount = 0;
            Vec3 in = this.getDeltaMovement();
            Vec3 out = in.subtract(normal.scale(2.0 * in.dot(normal)));
            this.setPos(hit.getLocation().add(normal.scale(0.15)));
            this.launch(out);
            Vfx.send(level, VfxType.BOUNCE, this.position(), out.normalize().scale(3.0), 0.12F, 0xF2F4F6, 8, null);
            this.playSound(SoundEvents.ANVIL_LAND, 0.4F, 1.9F);
            return;
        }
        this.stick(level, hit.getLocation());
    }

    private void stick(ServerLevel level, Vec3 pos) {
        this.setPos(pos);
        this.setDeltaMovement(Vec3.ZERO);
        this.entityData.set(STUCK, true);
        this.stuckTicks = this.kind() == Kind.EXPLOSIVE ? FUSE : 40;
        this.playSound(SoundEvents.CROSSBOW_HIT, 1.0F, 0.8F);
        if (this.kind() == Kind.EXPLOSIVE) {
            Vfx.send(level, VfxType.MARK, PigCombat.floor(this, pos), Vec3.ZERO, (float) BLAST, Vfx.DANGER, FUSE, this);
            this.playSound(SoundEvents.TNT_PRIMED, 1.0F, 1.3F);
        } else if (this.kind() == Kind.HEAVY) {
            Vfx.send(level, VfxType.SMOKE_BURST, pos, 0.8F, Vfx.DUST, 1);
        }
    }

    private void expire(ServerLevel level) {
        if (this.kind() == Kind.EXPLOSIVE && this.getOwner() instanceof SpiderPig mob) {
            PigCombat.blast(level, mob, this, this.position().add(0.0, 0.2, 0.0), BLAST, this.damage);
        }
        this.discard();
    }

    private void puddle(ServerLevel level, SpiderPig mob, Vec3 pos) {
        level.addFreshEntity(new VenomPool(mob, pos));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
