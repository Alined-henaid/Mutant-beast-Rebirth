package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Taladro que atraviesa bloques sin romperlos, se clava cerca del jugador y explota en cono. */
public class CreeperDrill extends CreeperGadget implements Trailed {
    public static final int FLYING = 0;
    public static final int STUCK = 1;
    private static final double SPEED = 0.8;
    private static final double RANGE = 4.5;
    private static final int DRILLING = 12;

    @Nullable
    private LivingEntity target;
    private boolean arrived;
    private boolean inside;
    private double closest = Double.MAX_VALUE;

    public CreeperDrill(EntityType<? extends CreeperDrill> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public CreeperDrill(MutantCreeper owner, LivingEntity target, Vec3 from) {
        this(ModEntities.CREEPER_DRILL.get(), owner.level());
        this.setup(owner, from);
        this.target = target;
        this.head(SkeletonCombat.aim(from, target.getBoundingBox().getCenter(), owner));
        this.inside = isSolid(owner.level(), BlockPos.containing(from));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    private void head(Vec3 dir) {
        this.setDeltaMovement(dir.scale(SPEED));
        this.setYRot((float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (-Math.asin(Mth.clamp(dir.y, -1.0, 1.0)) * Mth.RAD_TO_DEG));
    }

    private Vec3 dir() {
        return this.calculateViewVector(this.getXRot(), this.getYRot());
    }

    @Override
    protected boolean breakable() {
        return false;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (this.state() == STUCK) {
            if (this.stateTicks % 3 == 0) {
                Vfx.send(level, VfxType.FORGE, this.position(), 0.5F, Vfx.LAVA, 1);
                this.playSound(SoundEvents.GRINDSTONE_USE, 0.7F, 1.6F);
            }
            if (this.stateTicks >= DRILLING) this.burst(level, mob);
            return;
        }
        if (this.target == null || !this.target.isAlive() || this.stateTicks > 80) {
            this.fizzle(level);
            return;
        }
        Vec3 goal = this.target.getBoundingBox().getCenter();
        double distance = this.position().distanceTo(goal);
        if (!this.arrived) {
            this.head(SiloCreeper.turn(this.dir(), SkeletonCombat.aim(this.position(), goal, this), 0.06));
            this.closest = Math.min(this.closest, distance);
            // Llega cuando esta al lado o cuando ya empieza a alejarse
            this.arrived = distance < 1.6 || distance > this.closest + 0.5 && distance < 8.0;
        }
        Vec3 next = this.position().add(this.getDeltaMovement());
        boolean solid = isSolid(level, BlockPos.containing(next));
        if (this.arrived && (solid || distance < 1.0)) {
            this.setDeltaMovement(Vec3.ZERO);
            this.setState(STUCK);
            this.playSound(SoundEvents.TRIDENT_HIT_GROUND, 1.5F, 0.6F);
            return;
        }
        if (solid != this.inside) {
            this.inside = solid;
            Vfx.send(level, VfxType.PIERCE, this.position().add(this.getDeltaMovement().scale(0.5)), this.dir(), 0.7F, Vfx.LAVA, 40, null);
            this.playSound(SoundEvents.STONE_BREAK, 1.2F, 0.7F);
        }
        if (this.stateTicks % 4 == 0) this.playSound(SoundEvents.GRINDSTONE_USE, 0.8F, 1.3F);
        this.setPos(next);
    }

    private void burst(ServerLevel level, MutantCreeper mob) {
        this.discard();
        Vec3 dir = this.dir();
        Vec3 pos = this.position();
        DamageSource source = level.damageSources().explosion(this, mob);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(RANGE), other -> CreeperCombat.canHarm(mob, other))) {
            Vec3 way = living.getBoundingBox().getCenter().subtract(pos);
            double distance = way.length();
            // Pegado al jugador alcanza en todas direcciones
            if (distance > RANGE || distance > 2.0 && way.dot(dir) < distance * 0.5) continue;
            CreeperCombat.hit(mob, source, living, ReworkConfig.DRILL.damage(1.0),
                    ZombieCombat.flat(pos, living.position(), this).scale(0.6).add(0.0, 0.3, 0.0));
        }
        Vfx.send(level, VfxType.CONE, pos, dir, (float) RANGE, Vfx.LAVA, 8, null);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 1.2F);
    }

    @Override
    public float trailWidth() {
        return this.state() == FLYING ? 0.4F : 0.0F;
    }

    @Override
    public int trailColor() {
        return Vfx.LAVA;
    }
}
