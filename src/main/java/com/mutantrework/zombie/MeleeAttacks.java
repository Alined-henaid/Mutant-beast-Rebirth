package com.mutantrework.zombie;

import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Golpes con los pies en el suelo. */
final class MeleeAttacks {
    private MeleeAttacks() {
    }

    /** Puno izquierdo al suelo. Se esquiva saliendo de la franja; deja medio segundo para castigar. */
    static final class FistSlam extends ZombieAttack {
        private static final int HIT = 15;
        private static final int LENGTH = 8;

        FistSlam(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.FIST_SLAM, ZombieAnimations.FIST_SLAM);
        }

        @Override
        boolean allowed(Stage stage) {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance < 9.5 && this.sameHeight(target) ? 35 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.0F, 0.8F);
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, 2.5F + LENGTH, Vfx.DANGER, HIT, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, HIT * 2 / 3);
            if (tick != HIT) return;
            Vec3 pos = GroundCrack.startAt(this.mob, this.dir, 2.5);
            Set<Integer> struck = ZombieCombat.area(this.mob, null, pos, 2.6, this.config.damage(1.0), 0.8, 0.6, 0.4, null);
            this.brain.addCrack(new GroundCrack(this.mob, pos, this.dir, LENGTH, this.config.damage(0.7), false, struck));
            Vfx.slam(level, pos, this.dir.x, this.dir.z, LENGTH, 3.5F, Vfx.ZOMBIE);
            this.sound(SoundEvents.GENERIC_EXPLODE, 1.2F, 0.8F);
        }
    }

    /** Hachazo con grieta en llamas. El mas lento: el hacha queda clavada mas de un segundo. */
    static final class AxeSlam extends ZombieAttack {
        private static final int HIT = 20;
        private static final int FAST_HIT = 17;
        private static final int LENGTH = 11;

        AxeSlam(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.AXE_SLAM, ZombieAnimations.AXE_SLAM);
        }

        @Override
        protected EntityAnimation opening() {
            return Stage.isStart(this.mob) ? ZombieAnimations.AXE_SLAM : ZombieAnimations.AXE_SLAM_FAST;
        }

        private int hitTick() {
            return this.animation() == ZombieAnimations.AXE_SLAM ? HIT : FAST_HIT;
        }

        @Override
        boolean allowed(Stage stage) {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance < 11.0 && this.sameHeight(target) && this.brain.hasAxe() ? 30 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.2F, 0.6F);
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, 3.5F + LENGTH, Vfx.DANGER, this.hitTick(), this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            int hit = this.hitTick();
            this.aim(tick, hit * 2 / 3);
            if (tick == hit - 3) this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.5F);
            if (tick != hit) return;
            // La de piedra aun no arde
            boolean fire = !Stage.isStart(this.mob);
            Vec3 pos = GroundCrack.startAt(this.mob, this.dir, 3.5);
            Set<Integer> struck = ZombieCombat.area(this.mob, null, pos, 3.2, this.config.damage(1.0), 0.7, 0.9, 0.5, null);
            this.brain.addCrack(new GroundCrack(this.mob, pos, this.dir, LENGTH, this.config.damage(0.6), fire, struck));
            this.sound(SoundEvents.GENERIC_EXPLODE, 1.8F, 0.6F);
            this.sound(SoundEvents.ANVIL_LAND, 1.2F, 0.5F);
            if (!fire) {
                Vfx.slam(level, pos, this.dir.x, this.dir.z, LENGTH, 4.5F, Vfx.ZOMBIE);
                return;
            }
            Vfx.slam(level, pos, 0.0, 0.0, 4.5F, ZombieCombat.fire(this.mob));
            Vfx.send(level, VfxType.FIRE_CRACK, pos, this.dir.scale(LENGTH), 1.4F, ZombieCombat.fire(this.mob), GroundCrack.BURN_TICKS, null);
            Vfx.send(level, VfxType.FORGE, pos.add(0.0, 0.3, 0.0), 2.5F, ZombieCombat.fire(this.mob), 1);
            this.sound(SoundEvents.FIRECHARGE_USE, 1.5F, 0.6F);
        }
    }

    /** Corte a derecha y a izquierda. Se esquiva alejandose o poniendose a su espalda. */
    static final class Cleave extends ZombieAttack {
        private static final int FIRST = 13;
        private static final int SECOND = 25;
        private static final double RADIUS = 5.2;
        /** Coseno del medio angulo: 200 grados en total. */
        private static final double ARC = -0.17;

        Cleave(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.CLEAVE, ZombieAnimations.CLEAVE);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance < 5.5 && this.sameHeight(target) && this.brain.hasAxe() ? 45 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.0F, 0.9F);
            Vfx.warning(level, this.mob.position(), (float) RADIUS, FIRST, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, SECOND - 4);
            // Da un paso con cada corte
            if (tick == FIRST - 3 || tick == SECOND - 3) this.mob.setDeltaMovement(this.dir.scale(0.45));
            if (tick == FIRST) this.slash(level, false);
            else if (tick == SECOND) this.slash(level, true);
        }

        private void slash(ServerLevel level, boolean toRight) {
            Vec3 center = this.mob.position();
            float damage = this.config.damage(1.0);
            for (LivingEntity entity : ZombieCombat.around(this.mob, center, RADIUS, 1.0, 3.2)) {
                Vec3 way = ZombieCombat.flat(center, entity.position(), this.mob);
                if (way.dot(this.dir) < ARC && this.mob.distanceTo(entity) > 1.6) continue;
                entity.invulnerableTime = 0;
                ZombieCombat.hit(this.mob, null, entity, damage, way.scale(toRight ? 0.9 : 0.35).add(0.0, 0.25, 0.0));
            }
            float size = (float) RADIUS;
            Vfx.send(level, VfxType.SLASH, center.add(0.0, 1.5, 0.0), this.dir, toRight ? -size : size, ZombieCombat.fire(this.mob), 9, null);
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.55F);
        }
    }

    /** Peonza: ocho vueltas avanzando hacia el objetivo. Se escapa corriendo; al parar queda mareado. */
    static final class Spin extends ZombieAttack {
        static final int START = 12;
        static final int TURN = 8;
        static final int TURNS = 8;
        private static final double RADIUS = 4.8;
        /** Bloques por tick: algo menos que un jugador corriendo. */
        private static final double SPEED = 0.24;

        Spin(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.SPIN, ZombieAnimations.SPIN);
        }

        @Override
        boolean allowed(Stage stage) {
            return stage == Stage.END;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance < 8.0 && this.sameHeight(target) && this.brain.hasAxe() ? 40 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ROAR_SOUND_EVENT, 1.5F, 1.1F);
            Vfx.warning(level, this.mob.position(), (float) RADIUS, START, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            int spin = tick - START;
            if (spin < 0) {
                this.aim(tick, START);
                return;
            }
            if (spin >= TURN * TURNS) return;
            Vec3 pos = this.mob.position();
            if (this.target.isAlive() && this.mob.distanceToSqr(this.target) > 2.0) {
                // Vira poco a poco: no persigue al que cambia de rumbo
                Vec3 want = this.dir.scale(0.88).add(ZombieCombat.flat(pos, this.target.position(), this.mob).scale(0.12));
                if (want.lengthSqr() > 1.0E-4) this.dir = want.normalize();
            }
            this.mob.setDeltaMovement(this.dir.x * SPEED, this.mob.getDeltaMovement().y, this.dir.z * SPEED);
            Vec3 ahead = pos.add(this.dir.scale(8.0));
            this.mob.getLookControl().setLookAt(ahead.x, this.mob.getY() + 1.0, ahead.z, 30.0F, 30.0F);
            // Dos medias lunas por vuelta, delante y detras
            if (spin % (TURN / 2) == 0) {
                Vec3 way = spin % TURN == 0 ? this.dir : this.dir.scale(-1.0);
                Vfx.send(level, VfxType.SLASH, pos.add(this.dir.scale(SPEED * 3.0)).add(0.0, 1.6, 0.0), way, (float) RADIUS,
                        ZombieCombat.fire(this.mob), 7, null);
            }
            if (spin % TURN != TURN / 2) return;
            for (LivingEntity entity : ZombieCombat.around(this.mob, pos, RADIUS, 1.0, 3.2)) {
                entity.invulnerableTime = 0;
                Vec3 push = ZombieCombat.flat(pos, entity.position(), this.mob).scale(0.4).add(0.0, 0.12, 0.0);
                ZombieCombat.hit(this.mob, null, entity, this.config.damage(1.0), push);
            }
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.2F, 0.5F + spin / TURN * 0.03F);
        }

        @Override
        protected int pause() {
            return 20;
        }
    }

    /** Punetazo que abre paso hacia un jugador escondido. */
    static final class Punch extends ZombieAttack {
        private static final int HIT = 8;

        Punch(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.PUNCH, ZombieAnimations.PUNCH);
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.isWalled() ? 5000 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, 18);
            Vec3 step = WallBreaker.step(this.mob, this.target);
            if (tick == HIT) {
                Vec3 pos = this.mob.position().add(step.x * 1.6, step.y * 1.5 + 1.4, step.z * 1.6);
                int broken = WallBreaker.smash(this.mob, this.target);
                ZombieCombat.area(this.mob, null, pos.add(0.0, -1.0, 0.0), 2.4, this.config.damage(1.0), 0.8, 0.6, 0.25, null);
                Vfx.send(level, VfxType.SHAKE, pos, 3.0F, Vfx.DUST, 8);
                if (broken > 0) {
                    Vfx.send(level, VfxType.SMOKE_BURST, pos, 2.5F, Vfx.DUST, 1);
                    this.sound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.5F, 0.6F);
                }
                this.sound(SoundEvents.GENERIC_EXPLODE, 0.6F, 1.1F);
            } else if (tick > HIT && step.x * step.x + step.z * step.z > 1.0E-4) {
                this.mob.getMoveControl().setWantedPosition(this.mob.getX() + step.x * 2.0, this.mob.getY() + step.y,
                        this.mob.getZ() + step.z * 2.0, 1.2);
            }
        }

        @Override
        void stop() {
            if (this.target.isAlive()) this.brain.checkWall(this.target);
        }

        @Override
        protected int pause() {
            return 3;
        }
    }
}
