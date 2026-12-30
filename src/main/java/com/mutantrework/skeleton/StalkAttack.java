package com.mutantrework.skeleton;

import com.mutantrework.coop.Boon;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.HunterBolt;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Acecho: invisible, salta a una pared, un techo u otro sitio, tensa la cuerda (es la pista) y dispara.
 * Repite hasta tres veces. Si lo golpean mientras tanto, cae y se acaba.
 */
final class StalkAttack extends SkeletonAttack {
    private static final int SHOTS = 3;
    /** Ticks tensando la cuerda antes de disparar. */
    private static final int DRAW = 34;
    private static final int FIRE = 6;

    /** Sitio al que agarrarse. {@code face} es la cara del bloque que lo sostiene. */
    private record Perch(Vec3 pos, Direction face) {
    }

    private int shots;
    private Vec3 from = Vec3.ZERO;
    private int hopTicks;
    @Nullable
    private Perch perch;

    StalkAttack(MutantSkeleton mob, SkeletonBrain brain) {
        super(mob, brain, ReworkConfig.STALK, SkeletonAnimations.VANISH);
    }

    @Override
    int weight(LivingEntity target, double distance) {
        return distance > 4.0 && distance < 28.0 && !this.mob.isInWater() ? 45 : 0;
    }

    @Override
    void start(ServerLevel level) {
        this.shots = 0;
        this.perch = null;
        this.brain.stalking = true;
        this.brain.discovered = false;
    }

    /** El camuflaje empieza a cubrirlo. Todavia se le ve: {@link #cloak} termina el trabajo. */
    static void startCloak(MutantSkeleton mob) {
        ReworkedSkeleton.of(mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, true);
        mob.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.5F, 0.7F);
        mob.playSound(SoundEvents.BEACON_DEACTIVATE, 0.7F, 1.7F);
    }

    /** Desaparece del todo, o reaparece. */
    static void cloak(ServerLevel level, MutantSkeleton mob, boolean hidden) {
        mob.setInvisible(hidden);
        ReworkedSkeleton.of(mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, hidden);
        // Duracion 2: reaparece
        Vfx.send(level, VfxType.CLOAK, mob.getBoundingBox().getCenter(), 1.8F, Vfx.HUNTER, hidden ? 1 : 2);
        if (hidden) return;
        mob.playSound(SoundEvents.FLINTANDSTEEL_USE, 1.5F, 0.7F);
        mob.playSound(SoundEvents.FIRECHARGE_USE, 0.5F, 1.6F);
    }

    /** Da un paso de lado, para que no se sepa hacia donde fue. */
    static void sidestep(MutantSkeleton mob, Vec3 aim) {
        Vec3 flat = ZombieCombat.flat(mob.position(), aim, mob);
        double side = mob.getRandom().nextBoolean() ? 0.32 : -0.32;
        mob.setDeltaMovement(-flat.z * side, mob.getDeltaMovement().y, flat.x * side);
    }

    @Override
    void tick(ServerLevel level, int tick) {
        this.mob.resetFallDistance();
        if (this.animation() == SkeletonAnimations.DROP) {
            this.track(tick, 40, 0.0);
            return;
        }
        if (this.brain.discovered || !SkeletonCombat.canHarm(this.mob, this.target) || this.target.level() != level) {
            this.letGo(level);
            return;
        }
        // Le traen una mejora y tardan: deja el acecho para ir a buscarla. En pleno salto espera a llegar
        if (this.animation() != SkeletonAnimations.HOP && this.brain.parcel() != null) {
            this.letGo(level);
            return;
        }
        if (this.animation() == SkeletonAnimations.VANISH) {
            this.track(tick, 40, 0.0);
            int covered = SkeletonAnimations.CAMO_START + SkeletonAnimations.CAMO_TICKS;
            if (tick == SkeletonAnimations.CAMO_START) startCloak(this.mob);
            else if (tick == covered - 4) sidestep(this.mob, this.aim);
            else if (tick == covered) cloak(level, this.mob, true);
            else if (tick == covered + 1) this.hop(level);
        } else if (this.animation() == SkeletonAnimations.HOP) {
            this.fly(level, tick);
        } else if (this.animation() == SkeletonAnimations.CLING) {
            this.hold();
            this.track(tick, DRAW - 6, this.mob.distanceTo(this.target) / 7.2 * 0.6);
            this.draw(tick);
            if (this.target.distanceToSqr(this.mob) < 6.0) this.brain.discovered = true;
            if (tick == DRAW) {
                if (!this.isGifted()) cloak(level, this.mob, false);
                this.play(SkeletonAnimations.CLING_SHOT);
            }
        } else {
            this.hold();
            this.track(40, 0, 0.0);
            if (tick == FIRE) this.shoot(level);
            else if (tick == 28 - SkeletonAnimations.CAMO_QUICK_TICKS && this.shots < SHOTS && !this.isGifted()) startCloak(this.mob);
            else if (tick == 28) {
                if (this.shots >= SHOTS) {
                    this.letGo(level);
                } else {
                    if (!this.isGifted()) cloak(level, this.mob, true);
                    this.hop(level);
                }
            }
        }
    }

    /** Con el aparato del creeper, disparar no lo descubre. */
    private boolean isGifted() {
        return Boon.CLOAK.in(this.mob);
    }

    private void hop(ServerLevel level) {
        this.perch = this.findPerch(level);
        if (this.perch == null) {
            this.letGo(level);
            return;
        }
        this.from = this.mob.position();
        this.hopTicks = Mth.clamp((int) this.from.distanceTo(this.perch.pos), 8, 22);
        this.setPerched(null);
        SkeletonBrain.setWeightless(this.mob, true);
        this.mob.noPhysics = true;
        this.sound(SoundEvents.GOAT_LONG_JUMP, 0.7F, 0.6F);
        this.play(SkeletonAnimations.HOP);
    }

    private void fly(ServerLevel level, int tick) {
        double t = Math.min(1.0, (double) tick / this.hopTicks);
        Vec3 pos = this.from.lerp(this.perch.pos, t).add(0.0, Math.sin(t * Math.PI) * 1.6, 0.0);
        this.mob.setDeltaMovement(Vec3.ZERO);
        this.mob.setPos(pos);
        if (t < 1.0) return;
        this.mob.noPhysics = false;
        this.setPerched(this.perch.face);
        this.sound(SoundEvents.SPIDER_STEP, 1.2F, 0.5F);
        this.play(SkeletonAnimations.CLING);
    }

    private void hold() {
        this.mob.setDeltaMovement(Vec3.ZERO);
        this.mob.setPos(this.perch.pos);
    }

    /** La cuerda tensandose, cada vez mas aguda. Suena donde esta escondido. */
    private void draw(int tick) {
        if (tick == 4) this.sound(SoundEvents.CROSSBOW_LOADING_START.value(), 3.0F, 0.6F);
        else if (tick == 13) this.sound(SoundEvents.CROSSBOW_QUICK_CHARGE_1.value(), 3.0F, 0.6F);
        else if (tick == 20) this.sound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 3.0F, 0.8F);
        else if (tick == 28) this.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 3.0F, 1.0F);
    }

    private void shoot(ServerLevel level) {
        this.shots++;
        Vec3 pos = this.muzzle();
        level.addFreshEntity(new HunterBolt(this.mob, HunterBolt.Kind.HEAVY, pos,
                SkeletonCombat.aim(pos, this.aim, this.mob).scale(7.2), this.config.damage(1.0)));
        if (!this.isGifted()) this.flash(level, pos, 1.2F, Vfx.HUNTER);
        this.sound(SoundEvents.CROSSBOW_SHOOT, 2.5F, 0.55F);
    }

    private void letGo(ServerLevel level) {
        if (ReworkedSkeleton.of(this.mob).mutantrework$flag(ReworkedSkeleton.CLOAKED)) cloak(level, this.mob, false);
        this.release();
        this.play(SkeletonAnimations.DROP);
    }

    private void release() {
        this.mob.noPhysics = false;
        // Descubierto en pleno salto dentro de un bloque: vuelve a donde estaba
        if (!this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().deflate(0.05)) && this.perch != null) {
            this.mob.setPos(this.from);
        }
        this.setPerched(null);
        SkeletonBrain.setWeightless(this.mob, false);
    }

    private void setPerched(@Nullable Direction face) {
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(this.mob);
        skeleton.mutantrework$setFlag(ReworkedSkeleton.ON_WALL, face != null && face.getAxis().isHorizontal());
        skeleton.mutantrework$setFlag(ReworkedSkeleton.ON_CEILING, face == Direction.DOWN);
    }

    @Override
    void stop() {
        this.release();
        this.mob.setInvisible(false);
        ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, false);
        this.brain.stalking = false;
        this.brain.discovered = false;
    }

    /** Prefiere techos y paredes. En campo abierto, otro punto del suelo. */
    @Nullable
    private Perch findPerch(ServerLevel level) {
        RandomSource random = this.mob.getRandom();
        Vec3 eye = this.target.getEyePosition();
        for (int i = 0; i < 28; i++) {
            Vec3 dir = Vec3.directionFromRotation(-5.0F - random.nextFloat() * 70.0F, random.nextFloat() * 360.0F);
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(20.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob));
            if (hit.getType() == HitResult.Type.MISS || hit.getDirection() == Direction.UP) continue;
            Direction face = hit.getDirection();
            double half = this.mob.getBbWidth() * 0.5 + 0.02;
            Vec3 pos = face == Direction.DOWN ? hit.getLocation().add(0.0, -this.mob.getBbHeight() - 0.02, 0.0)
                    : hit.getLocation().add(face.getStepX() * half, -this.mob.getBbHeight() * 0.6, face.getStepZ() * half);
            if (this.isGood(level, pos, eye)) return new Perch(pos, face);
        }
        for (int i = 0; i < 24; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double reach = 8.0 + random.nextDouble() * 9.0;
            double x = this.target.getX() + Math.cos(angle) * reach;
            double z = this.target.getZ() + Math.sin(angle) * reach;
            double ground = ZombieCombat.ground(level, x, this.target.getY(), z, 5, 6);
            if (Double.isNaN(ground)) continue;
            Vec3 pos = new Vec3(x, ground + 0.01, z);
            if (this.isGood(level, pos, eye)) return new Perch(pos, Direction.UP);
        }
        return null;
    }

    private boolean isGood(ServerLevel level, Vec3 pos, Vec3 eye) {
        AABB box = this.mob.getBoundingBox().move(pos.subtract(this.mob.position()));
        return pos.distanceToSqr(this.target.position()) > 36.0 && pos.distanceToSqr(this.mob.position()) > 16.0
                && level.noCollision(this.mob, box) && !level.containsAnyLiquid(box)
                && SkeletonCombat.isOpen(level, pos.add(0.0, 1.8, 0.0), eye, this.mob);
    }
}
