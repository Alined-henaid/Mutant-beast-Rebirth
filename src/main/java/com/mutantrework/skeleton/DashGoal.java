package com.mutantrework.skeleton;

import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Cambia de sitio de golpe: a ras de suelo o de un salto largo. A veces mientras camina, y para alejarse cuando el
 * jugador lleva un rato encima. Al caer descansa un segundo. Con las botas propulsoras llega mas lejos, va casi al doble
 * de velocidad y aparta a quien pille en medio o debajo.
 */
public class DashGoal extends AnimationGoal<MutantSkeleton> {
    private static final int DASH_START = 4;
    private static final int DASH_TICKS = 9;
    private static final int LEAP_START = 7;
    private static final int LEAP_TICKS = 18;
    /** Con las botas: ticks de cada uno, y cuanto mas lejos llega. */
    private static final int BOOTS_DASH_TICKS = 7;
    private static final int BOOTS_LEAP_TICKS = 14;
    private static final double BOOTS_REACH = 1.5;
    private static final double SPEED = 1.4;
    private static final double BOOTS_SPEED = 3.2;
    /** Empujon a los lados del recorrido, y cuanto por debajo de el alcanza. */
    private static final double PUSH_WIDTH = 0.9;
    private static final double PUSH_BELOW = 5.0;
    private static final int REST = 20;
    private static final int TRIES = 18;

    private final SkeletonBrain brain;
    private boolean leap;
    private boolean landed;
    private boolean boosted;
    private final Set<Integer> pushed = new HashSet<>();
    private Vec3 last = Vec3.ZERO;
    private Vec3 goal = Vec3.ZERO;

    public DashGoal(MutantSkeleton mob, SkeletonBrain brain) {
        super(mob);
        this.brain = brain;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    protected EntityAnimation getAnimation() {
        return this.leap ? SkeletonAnimations.LEAP : SkeletonAnimations.DASH;
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.mob.getTarget();
        if (this.brain.dashWait > 0 || !ReworkConfig.SKELETON_DASH.get() || target == null || !SkeletonCombat.canHarm(this.mob, target)
                || this.mob.isAnimationPlaying() || !this.mob.onGround() || this.mob.isInWater() || this.mob.isPassenger()
                || this.brain.isNetting(target) || this.brain.parcel() != null) return false;
        boolean escape = this.brain.isCrowded();
        if (!escape) {
            // De cerca aguanta: solo se aleja cuando ya lo tiene encima un rato
            if (this.mob.getNavigation().isDone() || this.mob.distanceToSqr(target) < 49.0) return false;
            if (this.mob.getRandom().nextBoolean()) {
                this.brain.dashWait = 20;
                return false;
            }
        }
        if (this.choose(target, escape)) return true;
        this.brain.dashWait = 10; // no hay sitio seguro: que no lo busque cada tick
        return false;
    }

    private boolean choose(LivingEntity target, boolean escape) {
        this.boosted = Hover.hasBoots(this.mob) && ReworkConfig.BOOTS_DASH.get();
        RandomSource random = this.mob.getRandom();
        Vec3 from = this.mob.position();
        Vec3 way = ZombieCombat.flat(from, target.position(), this.mob);
        double distance = Math.sqrt(target.distanceToSqr(this.mob));
        boolean chase = !escape && distance > 7.0 && (this.brain.rushing || this.brain.wantsGrab() || distance > 18.0);
        for (int i = 0; i < TRIES; i++) {
            double turn;
            this.leap = random.nextInt(5) < 3;
            // Los primeros intentos buscan lejos; si no caben, se conforma con menos
            double far = i < TRIES / 2 ? 1.0 : 0.6;
            double reach = far * (this.boosted ? BOOTS_REACH : 1.0) * (this.leap ? 11.0 + random.nextDouble() * 6.0 : 8.0 + random.nextDouble() * 4.0);
            if (escape) {
                // Por encima del jugador, o hacia atras y los lados
                boolean over = this.leap && random.nextBoolean();
                turn = over ? random.nextDouble() * 0.5 - 0.25 : Math.PI + (random.nextDouble() - 0.5) * 3.2;
                if (over) reach = distance + 5.0 + random.nextDouble() * 3.0;
            } else if (chase) {
                turn = random.nextDouble() * 0.9 - 0.45;
                // Con las botas a veces se lo lleva por delante
                boolean ram = this.boosted && random.nextBoolean();
                if (ram) turn *= 0.3;
                reach = Math.min(reach, distance + (ram ? 4.0 : -3.0));
            } else {
                turn = (random.nextBoolean() ? 1.0 : -1.0) * (1.0 + random.nextDouble() * 0.8);
            }
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            Vec3 dir = new Vec3(way.x * cos - way.z * sin, 0.0, way.x * sin + way.z * cos);
            Vec3 end = this.leap ? this.landing(from, dir, reach) : this.slide(from, dir, reach);
            if (end == null || end.distanceToSqr(target.position()) < (escape ? 16.0 : 5.0)) continue;
            this.goal = end;
            return true;
        }
        return false;
    }

    /** Recorre el suelo bloque a bloque. Nulo si hay un escalon alto, un barranco, un liquido o una pared. */
    @Nullable
    private Vec3 slide(Vec3 from, Vec3 dir, double reach) {
        Vec3 at = from;
        for (double walked = 1.0; walked <= reach; walked += 1.0) {
            Vec3 next = this.stand(from.x + dir.x * walked, at.y, from.z + dir.z * walked, 1, 1);
            if (next == null || Math.abs(next.y - at.y) > 1.01) return null;
            at = next;
        }
        return at;
    }

    /** Punto de caida de un salto, con todo el arco libre. */
    @Nullable
    private Vec3 landing(Vec3 from, Vec3 dir, double reach) {
        Vec3 end = this.stand(from.x + dir.x * reach, from.y, from.z + dir.z * reach, 2, 3);
        if (end == null) return null;
        double speed = this.jumpSpeed(end.y - from.y);
        double y = 0.0;
        AABB box = this.mob.getBoundingBox().deflate(0.02);
        int ticks = this.travel();
        for (int tick = 1; tick < ticks; tick++) {
            y += speed;
            speed = (speed - this.mob.getGravity()) * 0.98;
            double share = (double) tick / ticks;
            if (tick % 2 == 0 && !this.mob.level().noCollision(this.mob,
                    box.move((end.x - from.x) * share, y + 0.05, (end.z - from.z) * share))) return null;
        }
        return end;
    }

    /** Suelo firme y seguro donde cabe entero, o nulo. */
    @Nullable
    private Vec3 stand(double x, double y, double z, int up, int down) {
        double ground = ZombieCombat.ground(this.mob.level(), x, y, z, up, down);
        if (Double.isNaN(ground)) return null;
        Vec3 pos = new Vec3(x, ground, z);
        AABB box = this.mob.getBoundingBox().move(pos.subtract(this.mob.position())).deflate(0.05);
        // El tipo de bloque ya cuenta lava, fuego, agua, cactus y magma, tambien en los vecinos
        return this.mob.getPathfindingMalus(WalkNodeEvaluator.getPathTypeStatic(this.mob, BlockPos.containing(x, ground + 0.5, z))) == 0.0F
                && this.mob.level().noCollision(this.mob, box) && !this.mob.level().containsAnyLiquid(box) ? pos : null;
    }

    /** Ticks que tarda en llegar. */
    private int travel() {
        return this.leap ? this.boosted ? BOOTS_LEAP_TICKS : LEAP_TICKS : this.boosted ? BOOTS_DASH_TICKS : DASH_TICKS;
    }

    /** Aparta a quien haya entre donde estaba y donde esta, tambien bajo sus pies. Una vez a cada uno, y sin dano. */
    private void shove(ServerLevel level) {
        Vec3 here = this.mob.position();
        Vec3 dir = this.goal.subtract(here).multiply(1.0, 0.0, 1.0);
        if (dir.lengthSqr() < 1.0E-4) dir = here.subtract(this.last).multiply(1.0, 0.0, 1.0);
        AABB box = this.mob.getBoundingBox();
        AABB path = box.minmax(box.move(this.last.subtract(here))).inflate(PUSH_WIDTH, 0.0, PUSH_WIDTH)
                .expandTowards(0.0, Hover.lift(this.mob), 0.0).expandTowards(0.0, -PUSH_BELOW, 0.0);
        this.last = here;
        if (dir.lengthSqr() < 1.0E-4) return;
        dir = dir.normalize();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, path, other -> SkeletonCombat.canHarm(this.mob, other))) {
            // Que un muro o un techo por medio lo proteja
            if (this.pushed.contains(victim.getId()) || !this.mob.hasLineOfSight(victim)) continue;
            this.pushed.add(victim.getId());
            double force = 1.0 - Math.clamp(ZombieCombat.resistance(victim), 0.0, 1.0);
            Vec3 aside = victim.position().subtract(here).multiply(1.0, 0.0, 1.0);
            aside = aside.subtract(dir.scale(aside.dot(dir)));
            if (aside.lengthSqr() > 1.0E-4) aside = aside.normalize().scale(0.5);
            Vec3 push = dir.scale(1.9).add(aside).add(0.0, 0.5, 0.0).scale(force);
            if (push.lengthSqr() > 1.0E-4) {
                victim.setDeltaMovement(push);
                victim.hurtMarked = true;
            }
            Vfx.send(level, VfxType.SMOKE_BURST, victim.getBoundingBox().getCenter(), 1.0F, Vfx.DUST, 1);
            victim.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6F, 0.6F);
        }
    }

    /** Impulso para subir o bajar {@code rise} bloques en lo que dura el salto. */
    private double jumpSpeed(double rise) {
        double share = 0.0;
        double fall = 0.0;
        double keep = 1.0;
        double sink = 0.0;
        for (int i = 0; i < this.travel(); i++) {
            share += keep;
            fall += sink;
            keep *= 0.98;
            sink = (sink + this.mob.getGravity()) * 0.98;
        }
        return (rise + fall) / share;
    }

    @Override
    public void start() {
        super.start();
        this.landed = false;
        this.pushed.clear();
        this.last = this.mob.position();
        this.mob.getNavigation().stop();
        this.brain.forgetCrowd();
    }

    @Override
    public void tick() {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        int tick = this.mob.getAnimationTick();
        int first = this.leap ? LEAP_START : DASH_START;
        int length = this.travel();
        LivingEntity target = this.mob.getTarget();
        if (target != null) this.mob.getLookControl().setLookAt(target, 30.0F, 40.0F);
        this.mob.resetFallDistance();
        if (tick < first) return;
        if (tick == first) {
            Vec3 motion = this.mob.getDeltaMovement();
            if (this.leap) this.mob.setDeltaMovement(motion.x, this.jumpSpeed(this.goal.y - this.mob.getY()), motion.z);
            this.brain.burnPath(level, this.goal);
            Vfx.send(level, VfxType.DASH, this.mob.position(), Vec3.ZERO, this.leap ? 1.3F : 1.0F, Vfx.HUNTER, length, this.mob);
            this.mob.playSound(this.leap ? SoundEvents.GOAT_LONG_JUMP : SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F);
        }
        int left = first + length - tick;
        if (this.boosted && left >= 0) this.shove(level);
        Vec3 motion = this.mob.getDeltaMovement();
        if (left > 0) {
            Vec3 way = this.goal.subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).scale(1.0 / left);
            double speed = way.length();
            double cap = this.boosted ? BOOTS_SPEED : SPEED;
            if (speed > cap) way = way.scale(cap / speed);
            this.mob.setDeltaMovement(way.x, motion.y, way.z);
        } else if (!this.landed) {
            this.landed = true;
            this.mob.setDeltaMovement(motion.x * 0.2, motion.y, motion.z * 0.2);
            Vfx.send(level, VfxType.SMOKE_BURST, this.mob.position().add(0.0, 0.2, 0.0), this.leap ? 2.0F : 1.2F, Vfx.DUST, 1);
            this.mob.playSound(SoundEvents.BONE_BLOCK_STEP, 1.5F, 0.6F);
        }
    }

    @Override
    public void stop() {
        super.stop();
        int wait = ReworkConfig.SKELETON_DASH_COOLDOWN.get();
        this.brain.dashWait = wait + this.mob.getRandom().nextInt(wait / 2 + 1);
        this.brain.rest = REST;
    }
}
