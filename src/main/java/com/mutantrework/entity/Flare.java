package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.pig.HuntPack;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.skeleton.MasterArrival;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Bengala: sube, estalla y cae despacio. El esqueleto mutante la atrapa si aun no vino a esta pelea. */
public class Flare extends Entity implements Trailed {
    public enum State {
        RISING, FALLING, CAUGHT, GROUND
    }

    private static final double HEIGHT = 40.0;
    private static final double RISE = 1.7;
    private static final double FALL = 0.3;
    private static final int BURN = 50;
    /** Si nadie la apaga a tiempo, se apaga sola. */
    private static final int HELD = 60;

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Flare.class, EntityDataSerializers.BYTE);

    @Nullable
    private UUID pack;
    /** De una baliza puesta a mano: el esqueleto viene tambien ante quien esta en creativo. */
    private boolean placed;
    private double top;
    private int stateTicks;
    private boolean ignored;

    public Flare(EntityType<? extends Flare> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public Flare(ServerLevel level, Vec3 pos, @Nullable UUID pack, boolean placed) {
        this(ModEntities.FLARE.get(), level);
        this.setPos(pos);
        this.pack = pack;
        this.placed = placed;
        this.top = pos.y + HEIGHT;
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
        this.stateTicks = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        this.stateTicks++;
        switch (this.state()) {
            case RISING -> {
                Vec3 next = this.position().add(0.0, RISE, 0.0);
                boolean roof = level.clip(new ClipContext(this.position(), next.add(0.0, 0.5, 0.0), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
                if (!roof) this.setPos(next);
                if (!roof && this.getY() < this.top) return;
                Vfx.send(level, VfxType.FLARE_BURST, this.position(), 3.0F, Vfx.REDSTONE, 14);
                this.playSound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 8.0F, 0.6F);
                this.setState(State.FALLING);
            }
            case FALLING -> this.fall(level);
            case CAUGHT -> {
                if (this.stateTicks > HELD) this.snuff();
            }
            case GROUND -> {
                if (this.stateTicks > BURN) this.snuff();
            }
        }
    }

    private void fall(ServerLevel level) {
        double ground = ZombieCombat.ground(level, this.getX(), this.getY(), this.getZ(), 0, 8);
        double left = Double.isNaN(ground) ? 99.0 : this.getY() - ground;
        if (left <= 0.3) {
            this.setPos(this.getX(), ground + 0.05, this.getZ());
            this.setState(State.GROUND);
            return;
        }
        if (!this.ignored && left <= MasterArrival.HAND_UP) {
            this.ignored = true;
            Player prey = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 56.0, PigCombat::canHarm);
            if (prey == null && this.placed) prey = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 56.0, EntitySelector.NO_SPECTATORS);
            boolean free = this.placed || this.pack != null && !HuntPack.of(this.pack).hasMaster();
            if (ReworkConfig.PIG_MASTER.get() && free && prey != null && MasterArrival.arrive(level, this, prey)) {
                if (this.pack != null) HuntPack.of(this.pack).callMaster();
                this.setState(State.CAUGHT);
                return;
            }
        }
        this.setPos(this.getX(), this.getY() - Math.min(FALL, left), this.getZ());
        if (this.stateTicks > 400) this.snuff();
    }

    public void snuff() {
        if (this.isRemoved() || !(this.level() instanceof ServerLevel level)) return;
        Vfx.send(level, VfxType.FIZZLE, this.position(), 0.7F, Vfx.REDSTONE, 1);
        this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.7F);
        this.discard();
    }

    @Override
    public float trailWidth() {
        return this.state() == State.RISING ? 0.6F : this.state() == State.FALLING ? 0.25F : 0.0F;
    }

    @Override
    public int trailColor() {
        return Vfx.REDSTONE;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
