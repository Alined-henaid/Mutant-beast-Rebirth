package com.mutantrework.entity;

import com.mutantrework.pig.PigCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Charco del escupitajo. Al pisarlo hiere. Se dibuja como efecto. */
public class VenomPool extends Entity {
    private static final int LIFE = 120;
    private static final double RADIUS = 2.5;

    public VenomPool(EntityType<? extends VenomPool> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @org.jetbrains.annotations.Nullable
    private SpiderPig owner;

    public VenomPool(SpiderPig mob, Vec3 pos) {
        this(ModEntities.VENOM_POOL.get(), mob.level());
        this.owner = mob;
        this.setPos(pos);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.tickCount == 1) Vfx.send(level, VfxType.VENOM, this.position(), Vec3.ZERO, (float) RADIUS, PigCombat.VENOM, LIFE, null);
        if (this.tickCount > LIFE) {
            this.discard();
        } else if (this.tickCount % 5 == 0) {
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(RADIUS, 0.4, RADIUS), other -> PigCombat.canHarm(this.owner, other))) {
                double dx = living.getX() - this.getX();
                double dz = living.getZ() - this.getZ();
                if (living.onGround() && dx * dx + dz * dz < RADIUS * RADIUS) PigCombat.wound(living);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
