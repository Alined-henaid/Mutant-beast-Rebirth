package com.mutantrework.entity;

import com.mutantrework.MutantRework;
import com.mutantrework.golem.GolemCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Sujeta a un mob para el golem de nieve. Mientras dura, el mob ni se mueve ni pega. */
public class FrostHold extends Entity {
    public enum Kind {
        NET, FROZEN, KINESIS, CHAINS
    }

    private static final ResourceLocation MODIFIER = MutantRework.id("frost_hold");
    private static final double LIFT = 1.6;
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(FrostHold.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(FrostHold.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(FrostHold.class, EntityDataSerializers.INT);

    @Nullable
    private MutantSnowGolem mob;
    @Nullable
    private LivingEntity held;
    private Vec3 pin = Vec3.ZERO;
    private double lift;
    private float damage;

    public FrostHold(EntityType<? extends FrostHold> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    /** @return si lo sujeto; a quien ya lo esta no se le suma otro */
    public static boolean grab(MutantSnowGolem mob, LivingEntity victim, Kind kind, float damage, int duration) {
        if (isHeld(victim) || !victim.isAlive() || !GolemCombat.canHarm(mob, victim)) return false;
        boolean boss = GolemCombat.isBoss(victim);
        victim.stopRiding();
        FrostHold hold = new FrostHold(ModEntities.FROST_HOLD.get(), mob.level());
        hold.mob = mob;
        hold.held = victim;
        hold.pin = victim.position();
        hold.damage = damage;
        if (kind == Kind.KINESIS && !boss && victim.level().noCollision(victim, victim.getBoundingBox().expandTowards(0.0, LIFT, 0.0))) hold.lift = LIFT;
        hold.entityData.set(KIND, (byte) kind.ordinal());
        hold.entityData.set(VICTIM, victim.getId());
        hold.entityData.set(DURATION, boss ? duration / 2 : duration);
        hold.setPos(hold.pin);
        Grip.set(victim, MODIFIER, true);
        mob.level().addFreshEntity(hold);
        return true;
    }

    public static boolean isHeld(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity living)) return false;
        AttributeInstance speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(MODIFIER);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
        builder.define(VICTIM, -1);
        builder.define(DURATION, 60);
    }

    public Kind kind() {
        return Kind.values()[this.entityData.get(KIND)];
    }

    @Nullable
    public Entity victim() {
        return this.level().getEntity(this.entityData.get(VICTIM));
    }

    public float progress(float partialTick) {
        return Mth.clamp((this.tickCount + partialTick) / this.entityData.get(DURATION), 0.0F, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        LivingEntity held = this.held;
        MutantSnowGolem mob = this.mob;
        if (held == null || mob == null || !held.isAlive() || held.isRemoved() || held.level() != level || mob.isRemoved()
                || held.position().distanceToSqr(this.pin) > 16.0) {
            this.discard();
            return;
        }
        Kind kind = this.kind();
        double up = this.lift * Math.min(1.0, this.tickCount / 10.0);
        Grip.pin(held, this.pin.add(0.0, up, 0.0));
        if (this.tickCount % 20 == 10 && this.damage > 0.0F && kind != Kind.FROZEN) {
            GolemCombat.hit(mob, null, held, this.damage, Vec3.ZERO);
            GolemCombat.chill(held, 30, 0);
        }
        if (this.tickCount < this.entityData.get(DURATION)) return;
        this.release();
        if (kind == Kind.FROZEN && this.damage > 0.0F) {
            GolemCombat.hit(mob, null, held, this.damage, Vec3.ZERO);
        } else if (kind == Kind.KINESIS) {
            // Lo estampa contra el suelo: dana a los que tenga debajo
            held.setPos(this.pin);
            GolemCombat.area(mob, null, this.pin, 3.0, this.damage * 1.5F, 0.35, 0.2);
            Vfx.slam(level, this.pin, 0.0, 0.0, 2.2F, Vfx.ICE);
        }
        this.discard();
    }

    private void release() {
        if (this.held != null) Grip.set(this.held, MODIFIER, false);
        this.held = null;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.isRemoved() && this.level() instanceof ServerLevel level) {
            this.release();
            Vfx.send(level, VfxType.ICE_SHATTER, this.position().add(0.0, 0.9, 0.0), 0.9F, Vfx.ICE, 10);
            this.playSound(SoundEvents.GLASS_BREAK, 1.0F, 1.3F);
        }
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
