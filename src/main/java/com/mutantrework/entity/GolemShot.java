package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.golem.GolemCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Todo lo que dispara el golem de nieve. Siempre estalla en area. */
public class GolemShot extends Projectile implements Trailed {
    public enum Kind {
        /** Bloque de hielo lanzado en parabola. */
        ICE(0.05, 100),
        /** Estaca de la ballesta. */
        STAKE(0.0, 40),
        /** Calabaza cohete: persigue. */
        ROCKET(0.0, 100),
        NET(0.03, 60);

        public final double gravity;
        final int maxAge;

        Kind(double gravity, int maxAge) {
            this.gravity = gravity;
            this.maxAge = maxAge;
        }
    }

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(GolemShot.class, EntityDataSerializers.BYTE);
    private static final double ROCKET_SPEED = 0.85;

    private float damage;
    @Nullable
    private LivingEntity prey;

    public GolemShot(EntityType<? extends GolemShot> type, Level level) {
        super(type, level);
    }

    public GolemShot(MutantSnowGolem owner, Kind kind, Vec3 pos, Vec3 motion, float damage, @Nullable LivingEntity prey) {
        this(ModEntities.GOLEM_SHOT.get(), owner.level());
        this.setOwner(owner);
        this.entityData.set(KIND, (byte) kind.ordinal());
        this.setPos(pos);
        this.setDeltaMovement(motion);
        this.damage = damage;
        this.prey = prey;
        this.face();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
    }

    public Kind kind() {
        return Kind.values()[this.entityData.get(KIND)];
    }

    private void face() {
        Vec3 motion = this.getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-4) return;
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    public void tick() {
        super.tick();
        Kind kind = this.kind();
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantSnowGolem mob) || mob.isRemoved()) {
                this.discard();
                return;
            }
            if (kind == Kind.ROCKET) this.home(mob);
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS || this.tickCount > kind.maxAge) {
                Vec3 at = hit.getType() == HitResult.Type.MISS ? this.position() : hit.getLocation();
                this.burst(level, mob, at, hit instanceof EntityHitResult entity ? entity.getEntity() : null);
                this.discard();
                return;
            }
        }
        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.position().add(motion));
        if (kind.gravity > 0.0) this.setDeltaMovement(motion.add(0.0, -kind.gravity, 0.0));
        this.face();
    }

    private void home(MutantSnowGolem mob) {
        if (this.tickCount < 6) return;
        if (this.prey == null || !this.prey.isAlive()) {
            if (this.tickCount % 5 != 0) return;
            List<LivingEntity> near = GolemCombat.around(mob, this.position(), 14.0, 10.0);
            this.prey = near.isEmpty() ? null : near.getFirst();
            if (this.prey == null) return;
        }
        Vec3 way = this.prey.getBoundingBox().getCenter().subtract(this.position());
        double distance = way.length();
        if (distance < 1.0E-2) return;
        // Vira mas segun pasa el tiempo: no se queda dando vueltas
        double turn = Math.min(0.7, 0.18 + this.tickCount * 0.008);
        Vec3 motion = this.getDeltaMovement().scale(1.0 - turn).add(way.scale(ROCKET_SPEED * turn / distance));
        double speed = motion.length();
        this.setDeltaMovement(speed < 1.0E-2 ? way.scale(ROCKET_SPEED / distance) : motion.scale(ROCKET_SPEED / speed));
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return this.getOwner() instanceof MutantSnowGolem mob && GolemCombat.canHarm(mob, target);
    }

    private void burst(ServerLevel level, MutantSnowGolem mob, Vec3 at, @Nullable Entity direct) {
        // Un poco hacia atras: pegado a la pared, la linea hasta los mobs empezaria dentro del bloque
        Vec3 motion = this.getDeltaMovement();
        Vec3 center = motion.lengthSqr() > 1.0E-4 ? at.subtract(motion.normalize().scale(0.3)) : at;
        switch (this.kind()) {
            case ICE -> {
                for (LivingEntity entity : GolemCombat.area(mob, this, center.subtract(0.0, 0.6, 0.0), 3.0, this.damage, 0.45, 0.25)) GolemCombat.chill(entity, 40, 0);
                Vfx.send(level, VfxType.ICE_SHATTER, center, 1.6F, Vfx.ICE, 14);
                this.playSound(SoundEvents.GLASS_BREAK, 1.6F, 0.8F);
            }
            case STAKE -> {
                for (LivingEntity entity : GolemCombat.area(mob, this, center.subtract(0.0, 0.6, 0.0), 1.4, this.damage, 0.1, 0.0)) GolemCombat.wear(entity);
                Vfx.send(level, VfxType.ICE_SHATTER, center, 0.6F, Vfx.HUNTER, 8);
                this.playSound(SoundEvents.GLASS_HIT, 1.0F, 1.5F);
            }
            case ROCKET -> {
                GolemCombat.area(mob, this, center.subtract(0.0, 0.6, 0.0), 3.2, this.damage, 0.5, 0.3);
                Vfx.send(level, VfxType.BLAST, center, 1.6F, Vfx.LAVA, 14);
                this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.3F);
            }
            case NET -> {
                int left = 4;
                for (LivingEntity entity : GolemCombat.around(mob, center, 3.0, 3.0)) {
                    if (left-- == 0) break;
                    FrostHold.grab(mob, entity, FrostHold.Kind.NET, ReworkConfig.GOLEM_NET.damage(1.0), 80);
                }
                Vfx.send(level, VfxType.ICE_SHATTER, center, 1.0F, Vfx.HUNTER, 10);
                this.playSound(SoundEvents.LEASH_KNOT_PLACE, 1.6F, 0.6F);
            }
        }
    }

    @Override
    public float trailWidth() {
        return switch (this.kind()) {
            case ICE -> 0.7F;
            case STAKE -> 0.22F;
            case ROCKET -> 0.5F;
            case NET -> 0.4F;
        };
    }

    @Override
    public int trailColor() {
        return this.kind() == Kind.ROCKET ? Vfx.LAVA : Vfx.ICE;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
