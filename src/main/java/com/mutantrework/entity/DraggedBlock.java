package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

/** Bloque arrancado del suelo durante la muerte. Avisa un segundo y luego vuela hacia el creeper, empujando a quien pille. */
public class DraggedBlock extends CreeperGadget implements Trailed {
    public static final int SHAKING = 0;
    public static final int FLYING = 1;
    public static final int WARNING = 20;
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(DraggedBlock.class, EntityDataSerializers.BLOCK_STATE);

    private boolean struck;

    public DraggedBlock(EntityType<? extends DraggedBlock> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public DraggedBlock(MutantCreeper owner, BlockPos pos, BlockState state) {
        this(ModEntities.DRAGGED_BLOCK.get(), owner.level());
        this.setup(owner, Vec3.atBottomCenterOf(pos));
        this.entityData.set(BLOCK, state);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
    }

    public BlockState block() {
        return this.entityData.get(BLOCK);
    }

    @Override
    protected boolean outlivesOwner() {
        return true;
    }

    @Override
    protected boolean breakable() {
        return false;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (this.state() == SHAKING) {
            if (this.stateTicks < WARNING) return;
            BlockPos pos = this.blockPosition();
            // Pudo cambiar durante el aviso
            if (level.getBlockState(pos) != this.block() || !CommonHooks.canEntityDestroy(level, pos, mob)) {
                this.discard();
                return;
            }
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(this.block()));
            level.removeBlock(pos, false);
            this.setState(FLYING);
            return;
        }
        Vec3 way = mob.position().add(0.0, 0.8, 0.0).subtract(this.position());
        double distance = way.length();
        if (distance < 1.4 || this.stateTicks > 60) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, this.blockPosition(), Block.getId(this.block()));
            this.discard();
            return;
        }
        Vec3 motion = way.scale(Math.min(0.95, 0.15 + this.stateTicks * 0.05) / distance);
        this.setDeltaMovement(motion);
        this.setPos(this.position().add(motion));
        if (this.struck) return;
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.2), other -> CreeperCombat.canHarm(mob, other))) {
            this.struck = true;
            Vec3 push = ZombieCombat.flat(living.position(), mob.position(), this).scale(0.85).add(0.0, 0.25, 0.0);
            CreeperCombat.hit(mob, level.damageSources().mobProjectile(this, mob), living, ReworkConfig.DEATH_DRAG.damage(1.0), push);
            Vfx.send(level, VfxType.FORGE, this.position(), 0.8F, 0xFFFFFF, 1);
        }
    }

    @Override
    protected void fizzle(ServerLevel level) {
        this.discard();
    }

    @Override
    public float trailWidth() {
        return this.state() == FLYING ? 0.7F : 0.0F;
    }

    @Override
    public int trailColor() {
        int color = this.block().getMapColor(this.level(), this.blockPosition()).col;
        return color == 0 ? Vfx.DUST : color;
    }
}
