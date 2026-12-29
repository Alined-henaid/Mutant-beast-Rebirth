package com.mutantrework.creeper;

import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.CreeperDrill;
import com.mutantrework.entity.CreeperDrone;
import com.mutantrework.entity.RepairTorch;
import com.mutantrework.entity.SiloCreeper;
import com.mutantrework.entity.StickyBomb;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Lo que sale de la mochila o, sin ella, de las compuertas de la espalda. */
final class GadgetAttacks {
    /** Boca de la mochila. */
    private static final double BACK = -0.9;
    private static final double UP = 2.3;

    private GadgetAttacks() {
    }

    /** Siembra mini creepers que despegan uno tras otro. */
    static final class Silo extends CreeperAttack {
        private static final int SOW = 12;
        private static final int EVERY = 4;
        private static final int CHARGE = 70;

        private int count;

        Silo(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.SILO, CreeperAction.SILO);
        }

        @Override
        boolean allowed(Stage stage) {
            return true;
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance > 4.0 && distance < 28.0 && sight ? 35 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.count = (Stage.isEnd(this.mob) ? 7 : 4) + this.mob.getRandom().nextInt(3);
            this.sound(SoundEvents.IRON_TRAPDOOR_OPEN, 2.0F, 0.6F);
            Vfx.send(level, VfxType.SMOKE_BURST, this.at(BACK, UP), 1.2F, Vfx.DUST, 1);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.target == null) return;
            this.face(8.0);
            int index = (tick - SOW) / EVERY;
            if (tick < SOW || (tick - SOW) % EVERY != 0 || index >= this.count) return;
            float spread = this.count == 1 ? 0.0F : (float) index / (this.count - 1) - 0.5F;
            Vec3 way = Vec3.directionFromRotation(0.0F, this.mob.yBodyRot + spread * 200.0F);
            Vec3 hole = this.mob.position().add(way.scale(3.5 + this.mob.getRandom().nextDouble() * 1.5));
            double ground = ZombieCombat.ground(level, hole.x, hole.y, hole.z, 2, 5);
            if (Double.isNaN(ground)) return;
            // Todos se siembran cada 4 ticks y despegan cada 10
            level.addFreshEntity(new SiloCreeper(this.mob, this.target, this.at(BACK, UP), new Vec3(hole.x, ground, hole.z),
                    CHARGE + index * (10 - EVERY)));
            this.sound(SoundEvents.DISPENSER_LAUNCH, 1.4F, 0.7F);
        }
    }

    /** Respuesta a quien se esconde tras el escudo. */
    static final class Sticky extends CreeperAttack {
        private static final int THROW = 14;

        Sticky(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.STICKY, CreeperAction.STICKY);
        }

        @Override
        boolean allowed(Stage stage) {
            return true;
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return target != null && sight && distance < 28.0 && this.brain.isFedUp(target) ? URGENT : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(15.0);
            if (tick == 4) this.sound(SoundEvents.SLIME_SQUISH, 2.0F, 0.6F);
            if (tick != THROW || !(this.target instanceof Player player)) return;
            level.addFreshEntity(new StickyBomb(this.mob, player, this.at(BACK, UP)));
            this.brain.forgetBlocks();
            this.sound(SoundEvents.SLIME_JUMP, 2.0F, 0.6F);
            this.sound(SoundEvents.DISPENSER_LAUNCH, 1.5F, 0.6F);
        }
    }

    /** Contra quien se esconde detras de una pared. */
    static final class Drills extends CreeperAttack {
        private static final int FIRST = 24;
        private static final int EVERY = 12;

        Drills(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.DRILL, CreeperAction.DRILL);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return !sight && distance < 40.0 && this.brain.isHiding() ? 300 : 0;
        }

        @Override
        void start(ServerLevel level) {
            if (this.target == null) return;
            // Los pies del jugador viajan en la direccion: el cliente la engancha a los dos extremos
            Vfx.send(level, VfxType.SIGHT_LINE, this.mob.position(), new Vec3(this.target.getId(), 0.0, 0.0), 0.06F, Vfx.REDSTONE,
                    FIRST + EVERY * 2, this.mob);
            this.sound(SoundEvents.GRINDSTONE_USE, 2.0F, 0.6F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(12.0);
            if (this.target == null || tick < FIRST || (tick - FIRST) % EVERY != 0 || (tick - FIRST) / EVERY > 2) return;
            level.addFreshEntity(new CreeperDrill(this.mob, this.target, this.at(-0.3, UP + 0.2)));
            this.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.6F, 0.8F);
            Vfx.send(level, VfxType.MUZZLE, this.at(0.0, UP + 0.2), this.toTarget(), 1.0F, Vfx.LAVA, 1, null);
        }
    }

    static final class Drones extends CreeperAttack {
        private static final int FIRST = 16;
        private static final int EVERY = 7;

        private int count;

        Drones(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.DRONES, CreeperAction.DRONES);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance < 26.0 && sight ? 20 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.count = (Stage.isEnd(this.mob) ? 4 : 2) + this.mob.getRandom().nextInt(2);
            Vfx.send(level, VfxType.ROAR, this.at(0.0, 3.2), Vec3.ZERO, 3.0F, Vfx.REDSTONE, 24, this.mob);
            this.sound(SoundEvents.NOTE_BLOCK_BIT.value(), 2.0F, 1.4F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(8.0);
            int index = (tick - FIRST) / EVERY;
            if (this.target == null || tick < FIRST || (tick - FIRST) % EVERY != 0 || index >= this.count) return;
            level.addFreshEntity(new CreeperDrone(this.mob, this.target, this.at(BACK, UP + 0.4), index));
            this.sound(SoundEvents.PISTON_EXTEND, 1.2F, 1.6F);
        }
    }

    static final class Torches extends CreeperAttack {
        private static final int RELEASE = 12;

        Torches(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.TORCHES, CreeperAction.TORCHES);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return this.brain.phase() >= 2 && this.mob.getHealth() < this.mob.getMaxHealth() * 0.9F && distance > 3.0 ? 45 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(8.0);
            if (tick < RELEASE || (tick - RELEASE) % 4 != 0 || (tick - RELEASE) / 4 > 2) return;
            level.addFreshEntity(new RepairTorch(this.mob, this.at(BACK, UP), (tick - RELEASE) / 4));
            this.sound(SoundEvents.FLINTANDSTEEL_USE, 1.6F, 0.8F);
        }
    }
}
