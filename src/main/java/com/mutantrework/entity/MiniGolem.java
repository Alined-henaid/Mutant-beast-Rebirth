package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.golem.GolemCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Torreta con cabeza de calabaza que planta el golem. Dispara los mismos cohetes hasta que se derrite. */
public class MiniGolem extends Entity {
    public static final int LIFE = 400;
    private static final int RELOAD = 45;

    @Nullable
    private MutantSnowGolem mob;

    public MiniGolem(EntityType<? extends MiniGolem> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public MiniGolem(MutantSnowGolem mob, Vec3 pos) {
        this(ModEntities.MINI_GOLEM.get(), mob.level());
        this.mob = mob;
        this.setPos(pos);
        this.setYRot(mob.getYRot());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        MutantSnowGolem mob = this.mob;
        if (mob == null || !mob.isAlive() || mob.isRemoved() || this.tickCount > LIFE) {
            Vfx.send(level, VfxType.ICE_SHATTER, this.position().add(0.0, 0.5, 0.0), 0.8F, Vfx.ICE, 10);
            this.discard();
            return;
        }
        if (this.tickCount % RELOAD != 20) return;
        List<LivingEntity> near = GolemCombat.around(mob, this.position(), 20.0, 8.0);
        if (near.isEmpty()) return;
        LivingEntity prey = near.getFirst();
        Vec3 dir = ZombieCombat.flat(this.position(), prey.position(), this);
        this.setYRot((float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG));
        Vec3 from = this.position().add(dir.scale(0.5)).add(0.0, 1.0, 0.0);
        level.addFreshEntity(new GolemShot(mob, GolemShot.Kind.ROCKET, from, dir.scale(0.4).add(0.0, 0.35, 0.0),
                ReworkConfig.GOLEM_MINI.damage(1.0), prey));
        Vfx.send(level, VfxType.MUZZLE, from, dir, 0.6F, Vfx.LAVA, 4, null);
        this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2F, 0.9F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
