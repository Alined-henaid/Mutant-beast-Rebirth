package com.mutantrework.entity;

import com.mutantrework.coop.Truce;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Lo que el creeper mutante lanza o despliega. Desaparece con el; algunos se pueden derribar. */
public abstract class CreeperGadget extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(CreeperGadget.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(CreeperGadget.class, EntityDataSerializers.BYTE);

    /** Ticks en el estado actual, en ambos lados. */
    public int stateTicks;
    /** Ticks que le quedan de sacudida por un golpe. Solo cliente. */
    public int shaken;
    /** Vida restante. 0: no se puede golpear. Solo servidor. */
    protected float health;
    private int lastState;

    protected CreeperGadget(EntityType<?> type, Level level) {
        super(type, level);
        this.blocksBuilding = false;
    }

    protected final void setup(MutantCreeper owner, Vec3 pos) {
        this.entityData.set(OWNER, owner.getId());
        this.setPos(pos);
        this.setOldPosAndRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, -1);
        builder.define(STATE, (byte) 0);
    }

    @Nullable
    public final MutantCreeper owner() {
        return this.level().getEntity(this.entityData.get(OWNER)) instanceof MutantCreeper creeper ? creeper : null;
    }

    public final int state() {
        return this.entityData.get(STATE);
    }

    protected final void setState(int state) {
        this.entityData.set(STATE, (byte) state);
        this.stateTicks = 0;
        this.lastState = state;
    }

    /** Sigue activo mientras su dueno muere. */
    protected boolean outlivesOwner() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.shaken > 0) this.shaken--;
        this.stateTicks++;
        if (this.lastState != this.state()) {
            this.lastState = this.state();
            this.stateTicks = 0;
        }
        if (this.level() instanceof ServerLevel level) {
            MutantCreeper mob = this.owner();
            if (mob == null || mob.isRemoved() || !mob.isAlive() && !this.outlivesOwner()) {
                this.fizzle(level);
                return;
            }
            this.serverTick(level, mob);
        } else {
            this.clientTick();
        }
    }

    protected abstract void serverTick(ServerLevel level, MutantCreeper mob);

    protected void clientTick() {
    }

    /** Se apaga sin hacer dano. */
    protected void fizzle(ServerLevel level) {
        Vfx.send(level, VfxType.FIZZLE, this.getBoundingBox().getCenter(), 1.0F, 0x7FC8FF, 1);
        this.playSound(SoundEvents.REDSTONE_TORCH_BURNOUT, 1.0F, 1.2F);
        this.discard();
    }

    /** Se quedo sin vida por un golpe. */
    protected void broken(ServerLevel level) {
        this.fizzle(level);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || this.health <= 0.0F || this.isRemoved()
                || source.getEntity() instanceof MutantCreeper || Truce.isFriend(source.getEntity()) || amount <= 0.0F) return false;
        this.health -= amount;
        level.broadcastEntityEvent(this, (byte) 2);
        this.playSound(SoundEvents.COPPER_BREAK, 1.0F, 1.3F);
        if (this.health <= 0.0F) this.broken(level);
        return true;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 2) this.shaken = 8;
        else super.handleEntityEvent(id);
    }

    /** Lo decide cada uno; en el cliente no se conoce la vida. */
    protected abstract boolean breakable();

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.breakable();
    }

    protected final void explode(ServerLevel level, MutantCreeper mob, double radius, float damage, boolean breaksBlocks) {
        this.discard();
        CreeperCombat.blast(level, mob, this, this.getBoundingBox().getCenter(), radius, damage, breaksBlocks);
    }

    protected static boolean isSolid(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
