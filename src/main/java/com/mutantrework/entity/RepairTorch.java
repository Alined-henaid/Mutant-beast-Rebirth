package com.mutantrework.entity;

import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Antorcha voladora que repara al creeper mientras siga en pie. */
public class RepairTorch extends CreeperGadget {
    public static final int LIFE = 160;
    public static final double ORBIT = 3.0;

    /** A quien cura. */
    private static final EntityDataAccessor<Integer> PATIENT = SynchedEntityData.defineId(RepairTorch.class, EntityDataSerializers.INT);

    private int index;

    public RepairTorch(EntityType<? extends RepairTorch> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public RepairTorch(MutantCreeper owner, Vec3 pos, int index) {
        this(owner, owner, pos, index);
    }

    public RepairTorch(MutantCreeper owner, LivingEntity patient, Vec3 pos, int index) {
        this(ModEntities.REPAIR_TORCH.get(), owner.level());
        this.entityData.set(PATIENT, patient.getId());
        this.setup(owner, pos);
        this.index = index;
        this.health = 5.0F;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PATIENT, -1);
    }

    @Nullable
    public LivingEntity patient() {
        return this.level().getEntity(this.entityData.get(PATIENT)) instanceof LivingEntity living ? living : null;
    }

    @Override
    protected boolean breakable() {
        return true;
    }

    /** Cuanto alumbra, de 0 a 1. Parpadea al recibir un golpe. */
    public float light(float partialTick) {
        float grow = Mth.clamp((this.stateTicks + partialTick - 12.0F) / 10.0F, 0.0F, 1.0F);
        return this.shaken > 0 && this.shaken % 4 < 2 ? grow * 0.25F : grow;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper owner) {
        LivingEntity mob = this.patient();
        if (mob == null || !mob.isAlive()) {
            this.fizzle(level);
            return;
        }
        double angle = this.stateTicks * 0.07 + this.index * Mth.TWO_PI / 3.0;
        Vec3 goal = mob.position().add(Math.cos(angle) * ORBIT, 1.6 + Math.sin(this.stateTicks * 0.12 + this.index) * 0.3, Math.sin(angle) * ORBIT);
        this.setPos(this.position().lerp(goal, Math.min(1.0, 0.08 + this.stateTicks * 0.03)));
        if (this.stateTicks > LIFE) {
            this.fizzle(level);
        } else if (this.stateTicks > 20 && this.stateTicks % 10 == 0 && mob.getHealth() < mob.getMaxHealth()) {
            mob.heal((mob == owner ? ReworkConfig.TORCHES : ReworkConfig.FRIEND_TORCHES).damage(1.0));
            if (this.index == 0) mob.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.4F);
        }
    }

    @Override
    protected void broken(ServerLevel level) {
        Vfx.send(level, VfxType.FORGE, this.position().add(0.0, 0.5, 0.0), 0.9F, Vfx.REDSTONE, 1);
        this.fizzle(level);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(ORBIT + 1.0);
    }
}
