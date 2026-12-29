package com.mutantrework.entity;

import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.ReworkConfig;
import com.mutantrework.coop.Boon;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Zombie que le lleva una mejora a otro mutante. Camina despacio y se le puede matar por el camino. */
public class Courier extends Zombie {
    /** Ticks que tarda en salir del suelo. */
    public static final int RISE_TICKS = 20;
    private static final int MAX_WALK = 700;
    /** Andando mas de esto, el esqueleto va a buscarlo con el arpon, aunque no lo vea. */
    private static final int LATE = 140;
    private static final EntityDataAccessor<Byte> CARGO = SynchedEntityData.defineId(Courier.class, EntityDataSerializers.BYTE);

    @Nullable
    private MutantZombie master;
    @Nullable
    private Mob receiver;
    /** Tick en que el arpon tiro de el por ultima vez. */
    private int draggedAt = -100;

    public Courier(EntityType<? extends Courier> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    public Courier(MutantZombie master, Mob receiver, Boon cargo, Vec3 pos) {
        this(ModEntities.COURIER.get(), master.level());
        this.master = master;
        this.receiver = receiver;
        this.entityData.set(CARGO, (byte) cargo.ordinal());
        Vec3 way = receiver.position().subtract(pos);
        float yaw = (float) (Math.atan2(-way.x, way.z) * 180.0 / Math.PI);
        this.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CARGO, (byte) Boon.PAULDRONS.ordinal());
    }

    public Boon cargo() {
        return Boon.byId(this.entityData.get(CARGO));
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    protected void customServerAiStep() {
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.master == null || !this.master.isAlive() || this.receiver == null || !this.receiver.isAlive()
                || this.tickCount > RISE_TICKS + MAX_WALK) {
            this.vanish(level);
            return;
        }
        if (this.tickCount <= RISE_TICKS) {
            if (this.tickCount % 3 == 1) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, this.blockPosition(), Block.getId(this.getBlockStateOn()));
            }
            return;
        }
        if (this.isHooked()) return;
        if (this.tickCount % 10 == 0 && this.tickCount > RISE_TICKS + LATE && ReworkConfig.HARPOON_FETCH.get()
                && this.receiver instanceof MutantSkeleton skeleton) {
            SkeletonBrain.fetch(skeleton, this);
        }
        this.getLookControl().setLookAt(this.receiver, 30.0F, 30.0F);
        if (this.distanceToSqr(this.receiver) < 3.2 * 3.2) this.deliver(level, this.receiver);
        else if (this.tickCount % 8 == 0) this.getNavigation().moveTo(this.receiver, 1.0);
    }

    public boolean isHooked() {
        return this.tickCount - this.draggedAt < 4;
    }

    /** El arpon lo lleva por el aire: {@code center} es donde va la punta. */
    void drag(Vec3 center) {
        this.draggedAt = this.tickCount;
        this.getNavigation().stop();
        this.resetFallDistance();
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(center.x, center.y - this.getBbHeight() * 0.5, center.z);
    }

    void deliver(ServerLevel level, Mob receiver) {
        Boon cargo = this.cargo();
        cargo.give(receiver);
        double height = cargo == Boon.KNEES || cargo == Boon.GREAVES ? 0.3 : 0.8;
        Vfx.send(level, VfxType.FORGE, receiver.position().add(0.0, receiver.getBbHeight() * height, 0.0), 1.8F, Vfx.PURPLE_FIRE, 1);
        receiver.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0F, 0.7F);
        receiver.playSound(SoundEvents.ANVIL_USE, 0.8F, 0.7F);
        this.vanish(level);
    }

    private void vanish(ServerLevel level) {
        Vfx.send(level, VfxType.SMOKE_BURST, this.position().add(0.0, 0.8, 0.0), 1.5F, Vfx.DUST, 1);
        this.discard();
    }

    /** Ya caduca solo: que no se pierda la pieza porque el jugador se aleje. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isBaby() {
        return false;
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
