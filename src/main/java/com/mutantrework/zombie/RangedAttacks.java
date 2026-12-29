package com.mutantrework.zombie;

import com.mutantrework.coop.Boon;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.entity.ZombieRock;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Ataques a distancia. */
final class RangedAttacks {
    private RangedAttacks() {
    }

    /** Donde estara el objetivo en {@code ticks}, si sigue igual. Se queda corto a proposito: cambiar de rumbo lo salva. */
    static Vec3 lead(LivingEntity target, double ticks, double max) {
        Vec3 motion = target.getKnownMovement();
        Vec3 lead = new Vec3(motion.x, 0.0, motion.z).scale(ticks * 0.7);
        double length = lead.length();
        return target.position().add(length > max ? lead.scale(max / length) : lead);
    }

    /** No se detiene a disparar: avanza hacia el objetivo o lo rodea por {@code side} si ya esta cerca o no hay camino. */
    static void advance(MutantZombie mob, ZombieBrain brain, LivingEntity target, double side) {
        if (brain.isReachable() && mob.distanceToSqr(target) > 100.0) {
            mob.getNavigation().moveTo(target, 1.1);
            return;
        }
        Vec3 way = ZombieCombat.flat(mob.position(), target.position(), mob);
        mob.getNavigation().moveTo(mob.getX() - way.z * side * 5.0 + way.x, mob.getY(), mob.getZ() + way.x * side * 5.0 + way.z, 1.0);
    }

    /** Arranca un escombro con la mano izquierda y lo lanza. El circulo marca donde cae. */
    static final class Rock extends ZombieAttack {
        private static final int GRAB = 14;
        private static final int THROW = 30;
        private static final double SPEED = 1.15;

        /** Lado por el que rodea al objetivo. */
        private double side = 1.0;

        Rock(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.ROCK, ZombieAnimations.ROCK);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            if (Boon.CORE.in(this.mob) && ReworkConfig.BUSTER.enabled().get()) return 0;
            boolean far = distance > 10.0 || distance > 4.0 && !this.brain.isReachable();
            return far && distance < 40.0 && this.mob.hasLineOfSight(target) ? 45 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.side = this.mob.getRandom().nextBoolean() ? 1.0 : -1.0;
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_GRUNT_SOUND_EVENT, 1.0F, 0.7F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, THROW);
            if (tick % 10 == 1) advance(this.mob, this.brain, this.target, this.side);
            if (tick == GRAB) this.grab(level);
            else if (tick == THROW) this.launch(level);
        }

        private void grab(ServerLevel level) {
            BlockPos pos = this.mob.getBlockPosBelowThatAffectsMyMovement();
            BlockState top = solid(level, pos, Blocks.STONE.defaultBlockState());
            BlockState base = solid(level, pos.below(), top);
            ReworkedZombie.of(this.mob).mutantrework$setRock(top, base);
            Vec3 hole = GroundCrack.startAt(this.mob, this.dir, 1.8);
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, BlockPos.containing(hole), Block.getId(top));
            Vfx.send(level, VfxType.CRACK, hole, 2.4F, Vfx.ZOMBIE, 1);
            Vfx.send(level, VfxType.SMOKE_BURST, hole, 2.5F, Vfx.DUST, 1);
            Vfx.send(level, VfxType.SHAKE, hole, 2.5F, Vfx.DUST, 8);
            this.sound(SoundEvents.GENERIC_EXPLODE, 0.8F, 1.2F);
        }

        private static BlockState solid(ServerLevel level, BlockPos pos, BlockState fallback) {
            BlockState state = level.getBlockState(pos);
            return state.isAir() || state.hasBlockEntity() || !state.isCollisionShapeFullBlock(level, pos) ? fallback : state;
        }

        private void launch(ServerLevel level) {
            ReworkedZombie zombie = ReworkedZombie.of(this.mob);
            Vec3 from = this.mob.position().add(this.dir.x * 1.2, 3.4, this.dir.z * 1.2);
            double ticks = Mth.clamp(from.distanceTo(this.target.position()) / SPEED, 10.0, 40.0);
            Vec3 aim = lead(this.target, ticks, 5.0);
            // La roca avanza y luego cae: tras n ticks ha bajado g*n*(n-1)/2
            double count = Math.ceil(ticks);
            Vec3 way = aim.add(0.0, 0.3, 0.0).subtract(from);
            Vec3 motion = new Vec3(way.x / count, way.y / count + ZombieRock.GRAVITY * (count - 1.0) * 0.5, way.z / count);
            ZombieRock rock = new ZombieRock(this.mob, from, zombie.mutantrework$rockTop(), zombie.mutantrework$rockBase());
            rock.setDeltaMovement(motion);
            level.addFreshEntity(rock);
            this.drop();
            double ground = ZombieCombat.ground(level, aim.x, aim.y, aim.z, 1, 6);
            Vfx.warning(level, new Vec3(aim.x, Double.isNaN(ground) ? aim.y : ground, aim.z), ZombieRock.radius(this.mob), (int) count, rock);
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.4F);
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.2F, 0.7F);
            this.brain.rocks++;
        }

        @Override
        void stop() {
            this.drop();
            this.mob.getNavigation().stop();
        }

        private void drop() {
            ReworkedZombie.of(this.mob).mutantrework$setRock(Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState());
        }
    }

    /** Harto de lanzar rocas, lanza el hacha en linea recta y forja otra en su mano. */
    static final class AxeThrow extends ZombieAttack {
        private static final int WARN = 10;
        private static final int THROW = 28;

        AxeThrow(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.AXE_THROW, ZombieAnimations.AXE_THROW);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.rocks >= ReworkConfig.ZOMBIE_ROCKS_BEFORE_AXE.get() && distance > 8.0 && distance < 40.0
                    && this.brain.hasAxe() && this.mob.hasLineOfSight(target) ? 20_000 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.brain.rocks = 0;
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ROAR_SOUND_EVENT, 3.0F, 0.9F);
            Vfx.send(level, VfxType.ROAR, this.mob.position(), Vec3.ZERO, 6.0F, Vfx.DANGER, 16, this.mob);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            int duration = THROW - WARN;
            this.aim(tick, WARN + duration * 2 / 3);
            if (tick == WARN) {
                float length = (float) Math.min(this.mob.distanceTo(this.target) + 4.0, 40.0);
                Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, length, Vfx.DANGER, duration, this.mob);
            } else if (tick == THROW) {
                Vec3 from = this.mob.position().add(this.dir.x * 1.5, 2.4, this.dir.z * 1.5);
                ThrownAxe axe = new ThrownAxe(this.mob, from, this.dir, null).boomerang(this.target, null, ReworkConfig.AXE_THROW);
                ZombieBrain.setGear(this.mob, Gear.AXE, false);
                level.addFreshEntity(axe);
                // Vuelve sola; si se perdiera por el camino, el cerebro le da otra
                this.brain.lend(null, axe);
                this.sound(SoundEvents.TRIDENT_THROW, 3.0F, 0.5F);
                this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.5F, 0.6F);
            }
        }
    }
}
