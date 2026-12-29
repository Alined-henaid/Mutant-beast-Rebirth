package com.mutantrework.zombie;

import com.mutantrework.coop.Feud;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModRegistry;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Los dos rugidos: el que pide la armadura y el que llama a la horda. */
final class RoarAttacks {
    private RoarAttacks() {
    }

    private abstract static class Roar extends ZombieAttack {
        private static final double RADIUS = 12.0;

        Roar(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.HORDE, MutantZombie.ROAR_ANIMATION);
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, 75);
            if (tick == 10) this.roar(level);
        }

        private void roar(ServerLevel level) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ROAR_SOUND_EVENT, 4.0F, 0.65F);
            Vfx.send(level, VfxType.ROAR, this.mob.position(), Vec3.ZERO, (float) RADIUS, Vfx.ZOMBIE, 60, this.mob);
            for (LivingEntity entity : ZombieCombat.around(this.mob, this.mob.position(), RADIUS, 6.0, 8.0)) {
                Vec3 push = ZombieCombat.flat(this.mob.position(), entity.position(), this.mob);
                double force = 1.0 - Mth.clamp(ZombieCombat.resistance(entity), 0.0, 1.0);
                entity.hurt(level.damageSources().source(ModRegistry.PIERCING_MOB_ATTACK_DAMAGE_TYPE, this.mob),
                        ReworkConfig.HORDE.damage(1.0));
                entity.setDeltaMovement(push.scale(0.8 * force).add(0.0, 0.3 * force, 0.0));
                entity.hurtMarked = true;
            }
        }

        /** Sitio firme alrededor del zombie. Si no encuentra, sus propios pies. */
        protected final Vec3 spot(ServerLevel level, double min, double max) {
            for (int i = 0; i < 8; i++) {
                double angle = this.mob.getRandom().nextDouble() * Mth.TWO_PI;
                double distance = Mth.lerp(this.mob.getRandom().nextDouble(), min, max);
                double x = this.mob.getX() + Math.cos(angle) * distance;
                double z = this.mob.getZ() + Math.sin(angle) * distance;
                double y = ZombieCombat.ground(level, x, this.mob.getY(), z, 4, 5);
                if (!Double.isNaN(y) && level.getBlockState(BlockPos.containing(x, y + 1.1, z)).isAir()) return new Vec3(x, y, z);
            }
            return this.mob.position();
        }
    }

    /** Al descubrir a un jugador, o al pelear con el Warden o el Wither: cinco zombies le traen la armadura y el hacha. Tambien si perdio alguna pieza. */
    static final class Armor extends Roar {
        Armor(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain);
        }

        @Override
        boolean allowed(Stage stage) {
            return true;
        }

        @Override
        boolean isReady() {
            return ReworkConfig.ZOMBIE_GEAR.get();
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return Feud.isWorthy(this.mob, target) && !this.brain.missing().isEmpty() ? 1_000_000 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            super.tick(level, tick);
            if (tick < 20 || tick > 44 || tick % 6 != 2) return;
            List<Gear> missing = this.brain.missing();
            if (!missing.isEmpty()) this.brain.summonBearer(level, missing.getFirst(), this.spot(level, 5.0, 7.5));
        }
    }

    static final class Horde extends Roar {
        private int left;

        Horde(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            int room = this.brain.hordeRoom();
            return room > 0 && room * 2 >= ReworkConfig.ZOMBIE_HORDE_MAX.get() ? 25 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.left = this.brain.hordeRoom();
        }

        @Override
        void tick(ServerLevel level, int tick) {
            super.tick(level, tick);
            if (tick < 20 || tick >= 84 || tick % 8 != 0 || this.left <= 0) return;
            this.left--;
            Vec3 spot = this.spot(level, 3.0, 9.0);
            ReworkedZombie.of(this.mob).mutantrework$raise(BlockPos.containing(spot.x, spot.y - 0.5, spot.z),
                    10 + this.mob.getRandom().nextInt(25));
        }
    }
}
