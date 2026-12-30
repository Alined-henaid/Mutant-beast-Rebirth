package com.mutantrework.entity;

import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.skeleton.SkeletonCombat;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Mini creeper que se entierra, se carga y sale como un cohete. */
public class SiloCreeper extends CreeperGadget implements Trailed {
    public static final int SOWN = 0;
    public static final int BURIED = 1;
    public static final int ROCKET = 2;
    private static final double GRAVITY = 0.06;
    private static final double SPEED = 0.95;
    /** Lo que gira por tick, en radianes. */
    private static final double TURN = 0.075;
    /** Antes de la etapa End corrige menos el rumbo. */
    private static final double CLUMSY_TURN = 0.045;

    private static final EntityDataAccessor<Integer> CHARGE = SynchedEntityData.defineId(SiloCreeper.class, EntityDataSerializers.INT);

    @Nullable
    private LivingEntity target;

    public SiloCreeper(EntityType<? extends SiloCreeper> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SiloCreeper(MutantCreeper owner, LivingEntity target, Vec3 from, Vec3 hole, int charge) {
        this(ModEntities.SILO_CREEPER.get(), owner.level());
        this.setup(owner, from);
        this.target = target;
        this.health = 1.0F;
        this.entityData.set(CHARGE, charge);
        // Cae justo en su agujero: tras n ticks ha bajado g*n*(n+1)/2
        double ticks = 16.0;
        Vec3 way = hole.subtract(from);
        this.setDeltaMovement(way.x / ticks, way.y / ticks + GRAVITY * (ticks + 1.0) * 0.5, way.z / ticks);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHARGE, 70);
    }

    /** De 0 a 1 mientras esta enterrado. */
    public float charge(float partialTick) {
        return this.state() == BURIED ? Mth.clamp((this.stateTicks + partialTick) / this.entityData.get(CHARGE), 0.0F, 1.0F) : 0.0F;
    }

    @Override
    protected boolean breakable() {
        return this.state() != SOWN;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        switch (this.state()) {
            case SOWN -> {
                Vec3 motion = this.getDeltaMovement().add(0.0, -GRAVITY, 0.0);
                this.setDeltaMovement(motion);
                this.setPos(this.position().add(motion));
                if (this.stateTicks >= 15) this.bury(level);
            }
            case BURIED -> {
                int left = this.entityData.get(CHARGE) - this.stateTicks;
                if (this.stateTicks % 5 == 0 && !isSolid(level, this.blockPosition().below())
                        && !isSolid(level, BlockPos.containing(this.position().add(0.0, -0.05, 0.0)))) {
                    this.fizzle(level);
                } else if (left <= 0) {
                    this.launch(level);
                } else if (this.stateTicks % (left < 20 ? 4 : left < 40 ? 8 : 14) == 0) {
                    this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.5F, 1.9F - left * 0.008F);
                }
            }
            default -> this.fly(level, mob);
        }
    }

    private void bury(ServerLevel level) {
        double ground = ZombieCombat.ground(level, this.getX(), this.getY(), this.getZ(), 2, 6);
        if (Double.isNaN(ground)) {
            this.fizzle(level);
            return;
        }
        this.setPos(this.getX(), ground, this.getZ());
        this.setDeltaMovement(Vec3.ZERO);
        this.setState(BURIED);
        Vfx.send(level, VfxType.BURROW, this.position(), 0.6F, Vfx.DUST, 1);
        Vfx.send(level, VfxType.CIRCUIT, this.position(), Vec3.ZERO, 1.5F, Vfx.REDSTONE, this.entityData.get(CHARGE), this);
        this.playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.2F, 0.8F);
    }

    private void launch(ServerLevel level) {
        this.setState(ROCKET);
        this.setDeltaMovement(0.0, 0.55, 0.0);
        Vfx.send(level, VfxType.LAUNCH, this.position(), 1.5F, Vfx.LAVA, 14);
        this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.8F, 0.7F);
        this.playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.2F, 0.8F);
    }

    private void fly(ServerLevel level, MutantCreeper mob) {
        if (this.stateTicks > 90) {
            this.fizzle(level);
            return;
        }
        if (this.stateTicks > 7 && this.target != null && this.target.isAlive()) {
            Vec3 now = SkeletonCombat.aim(Vec3.ZERO, this.getDeltaMovement(), this);
            Vec3 want = SkeletonCombat.aim(this.position(), this.target.getBoundingBox().getCenter(), this);
            // El primer giro, hacia el jugador, es brusco; luego apenas corrige
            boolean sharp = Stage.isEnd(mob) || !ReworkConfig.CLUMSY_MISSILES.get();
            double first = sharp ? 0.45 : 0.34;
            this.setDeltaMovement(turn(now, want, this.stateTicks < 13 ? first : sharp ? TURN : CLUMSY_TURN).scale(SPEED));
        }
        // Al salir del agujero toca el suelo
        if (this.stateTicks > 3) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, other -> CreeperCombat.canHarm(mob, other));
            if (hit.getType() != HitResult.Type.MISS) {
                this.setPos(hit.getLocation());
                this.explode(level, mob, 3.0, ReworkConfig.SILO.damage(1.0), false);
                return;
            }
        }
        this.setPos(this.position().add(this.getDeltaMovement()));
        this.hasImpulse = true;
    }

    /** Gira una direccion hacia otra, como mucho {@code max} radianes. */
    static Vec3 turn(Vec3 from, Vec3 to, double max) {
        double angle = Math.acos(Mth.clamp(from.dot(to), -1.0, 1.0));
        if (angle <= max) return to;
        Vec3 side = to.subtract(from.scale(from.dot(to)));
        double length = side.length();
        if (length < 1.0E-4) return from;
        return from.scale(Math.cos(max)).add(side.scale(Math.sin(max) / length));
    }

    @Override
    public float trailWidth() {
        return this.state() == BURIED ? 0.0F : this.state() == SOWN ? 0.35F : 0.6F;
    }

    @Override
    public int trailColor() {
        return this.state() == SOWN ? 0x6E7A3A : 0xB0A9A2;
    }
}
