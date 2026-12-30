package com.mutantrework.entity;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityDimensions;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Escombro arrancado del suelo. Golpea en area donde cae. */
public class ZombieRock extends Projectile {
    public static final double GRAVITY = 0.06;
    private static final float RADIUS = 3.2F;
    /** Cuanto crece en la ultima etapa. */
    public static final float BIG_SCALE = 1.5F;
    private static final int MAX_AGE = 120;

    private static final EntityDataAccessor<BlockState> TOP =
            SynchedEntityData.defineId(ZombieRock.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockState> BASE =
            SynchedEntityData.defineId(ZombieRock.class, EntityDataSerializers.BLOCK_STATE);

    private static final EntityDataAccessor<Boolean> BIG =
            SynchedEntityData.defineId(ZombieRock.class, EntityDataSerializers.BOOLEAN);

    public ZombieRock(EntityType<? extends ZombieRock> type, Level level) {
        super(type, level);
    }

    public ZombieRock(MutantZombie owner, Vec3 pos, BlockState top, BlockState base) {
        this(ModEntities.ZOMBIE_ROCK.get(), owner.level());
        this.setOwner(owner);
        this.setPos(pos);
        this.entityData.set(TOP, top);
        this.entityData.set(BASE, base);
        this.entityData.set(BIG, Stage.isEnd(owner));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TOP, Blocks.GRASS_BLOCK.defaultBlockState());
        builder.define(BASE, Blocks.DIRT.defaultBlockState());
        builder.define(BIG, false);
    }

    public boolean isBig() {
        return this.entityData.get(BIG);
    }

    /** Radio del golpe al caer. */
    public static float radius(MutantZombie mob) {
        return Stage.isEnd(mob) ? RADIUS * 1.4F : RADIUS;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (BIG.equals(key)) this.refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(this.isBig() ? BIG_SCALE : 1.0F);
    }

    public BlockState top() {
        return this.entityData.get(TOP);
    }

    public BlockState base() {
        return this.entityData.get(BASE);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantZombie mob) || this.tickCount > MAX_AGE) {
                this.discard();
                return;
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                this.shatter(level, mob, hit);
                return;
            }
        }
        // Mismo orden que ThrowRockAttack al calcular la trayectoria: primero avanza, luego cae
        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.position().add(motion));
        this.setDeltaMovement(motion.x, motion.y - GRAVITY, motion.z);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != this.getOwner() && ZombieCombat.canHarm(this.getOwner(), target);
    }

    private void shatter(ServerLevel level, MutantZombie mob, HitResult hit) {
        Vec3 pos = hit.getLocation();
        float damage = ReworkConfig.ROCK.damage(this.isBig() ? 1.25 : 1.0);
        float radius = radius(mob);
        Entity direct = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
        if (direct instanceof LivingEntity living) {
            Vec3 push = ZombieCombat.flat(Vec3.ZERO, this.getDeltaMovement(), mob).scale(0.9).add(0.0, 0.35, 0.0);
            ZombieCombat.hit(mob, this, living, damage, push);
        }
        ZombieCombat.area(mob, this, pos, radius, damage, 0.5, 0.7, 0.35, direct);
        BlockPos block = BlockPos.containing(pos);
        for (int i = 0; i < 4; i++) {
            BlockState state = i % 2 == 0 ? this.base() : this.top();
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, block.offset(i & 1, i >> 1, (i + 1) & 1), Block.getId(state));
        }
        double ground = ZombieCombat.ground(level, pos.x, pos.y, pos.z, 1, 4);
        Vec3 mark = new Vec3(pos.x, Double.isNaN(ground) ? pos.y : ground, pos.z);
        Vfx.send(level, VfxType.SHOCKWAVE, mark, radius + 0.6F, Vfx.DUST, 12);
        Vfx.send(level, VfxType.SMOKE_BURST, pos, radius + 0.8F, Vfx.DUST, 1);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F + this.random.nextFloat() * 0.2F);
        this.playSound(SoundEvents.STONE_BREAK, 2.0F, 0.5F);
        this.discard();
    }
}
