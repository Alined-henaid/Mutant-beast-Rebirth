package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Grupo de bloques robados de otra dimension. Cae en un punto fijado de antemano y no coloca ni rompe nada. */
public class VoidBlocks extends EndermanGadget implements Trailed {
    private static final int FLIGHT = 24;
    private static final double GRAVITY = 0.06;
    private static final float RADIUS = 2.2F;
    private static final BlockState[][] THEMES = {
            {Blocks.NETHERRACK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.NETHER_BRICKS.defaultBlockState()},
            {Blocks.END_STONE.defaultBlockState(), Blocks.END_STONE_BRICKS.defaultBlockState(), Blocks.PURPUR_BLOCK.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState()},
            {Blocks.DEEPSLATE.defaultBlockState(), Blocks.SCULK.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState(), Blocks.SCULK.defaultBlockState()}};
    /** Brasas, polvo del End y brillo de sculk. */
    private static final int[] COLORS = {0xFF7A2A, 0xF2E9A8, 0x1FC8C0};
    private static final EntityDataAccessor<Byte> THEME = SynchedEntityData.defineId(VoidBlocks.class, EntityDataSerializers.BYTE);

    private Vec3 land = Vec3.ZERO;

    public VoidBlocks(EntityType<? extends VoidBlocks> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public VoidBlocks(MutantEnderman owner, Vec3 from, Vec3 land, int theme) {
        this(ModEntities.VOID_BLOCKS.get(), owner.level());
        this.entityData.set(THEME, (byte) theme);
        this.land = land;
        this.setup(owner, from);
        Vec3 way = land.subtract(from).scale(1.0 / FLIGHT);
        this.setDeltaMovement(way.x, way.y + GRAVITY * (FLIGHT - 1) * 0.5, way.z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(THEME, (byte) 0);
    }

    /** De 4 a 6 bloques, siempre los mismos para la misma entidad. */
    public int count() {
        return 4 + this.getId() % 3;
    }

    public BlockState block(int index) {
        return THEMES[this.entityData.get(THEME)][(index + this.getId()) % 4];
    }

    @Override
    public float trailWidth() {
        return 0.9F;
    }

    @Override
    public int trailColor() {
        return COLORS[this.entityData.get(THEME)];
    }

    @Override
    protected void serverTick(ServerLevel level, MutantEnderman mob) {
        if (this.tickCount == 1) Vfx.warning(level, this.land, RADIUS, FLIGHT, this);
        this.setPos(this.position().add(this.getDeltaMovement()));
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -GRAVITY, 0.0));
        if (this.tickCount >= FLIGHT) this.crash(level, mob);
    }

    private void crash(ServerLevel level, MutantEnderman mob) {
        this.setPos(this.land);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.land, this.land).inflate(RADIUS + 0.3, 2.0, RADIUS + 0.3), other -> EndermanCombat.canHarm(mob, other))) {
            if (Math.sqrt(living.distanceToSqr(this.land.x, living.getY(), this.land.z)) > RADIUS + living.getBbWidth() * 0.5) continue;
            EndermanCombat.hit(mob, living, ReworkConfig.STOLEN_BLOCKS.damage(1.0),
                    ZombieCombat.flat(this.land, living.position(), mob).scale(0.5).add(0.0, 0.3, 0.0));
        }
        for (int i = 0; i < 3; i++) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.block(i)), this.land.x, this.land.y + 0.4, this.land.z, 14, 0.8, 0.3, 0.8, 0.15);
        }
        Vfx.send(level, VfxType.SHOCKWAVE, this.land, RADIUS, this.trailColor(), 12);
        this.playSound(this.block(0).getSoundType().getBreakSound(), 2.0F, 0.6F);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.4F);
        this.discard();
    }
}
