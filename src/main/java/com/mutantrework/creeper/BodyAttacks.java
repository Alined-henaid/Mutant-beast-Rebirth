package com.mutantrework.creeper;

import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.EnergySphere;
import com.mutantrework.entity.RollingTnt;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Ataques con el propio cuerpo: cabezazo, salto y la TNT que suelta del pecho. */
final class BodyAttacks {
    private BodyAttacks() {
    }

    /** De militar, un cabezazo simple. De robot, el piston con la espada: si falla queda mareado. */
    static final class Headbutt extends CreeperAttack {
        private static final double REACH = 3.4;
        private static final double PISTON_REACH = 4.8;

        private Vec3 dir = Vec3.ZERO;
        private boolean hit;

        Headbutt(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.HEADBUTT, CreeperAction.HEADBUTT);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance < 3.6 && sight && !this.brain.isHeadless() ? 70 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.hit = false;
            if (this.brain.phase() < 2) return;
            this.play(CreeperAction.PISTON);
            this.sound(SoundEvents.PISTON_CONTRACT, 1.8F, 0.7F);
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, (float) PISTON_REACH, Vfx.REDSTONE,
                    CreeperAction.PISTON_HIT, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            CreeperAction action = this.action();
            if (action == CreeperAction.DIZZY) {
                if (tick % 9 == 0 && tick < 27) this.sound(SoundEvents.SLIME_BLOCK_FALL, 1.4F - tick * 0.03F, 1.5F + tick * 0.01F);
                if (tick == 24) this.sound(SoundEvents.ANVIL_LAND, 0.5F, 1.6F);
                return;
            }
            boolean piston = action == CreeperAction.PISTON;
            int strike = piston ? CreeperAction.PISTON_HIT : CreeperAction.HEADBUTT_HIT;
            if (tick < strike - 3) this.face(15.0);
            if (tick == strike) this.strike(level, piston);
            if (piston && !this.hit && tick == strike + 5) {
                this.play(CreeperAction.DIZZY);
                this.sound(SoundEvents.SLIME_BLOCK_FALL, 2.0F, 1.8F);
            }
        }

        private void strike(ServerLevel level, boolean piston) {
            this.dir = Vec3.directionFromRotation(0.0F, this.mob.yBodyRot);
            double reach = piston ? PISTON_REACH : REACH;
            Vec3 pos = this.mob.position();
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(reach, 1.0, reach),
                    other -> CreeperCombat.canHarm(this.mob, other))) {
                Vec3 way = living.position().subtract(pos);
                double distance = Math.sqrt(way.horizontalDistanceSqr());
                if (distance - living.getBbWidth() * 0.5 > reach || !this.mob.hasLineOfSight(living)) continue;
                // Muy cerca vale cualquier angulo de delante
                if (way.x * this.dir.x + way.z * this.dir.z < distance * (distance < 1.8 ? 0.1 : piston ? 0.8 : 0.6)) continue;
                this.hit = true;
                CreeperCombat.hit(this.mob, this.mob.damageSources().mobAttack(this.mob), living,
                        ReworkConfig.HEADBUTT.damage(piston ? 1.6 : 1.0), this.dir.scale(piston ? 1.1 : 0.7).add(0.0, 0.3, 0.0));
                if (piston) Vfx.send(level, VfxType.CLASH, living.getBoundingBox().getCenter(), this.dir, 1.6F, Vfx.REDSTONE, 6, null);
            }
            if (piston) {
                this.sound(SoundEvents.PISTON_EXTEND, 2.0F, 1.1F);
                Vfx.send(level, VfxType.SLASH, this.at(2.6, 1.9), this.dir, 2.4F, 0xDDE4EA, 7, null);
                Vfx.send(level, VfxType.PIERCE, this.at(2.0, 1.9), this.dir, 0.9F, 0xFFFFFF, 7, null);
                if (this.hit) this.sound(SoundEvents.ANVIL_LAND, 1.2F, 1.3F);
            } else {
                this.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5F, 0.6F);
            }
        }
    }

    /** Salta sobre el objetivo. La explosion rompe bloques y, en modo robot, deja la esfera de energia. */
    static class Leap extends CreeperAttack {
        private static final double RADIUS = 5.0;
        private static final double MAX_RANGE = 28.0;
        /** Parte del vuelo que un salto empinado gasta en subir. */
        static final double CLIMB = 0.3;

        private Vec3 from = Vec3.ZERO;
        private Vec3 way = Vec3.ZERO;
        private int flight;
        private double height;
        private boolean steep;
        private boolean hidden;

        Leap(MutantCreeper mob, CreeperBrain brain) {
            this(mob, brain, ReworkConfig.CREEPER_LEAP);
        }

        Leap(MutantCreeper mob, CreeperBrain brain, ReworkConfig.Attack config) {
            super(mob, brain, config, CreeperAction.CROUCH);
        }

        /** Donde quiere caer. */
        Vec3 spot() {
            LivingEntity prey = this.target;
            return prey == null ? this.mob.position() : prey.position().add(prey.getKnownMovement().multiply(8.0, 0.0, 8.0));
        }

        boolean explodes() {
            return true;
        }

        /** Sube casi en vertical y avanza ya arriba, para librar las paredes de un agujero. */
        boolean steep() {
            return false;
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance > 5.0 && distance < MAX_RANGE && sight && this.mob.onGround() ? 30 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_CREEPER_PRIMED_SOUND_EVENT.value(), 2.0F, 0.9F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            switch (this.action()) {
                case CROUCH -> {
                    this.face(12.0);
                    if (tick == CreeperAction.CROUCH.duration - 2) this.takeOff(level);
                }
                case AIRBORNE -> this.fly(level, tick);
                default -> {
                }
            }
        }

        private void takeOff(ServerLevel level) {
            this.play(CreeperAction.AIRBORNE);
            this.from = this.mob.position();
            Vec3 aim = this.spot();
            double ground = ZombieCombat.ground(level, aim.x, aim.y, aim.z, 1, 8);
            this.way = new Vec3(aim.x, Double.isNaN(ground) ? this.from.y : ground, aim.z).subtract(this.from);
            double distance = Math.sqrt(this.way.horizontalDistanceSqr());
            if (distance > MAX_RANGE) this.way = new Vec3(this.way.x * MAX_RANGE / distance, this.way.y, this.way.z * MAX_RANGE / distance);
            this.flight = (int) (18.0 + Math.min(distance, MAX_RANGE) * 0.5);
            this.height = 6.0 + Math.max(0.0, this.way.y);
            this.steep = this.steep();
            if (this.steep) this.flight += (int) Math.max(0.0, this.way.y);
            if (this.explodes()) Vfx.send(level, VfxType.MARK, this.from.add(this.way), Vec3.ZERO, (float) RADIUS, Vfx.REDSTONE, this.flight + 1, this.mob);
            Vfx.send(level, VfxType.SMOKE_BURST, this.from, 3.0F, Vfx.DUST, 1);
            this.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0F, 0.5F);
            this.sound(SoundEvents.PISTON_EXTEND, 2.0F, 0.6F);
            // Copia el camuflaje del esqueleto: solo lo delata la marca del suelo
            if (!this.explodes() || !ReworkConfig.CREEPER_CLOAK.get() || this.brain.allies.skeleton() == null) {
                Vfx.send(level, VfxType.DASH, this.from, Vec3.ZERO, 1.6F, Vfx.REDSTONE, this.flight, this.mob);
                return;
            }
            this.hidden = true;
            this.mob.setInvisible(true);
            Vfx.send(level, VfxType.CLOAK, this.mob.getBoundingBox().getCenter(), 1.8F, Vfx.HUNTER, 1);
            this.sound(SoundEvents.BEACON_DEACTIVATE, 1.2F, 1.7F);
        }

        private void show() {
            if (!this.hidden) return;
            this.hidden = false;
            this.mob.setInvisible(false);
            if (this.mob.level() instanceof ServerLevel level) {
                Vfx.send(level, VfxType.CLOAK, this.mob.getBoundingBox().getCenter(), 1.8F, Vfx.HUNTER, 2);
            }
        }

        @Override
        void stop() {
            this.show();
        }

        private void fly(ServerLevel level, int step) {
            this.mob.resetFallDistance();
            if (step > 3 && (this.mob.onGround() || this.mob.isInWater()) || step > this.flight + 45) {
                this.land(level);
            } else if (step < this.flight) {
                double next = this.rise((step + 1.0) / this.flight) - this.rise((double) step / this.flight);
                double ahead = this.advance((step + 1.0) / this.flight) - this.advance((double) step / this.flight);
                this.mob.setDeltaMovement(this.way.x * ahead, next, this.way.z * ahead);
                this.mob.hasImpulse = true;
            } else {
                this.mob.setDeltaMovement(0.0, -1.4, 0.0);
            }
        }

        private double advance(double t) {
            return this.steep ? Math.max(0.0, (t - CLIMB) / (1.0 - CLIMB)) : t;
        }

        private double rise(double t) {
            return this.way.y * t + 4.0 * this.height * t * (1.0 - t);
        }

        private void land(ServerLevel level) {
            this.play(CreeperAction.LAND);
            this.show();
            this.mob.setDeltaMovement(Vec3.ZERO);
            Vec3 pos = this.mob.position();
            if (!this.explodes()) {
                Vfx.send(level, VfxType.SHOCKWAVE, pos, 2.5F, Vfx.DUST, 10);
                this.sound(SoundEvents.ANVIL_LAND, 0.8F, 0.7F);
                return;
            }
            CreeperCombat.blast(level, this.mob, this.mob, pos, this.mob.isCharged() ? RADIUS * 1.4 : RADIUS,
                    ReworkConfig.CREEPER_LEAP.damage(1.0), true);
            Vfx.send(level, VfxType.SHELL, pos.add(0.0, 0.5, 0.0), (float) RADIUS, Vfx.REDSTONE, 7);
            if (this.brain.phase() >= 2 && ReworkConfig.SPHERE.enabled().get()) {
                level.addFreshEntity(new EnergySphere(this.mob, pos.add(0.0, 1.0, 0.0)));
                this.sound(SoundEvents.BEACON_ACTIVATE, 2.0F, 1.4F);
            }
        }
    }

    /** Malherido, salta detras del zombie y se queda un rato a su espalda. */
    static final class Cover extends Leap {
        Cover(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.COVER);
        }

        @Override
        boolean allowed(Stage stage) {
            return stage == Stage.END;
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            MutantZombie guard = this.brain.allies.zombie();
            if (guard == null || target == null || !this.mob.onGround() || this.mob.getHealth() > this.mob.getMaxHealth() * 0.6F
                    || this.mob.distanceToSqr(guard) > 26.0 * 26.0 || this.brain.isSheltered(target)) return 0;
            return distance < 12.0 ? 90 : 40;
        }

        @Override
        Vec3 spot() {
            MutantZombie guard = this.brain.allies.zombie();
            return guard == null || this.target == null ? this.mob.position() : CreeperBrain.behind(guard, this.target);
        }

        @Override
        boolean explodes() {
            return false;
        }

        @Override
        void stop() {
            super.stop();
            this.brain.shelter(140);
        }
    }

    /** Abre el pecho y suelta la TNT gigante en linea recta. */
    static final class Roll extends CreeperAttack {
        private static final float LENGTH = 22.0F;
        private static final int AIM = CreeperAction.ROLL_RELEASE - 14;

        private Vec3 dir = Vec3.ZERO;

        Roll(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.ROLLING_TNT, CreeperAction.ROLL);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return target != null && this.brain.phase() >= 2 && distance > 5.0 && distance < 22.0 && sight
                    && Math.abs(target.getY() - this.mob.getY()) < 4.0 ? 35 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(SoundEvents.IRON_DOOR_OPEN, 2.0F, 0.6F);
            this.sound(SoundEvents.PISTON_EXTEND, 1.5F, 0.6F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < AIM) this.face(12.0);
            if (tick == AIM) {
                this.dir = this.toTarget();
                Vfx.send(level, VfxType.LINE, this.mob.position().add(this.dir.scale(1.5)), this.dir.scale(LENGTH), 1.1F, Vfx.REDSTONE,
                        CreeperAction.ROLL_RELEASE - AIM + 14, this.mob);
                this.sound(SoundEvents.TNT_PRIMED, 2.0F, 0.7F);
            }
            if (tick == CreeperAction.ROLL_RELEASE) {
                // Nace dentro del cuerpo, donde nunca hay pared
                level.addFreshEntity(new RollingTnt(this.mob, this.mob.position().add(this.dir.scale(0.6)).add(0.0, 0.4, 0.0), this.dir));
                this.sound(SoundEvents.PISTON_EXTEND, 2.0F, 0.9F);
                this.sound(SoundEvents.WOOD_FALL, 2.0F, 0.5F);
                Vfx.send(level, VfxType.SMOKE_BURST, this.at(1.4, 0.8), 1.6F, Vfx.DUST, 1);
            }
        }
    }
}
