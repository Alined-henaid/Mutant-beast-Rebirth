package com.mutantrework.skeleton;

import com.mutantrework.MutantsConfig;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.SkeletonTrap;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Mientras no conoce a ningun jugador, siembra trampas por donde pasa. */
public class PlaceTrapGoal extends AnimationGoal<MutantSkeleton> {
    private static final int THROW = 12;
    private static final int PAIRS = 3;
    private static final int MAX = 3;

    private final SkeletonBrain brain;
    private final int[] readyAt = new int[SkeletonTrap.Kind.values().length];
    private int nextTry = 60;
    /** Intentos seguidos sin encontrar sitio lejos. En lugares estrechos acaba conformandose con menos. */
    private int misses;
    private SkeletonTrap.Kind kind = SkeletonTrap.Kind.BEAR;
    @Nullable
    private BlockHitResult first;
    @Nullable
    private BlockHitResult second;

    public PlaceTrapGoal(MutantSkeleton mob, SkeletonBrain brain) {
        super(mob);
        this.brain = brain;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    protected EntityAnimation getAnimation() {
        return SkeletonAnimations.PLACE;
    }

    @Override
    public boolean canUse() {
        if (this.mob.tickCount < this.nextTry || !this.brain.isCalm() || this.mob.isAnimationPlaying() || !this.mob.onGround()) return false;
        this.nextTry = this.mob.tickCount + 40;
        List<SkeletonTrap.Kind> options = new ArrayList<>();
        this.offer(options, SkeletonTrap.Kind.MINE, ReworkConfig.MINE, PAIRS * 2 - 1);
        this.offer(options, SkeletonTrap.Kind.BEAR, ReworkConfig.BEAR_TRAP, MAX);
        this.offer(options, SkeletonTrap.Kind.STUN, ReworkConfig.STUN_MINE, MAX);
        if (options.isEmpty()) return false;
        this.kind = options.get(this.mob.getRandom().nextInt(options.size()));
        boolean found = this.choose();
        this.misses = found ? 0 : this.misses + 1;
        return found;
    }

    private void offer(List<SkeletonTrap.Kind> options, SkeletonTrap.Kind kind, ReworkConfig.Attack config, int max) {
        if (config.enabled().get() && this.mob.tickCount >= this.readyAt[kind.ordinal()] && this.brain.count(kind) < max) options.add(kind);
    }

    private boolean choose() {
        RandomSource random = this.mob.getRandom();
        Vec3 eye = this.mob.getEyePosition();
        this.first = null;
        this.second = null;
        boolean tight = this.misses >= 3;
        double near = tight ? 3.0 : 8.0;
        double far = Math.max(near + 1.0, ReworkConfig.SKELETON_TRAP_RANGE.get());
        for (int i = 0; i < 10 && this.first == null; i++) {
            float yaw = random.nextFloat() * 360.0F;
            // Las trampas para osos solo van al suelo
            BlockHitResult hit = this.kind == SkeletonTrap.Kind.BEAR || random.nextBoolean()
                    ? this.ground(eye, Vec3.directionFromRotation(0.0F, yaw).scale(near + random.nextDouble() * (far - near)))
                    : this.cast(eye, Vec3.directionFromRotation(-30.0F + random.nextFloat() * 45.0F, yaw), far);
            if (hit != null && (this.kind != SkeletonTrap.Kind.BEAR || hit.getDirection() == Direction.UP)
                    && hit.getLocation().distanceToSqr(this.mob.position()) >= near * near
                    && this.brain.isClear(hit.getLocation(), near)) this.first = hit;
        }
        if (this.first == null) return false;
        if (this.kind != SkeletonTrap.Kind.MINE) return true;
        // La pareja: frente a la primera o en el suelo, con el cable libre entre las dos
        Vec3 start = cableEnd(this.first);
        for (int i = 0; i < 12; i++) {
            Vec3 dir = Vec3.directionFromRotation(-30.0F + random.nextFloat() * 60.0F, random.nextFloat() * 360.0F);
            BlockHitResult hit = this.cast(start, dir, SkeletonTrap.CABLE - 0.3);
            if (hit == null) {
                // Campo abierto: baja hasta el suelo al final del cable
                Vec3 end = start.add(dir.multiply(1.0, 0.0, 1.0).scale(4.0 + random.nextDouble() * 5.0)).add(0.0, 1.0, 0.0);
                hit = SkeletonCombat.isOpen(this.mob.level(), start, end, this.mob) ? this.cast(end, new Vec3(0.0, -1.0, 0.0), 3.0) : null;
            }
            if (hit == null || !this.brain.isClear(hit.getLocation(), 2.0)) continue;
            Vec3 end = cableEnd(hit);
            double distance = start.distanceTo(end);
            if (distance > 3.0 && distance <= SkeletonTrap.CABLE && SkeletonCombat.isOpen(this.mob.level(), start, end, this.mob)) {
                this.second = hit;
                return true;
            }
        }
        return false;
    }

    /** Suelo a la vista a {@code way} de distancia, aunque este algo mas alto o mas bajo. */
    @Nullable
    private BlockHitResult ground(Vec3 eye, Vec3 way) {
        double y = ZombieCombat.ground(this.mob.level(), eye.x + way.x, this.mob.getY(), eye.z + way.z, 4, 6);
        if (Double.isNaN(y)) return null;
        Vec3 above = new Vec3(eye.x + way.x, y + 0.5, eye.z + way.z);
        return SkeletonCombat.isOpen(this.mob.level(), eye, above, this.mob) ? this.cast(above, new Vec3(0.0, -1.0, 0.0), 1.0) : null;
    }

    private static Vec3 cableEnd(BlockHitResult hit) {
        return hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.14));
    }

    @Nullable
    private BlockHitResult cast(Vec3 from, Vec3 dir, double reach) {
        Level level = this.mob.level();
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(dir.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this.mob));
        return hit.getType() == HitResult.Type.BLOCK && !hit.isInside()
                && level.getBlockState(hit.getBlockPos()).isFaceSturdy(level, hit.getBlockPos(), hit.getDirection()) ? hit : null;
    }

    @Override
    public boolean canContinueToUse() {
        return super.canContinueToUse() && this.first != null;
    }

    @Override
    public void start() {
        super.start();
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        Vec3 aim = this.first.getLocation();
        this.mob.getLookControl().setLookAt(aim.x, aim.y, aim.z, 30.0F, 40.0F);
        if (this.mob.getAnimationTick() == 4) this.mob.playSound(SoundEvents.TRIPWIRE_CLICK_ON, 1.0F, 0.7F);
        if (this.mob.getAnimationTick() != THROW) return;
        ReworkConfig.Attack config = switch (this.kind) {
            case BEAR -> ReworkConfig.BEAR_TRAP;
            case STUN -> ReworkConfig.STUN_MINE;
            default -> ReworkConfig.MINE;
        };
        this.readyAt[this.kind.ordinal()] = this.mob.tickCount + MutantsConfig.cooldown(this.mob, config.cooldown().get());
        SkeletonTrap trap = this.toss(this.first, config.damage(1.0));
        if (this.second != null) SkeletonTrap.link(trap, this.toss(this.second, config.damage(1.0)));
        this.mob.playSound(SoundEvents.SNOWBALL_THROW, 1.0F, 0.6F);
    }

    private SkeletonTrap toss(BlockHitResult hit, float damage) {
        SkeletonTrap trap = new SkeletonTrap(this.mob, this.kind, hit.getLocation(), hit.getDirection(), damage);
        trap.throwFrom(this.mob.position().add(ZombieCombat.facing(this.mob).scale(0.8)).add(0.0, 2.4 + Hover.lift(this.mob), 0.0));
        SkeletonBrain.addTrap(this.mob, trap);
        return trap;
    }

    @Override
    public void stop() {
        super.stop();
        this.first = null;
        this.second = null;
    }
}
