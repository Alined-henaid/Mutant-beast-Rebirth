package com.mutantrework.entity;

import net.minecraft.world.entity.Mob;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import com.mutantrework.zombie.ZombieCombat;
import com.mutantrework.coop.Boon;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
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
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Flecha de la ballesta mutante. Vuela recta y queda clavada un rato donde choca. */
public class HunterBolt extends Projectile implements Trailed {
    public enum Kind {
        HEAVY, LIGHT, EXPLOSIVE
    }

    private static final int MAX_AGE = 22;
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(HunterBolt.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(HunterBolt.class, EntityDataSerializers.BOOLEAN);

    /** Los paquetes de vuelo de Minecraft recortan la velocidad a 3.9 por eje: la real viaja aqui. */
    private static final EntityDataAccessor<Vector3f> MOTION = SynchedEntityData.defineId(HunterBolt.class, EntityDataSerializers.VECTOR3);

    /** De acero: las del esqueleto en la ultima etapa. */
    private static final EntityDataAccessor<Boolean> STEEL = SynchedEntityData.defineId(HunterBolt.class, EntityDataSerializers.BOOLEAN);

    /** Las que le trajo un mensajero. */
    private static final EntityDataAccessor<Boolean> NETHERITE = SynchedEntityData.defineId(HunterBolt.class, EntityDataSerializers.BOOLEAN);

    private float damage;
    private int stuckTicks;

    public HunterBolt(EntityType<? extends HunterBolt> type, Level level) {
        super(type, level);
    }

    public HunterBolt(Mob owner, Kind kind, Vec3 pos, Vec3 motion, float damage) {
        this(ModEntities.HUNTER_BOLT.get(), owner.level());
        this.setOwner(owner);
        this.setPos(pos);
        this.entityData.set(STEEL, Stage.isEnd(owner));
        motion = motion.scale(boost(owner));
        this.setDeltaMovement(motion);
        this.face(motion);
        this.entityData.set(MOTION, motion.toVector3f());
        this.entityData.set(KIND, (byte) kind.ordinal());
        this.damage = damage;
        if (Boon.ARROWS.in(owner)) {
            this.damage *= 1.25F;
            this.entityData.set(NETHERITE, true);
        }
    }

    public boolean isNetherite() {
        return this.entityData.get(NETHERITE);
    }

    /** Cuanto mas rapidas vuelan segun la etapa de quien las dispara. */
    public static double boost(Mob owner) {
        return Stage.isEnd(owner) ? 1.6 : 1.0;
    }

    public boolean isSteel() {
        return this.entityData.get(STEEL);
    }

    private void face(Vec3 motion) {
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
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

    // En vuelo el cliente la mueve solo: a esta velocidad, cada correccion del servidor seria un tiron de varios bloques

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (this.isStuck()) this.setPos(x, y, z);
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
        builder.define(STUCK, false);
        builder.define(STEEL, false);
        builder.define(NETHERITE, false);
        builder.define(MOTION, new Vector3f());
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
            case HEAVY -> 0.45F;
            case LIGHT -> 0.2F;
            case EXPLOSIVE -> 0.55F;
        };
    }

    @Override
    public int trailColor() {
        return this.kind() == Kind.EXPLOSIVE ? Vfx.LAVA : this.isNetherite() ? Vfx.PURPLE_FIRE : this.kind() == Kind.HEAVY ? Vfx.HUNTER : Vfx.SKELETON;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isStuck()) {
            if (!this.level().isClientSide() && --this.stuckTicks <= 0) this.discard();
            return;
        }
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof Mob mob) || this.tickCount > MAX_AGE) {
                this.discard();
                return;
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
                this.strike(level, mob, living, hit.getLocation());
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
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != this.getOwner() && SkeletonCombat.canHarm(target)
                && !(this.getOwner() instanceof MutantZombie && !ZombieCombat.canHarm(target));
    }

    private void strike(ServerLevel level, Mob mob, LivingEntity living, Vec3 pos) {
        if (this.kind() == Kind.EXPLOSIVE) {
            SkeletonCombat.blast(level, mob, this, living.getBoundingBox().getCenter(), 3.0, this.damage, Vfx.LAVA);
        } else {
            Vec3 way = SkeletonCombat.aim(Vec3.ZERO, this.getDeltaMovement(), mob);
            if (this.kind() == Kind.LIGHT) living.invulnerableTime = 0; // si no, solo contaria una de cada tres
            SkeletonCombat.hit(mob, this, living, this.damage, way.scale(this.kind() == Kind.LIGHT ? 0.12 : 0.5));
            this.playSound(SoundEvents.CROSSBOW_HIT, 1.2F, this.kind() == Kind.LIGHT ? 1.2F : 0.8F);
            if (this.kind() == Kind.HEAVY) Vfx.send(level, VfxType.FORGE, pos, 0.8F, Vfx.HUNTER, 1);
        }
        this.discard();
    }

    private void land(ServerLevel level, Mob mob, BlockHitResult hit) {
        if (this.kind() == Kind.EXPLOSIVE && mob instanceof MutantSkeleton skeleton) {
            SkeletonBrain.addTrap(skeleton, new SkeletonTrap(skeleton, SkeletonTrap.Kind.PROXIMITY, hit.getLocation(), hit.getDirection(), this.damage));
            this.discard();
            return;
        }
        this.setPos(hit.getLocation());
        this.setDeltaMovement(Vec3.ZERO);
        this.entityData.set(STUCK, true);
        this.stuckTicks = this.kind() == Kind.LIGHT ? 25 : 50;
        this.playSound(SoundEvents.CROSSBOW_HIT, 1.0F, this.kind() == Kind.LIGHT ? 1.3F : 0.7F);
        if (this.kind() == Kind.HEAVY) Vfx.send(level, VfxType.SMOKE_BURST, this.position(), 0.8F, Vfx.DUST, 1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
