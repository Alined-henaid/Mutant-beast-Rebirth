package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Baliza en el suelo. Al encender sus diez luces dispara la bengala; rota a tiempo, no. */
public class CallBeacon extends Entity {
    public static final int LIGHTS = 10;
    public static final int BROKEN_TICKS = 40;
    private static final float HEALTH = 16.0F;
    /** Cuatro golpes o dos flechas, sea cual sea el arma. */
    private static final float HIT = 4.0F;
    private static final float SHOT = 8.0F;

    private static final EntityDataAccessor<Integer> PROGRESS = SynchedEntityData.defineId(CallBeacon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> LIFE = SynchedEntityData.defineId(CallBeacon.class, EntityDataSerializers.FLOAT);

    @Nullable
    private UUID pack;
    /** La puso un jugador: no es de ninguna pelea. */
    private boolean placed;
    /** Ticks desde que la rompieron. */
    public int broken;
    /** Ticks que le quedan de temblor por un golpe. */
    public int shaken;
    private int hitWait;

    public CallBeacon(EntityType<? extends CallBeacon> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public CallBeacon(ServerLevel level, Vec3 pos, SpiderPig pig) {
        this(ModEntities.CALL_BEACON.get(), level);
        this.setPos(pos);
        this.setDeltaMovement(level.random.nextGaussian() * 0.08, 0.25, level.random.nextGaussian() * 0.08);
        this.pack = ReworkedPig.of(pig).mutantrework$pack();
    }

    public CallBeacon(ServerLevel level, Vec3 pos) {
        this(ModEntities.CALL_BEACON.get(), level);
        this.setPos(pos);
        this.placed = true;
    }

    /** Luces encendidas, de 0 a 10. */
    public int lights() {
        return this.entityData.get(PROGRESS);
    }

    public boolean isBroken() {
        return this.entityData.get(LIFE) <= 0.0F;
    }

    public float health() {
        return this.entityData.get(LIFE) / HEALTH;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.shaken > 0) this.shaken--;
        if (this.hitWait > 0) this.hitWait--;
        if (this.isBroken()) this.broken++;
        if (!(this.level() instanceof ServerLevel level)) return;
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.05, 0.0));
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().multiply(this.onGround() ? 0.4 : 0.95, 0.98, this.onGround() ? 0.4 : 0.95));
        if (this.isBroken()) {
            if (this.broken > BROKEN_TICKS) this.discard();
            return;
        }
        int total = ReworkConfig.PIG_BEACON_TICKS.get();
        int lit = Mth.clamp(this.tickCount * LIGHTS / Math.max(1, total), 0, LIGHTS);
        if (lit != this.lights()) {
            this.entityData.set(PROGRESS, lit);
            this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 1.6F, 0.7F + lit * 0.09F);
        }
        if (this.tickCount < total) return;
        level.addFreshEntity(new Flare(level, this.position().add(0.0, 1.0, 0.0), this.pack, this.placed));
        Vfx.send(level, VfxType.MUZZLE, this.position().add(0.0, 1.0, 0.0), new Vec3(0.0, 1.0, 0.0), 1.0F, Vfx.REDSTONE, 1, null);
        this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 3.0F, 0.7F);
        this.entityData.set(LIFE, 0.0F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isBroken() || this.isRemoved() || this.hitWait > 0 || !(this.level() instanceof ServerLevel level)) return false;
        if (source.getEntity() != null && !PigCombat.canHarm(source.getEntity()) && !(source.getEntity() instanceof net.minecraft.world.entity.player.Player)) return false;
        this.hitWait = 5;
        boolean shot = source.getDirectEntity() instanceof Projectile;
        float left = Math.max(0.0F, this.entityData.get(LIFE) - (shot ? SHOT : HIT));
        this.entityData.set(LIFE, left);
        level.broadcastEntityEvent(this, (byte) 2);
        Vec3 at = this.position().add(0.0, 0.7, 0.0);
        Vfx.send(level, VfxType.FORGE, at, 0.6F, 0xFFD0A0, 1);
        this.playSound(left > 0.0F ? SoundEvents.ANVIL_LAND : SoundEvents.ITEM_BREAK, 0.9F, left > 0.0F ? 1.6F : 0.6F);
        if (left <= 0.0F) {
            Vfx.send(level, VfxType.FIZZLE, at, 1.0F, Vfx.REDSTONE, 1);
            this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.8F);
        }
        return true;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 2) this.shaken = 8;
        else super.handleEntityEvent(id);
    }

    @Override
    public boolean isPickable() {
        return !this.isBroken();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PROGRESS, 0);
        builder.define(LIFE, HEALTH);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
