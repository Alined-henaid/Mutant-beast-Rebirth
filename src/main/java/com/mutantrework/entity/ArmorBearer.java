package com.mutantrework.entity;

import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.Gear;
import com.mutantrework.zombie.ReworkedZombie;
import com.mutantrework.zombie.ZombieBrain;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Zombie que sale del suelo con una pieza sobre la cabeza y se la lleva al zombie mutante. Inmortal. */
public class ArmorBearer extends Zombie {
    /** Ticks que tarda en salir del suelo. */
    public static final int RISE_TICKS = 20;
    /** Si algo le corta el paso, aparece junto al mutante. */
    private static final int MAX_WALK = 160;
    private static final EntityDataAccessor<Byte> PIECE =
            SynchedEntityData.defineId(ArmorBearer.class, EntityDataSerializers.BYTE);

    @Nullable
    private MutantZombie master;

    public ArmorBearer(EntityType<? extends ArmorBearer> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public ArmorBearer(MutantZombie master, Gear piece, Vec3 pos) {
        this(ModEntities.ARMOR_BEARER.get(), master.level());
        this.master = master;
        this.entityData.set(PIECE, (byte) (piece.ordinal() | Stage.of(master).ordinal() << 4));
        Vec3 way = master.position().subtract(pos);
        float yaw = (float) (Math.atan2(-way.x, way.z) * 180.0 / Math.PI);
        this.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PIECE, (byte) 0);
    }

    public Gear piece() {
        return Gear.values()[this.entityData.get(PIECE) & 15];
    }

    public Stage stage() {
        return Stage.byId(this.entityData.get(PIECE) >> 4);
    }

    @Nullable
    public MutantZombie master() {
        return this.master;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    protected void customServerAiStep() {
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.master == null || this.master.isRemoved()) {
            Vfx.send(level, VfxType.SMOKE_BURST, this.position(), 1.5F, Vfx.DUST, 1);
            this.discard();
            return;
        }
        if (this.tickCount <= RISE_TICKS) {
            if (this.tickCount % 3 == 1) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, this.blockPosition(), Block.getId(this.getBlockStateOn()));
            }
            return;
        }
        this.getLookControl().setLookAt(this.master, 30.0F, 30.0F);
        if (!this.master.isAlive()) return;
        if (this.distanceToSqr(this.master) < 3.0 * 3.0) {
            this.deliver(level, this.master);
        } else if (this.tickCount > RISE_TICKS + MAX_WALK) {
            Vfx.send(level, VfxType.SMOKE_BURST, this.position(), 1.5F, Vfx.DUST, 1);
            this.deliver(level, this.master);
        } else if (this.tickCount % 5 == 0) {
            this.getNavigation().moveTo(this.master, 1.5);
        }
    }

    private void deliver(ServerLevel level, MutantZombie master) {
        ZombieBrain brain = ReworkedZombie.of(master).mutantrework$brain();
        if (brain != null) {
            brain.equip(this.piece());
            brain.spawnSoldier(this.position(), this.getYRot());
        }
        Vfx.send(level, VfxType.SMOKE_BURST, this.position().add(0.0, 0.8, 0.0), 1.5F, Vfx.DUST, 1);
        this.discard();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            // Suena a metal para que se entienda que no se le puede matar
            if (source.getEntity() != null) this.playSound(SoundEvents.ANVIL_PLACE, 0.4F, 1.8F);
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isPushable() {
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

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }
}
