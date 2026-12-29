package com.mutantrework.entity;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Mano del zombie mutante cerrada sobre un jugador. No se dibuja: lo mueve el ataque con {@link #carry}. */
public class ZombieGrip extends Entity implements Struggle {
    /** Si el ataque deja de moverla, suelta sola. */
    private static final int FORGOTTEN = 5;
    private static final ResourceLocation MODIFIER = MutantRework.id("zombie_grip");
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(ZombieGrip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PRESSES = SynchedEntityData.defineId(ZombieGrip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED = SynchedEntityData.defineId(ZombieGrip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(ZombieGrip.class, EntityDataSerializers.INT);
    /** Se acabo el tiempo: ya no se puede soltar. */
    private static final EntityDataAccessor<Boolean> SEALED = SynchedEntityData.defineId(ZombieGrip.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private LivingEntity held;
    private int carriedAt;
    private int lastKey = -1;
    private int lastPress;
    private boolean escaped;

    public ZombieGrip(EntityType<? extends ZombieGrip> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ZombieGrip(MutantZombie owner, LivingEntity victim) {
        this(ModEntities.ZOMBIE_GRIP.get(), owner.level());
        victim.stopRiding();
        this.held = victim;
        this.entityData.set(VICTIM, victim.getId());
        this.entityData.set(NEEDED, ReworkConfig.ZOMBIE_GRAB_PRESSES.get());
        this.entityData.set(DURATION, ReworkConfig.ZOMBIE_GRAB_TICKS.get());
        this.setPos(victim.position());
        Grip.set(victim, MODIFIER, true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(VICTIM, -1);
        builder.define(PRESSES, 0);
        builder.define(NEEDED, 12);
        builder.define(DURATION, 70);
        builder.define(SEALED, false);
    }

    /** Lleva a la victima hasta {@code pos}. Si una pared lo impide, se queda donde esta. */
    public void carry(Vec3 pos) {
        this.carriedAt = this.tickCount;
        if (this.held == null) return;
        Vec3 move = pos.subtract(this.held.position());
        if (this.held.level().noCollision(this.held, this.held.getBoundingBox().move(move).deflate(0.05))) this.setPos(pos);
        Grip.pin(this.held, this.position());
    }

    /** La victima sigue ahi y se la puede danar. */
    public boolean isHolding() {
        return !this.isRemoved() && this.held != null && this.held.isAlive() && !this.held.isRemoved()
                && this.held.level() == this.level() && this.held.distanceToSqr(this) < 36.0;
    }

    public boolean hasEscaped() {
        return this.escaped;
    }

    public boolean isOver() {
        return this.tickCount > this.entityData.get(DURATION);
    }

    public void seal() {
        this.entityData.set(SEALED, true);
    }

    @Override
    public boolean holds(Entity entity) {
        return this.entityData.get(VICTIM) == entity.getId() && !this.entityData.get(SEALED);
    }

    @Override
    public void struggle(int key) {
        if (key == this.lastKey || this.tickCount == this.lastPress || this.entityData.get(SEALED)) return;
        this.lastKey = key;
        this.lastPress = this.tickCount;
        int presses = this.entityData.get(PRESSES) + 1;
        this.entityData.set(PRESSES, presses);
        this.playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.5F, 0.8F + 0.8F * this.progress());
        if (presses < this.entityData.get(NEEDED)) return;
        this.escaped = true;
        this.discard();
    }

    @Override
    public float progress() {
        return (float) this.entityData.get(PRESSES) / this.entityData.get(NEEDED);
    }

    @Override
    public float timeLeft(float partialTick) {
        return Math.max(0.0F, 1.0F - (this.tickCount + partialTick) / this.entityData.get(DURATION));
    }

    @Override
    public int color() {
        return Vfx.ZOMBIE;
    }

    @Override
    public void tick() {
        super.tick();
        // Al morir el zombie sus ataques ya no reciben ticks
        if (!this.level().isClientSide() && this.tickCount - this.carriedAt > FORGOTTEN) this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.held != null && !this.isRemoved()) Grip.set(this.held, MODIFIER, false);
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
