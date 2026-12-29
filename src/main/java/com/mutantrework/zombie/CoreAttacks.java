package com.mutantrework.zombie;

import java.util.Set;
import java.util.HashSet;
import com.mutantrework.ModSounds;
import com.mutantrework.ReworkConfig;
import com.mutantrework.coop.Boon;
import com.mutantrework.entity.BusterShot;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ataques que solo tiene con el nucleo de energia del creeper. */
final class CoreAttacks {
    private CoreAttacks() {
    }

    /** Sustituye a las rocas: la mano izquierda se vuelve un canon que dispara a traves de todo el que encuentre. */
    static final class Buster extends ZombieAttack {
        private static final int CHARGE = 8;
        static final int FIRE = 30;
        private static final double SPEED = 1.7;
        /** Grados que se abren los disparos de los lados. */
        private static final float SPREAD = 13.0F;

        private double side = 1.0;

        Buster(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.BUSTER, ZombieAnimations.BUSTER);
        }

        @Override
        boolean allowed(Stage stage) {
            return stage == Stage.END;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            boolean far = distance > 10.0 || distance > 4.0 && !this.brain.isReachable();
            return Boon.CORE.in(this.mob) && far && distance < 44.0 ? 45 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.side = this.mob.getRandom().nextBoolean() ? 1.0 : -1.0;
            this.sound(SoundEvents.PISTON_EXTEND, 2.0F, 0.6F);
            this.sound(SoundEvents.ARMOR_EQUIP_NETHERITE, 2.0F, 0.8F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, FIRE - 5);
            if (tick % 10 == 1) RangedAttacks.advance(this.mob, this.brain, this.target, this.side);
            if (tick == CHARGE) {
                Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, (float) Math.min(this.mob.distanceTo(this.target) + 8.0, 44.0),
                        Vfx.CREEPER_CHARGED, FIRE - CHARGE, this.mob);
                this.sound(SoundEvents.BEACON_POWER_SELECT, 2.0F, 1.5F);
            }
            if (tick != FIRE) return;
            Vec3 left = new Vec3(this.dir.z, 0.0, -this.dir.x);
            Vec3 from = this.mob.position().add(this.dir.scale(1.6)).add(left.scale(0.9)).add(0.0, 2.0, 0.0);
            Vec3 way = this.target.getBoundingBox().getCenter().subtract(from);
            double slope = Mth.clamp(way.y / Math.max(2.0, Math.sqrt(way.horizontalDistanceSqr())), -1.5, 1.5);
            // El canon esta a un lado: apunta al sitio marcado, no en paralelo a el
            Vec3 flat = this.dir.scale(Math.max(4.0, this.mob.distanceTo(this.target))).subtract(this.dir.scale(1.6)).subtract(left.scale(0.9));
            Vec3 aim = new Vec3(flat.x, 0.0, flat.z).normalize().add(0.0, slope, 0.0).normalize();
            // Comparten a quien ya golpearon: de cerca no hacen el triple de dano
            Set<Integer> struck = new HashSet<>();
            int sides = ReworkConfig.BUSTER_SPREAD.get() ? 1 : 0;
            for (int i = -sides; i <= sides; i++) {
                level.addFreshEntity(new BusterShot(this.mob, from, aim.yRot(i * SPREAD * Mth.DEG_TO_RAD).scale(SPEED), struck));
            }
            Vfx.send(level, VfxType.MUZZLE, from.add(aim.scale(1.4)), aim, 3.4F, Vfx.CREEPER_CHARGED, 1, null);
            Vfx.send(level, VfxType.SHAKE, from, 2.2F, Vfx.CREEPER_CHARGED, 6);
            this.sound(ModSounds.BUSTER_SHOT.get(), 3.0F, 1.0F);
            this.brain.rocks++;
        }

        @Override
        void stop() {
            this.mob.getNavigation().stop();
        }
    }

    /** Vision termica: si el jugador se esconde tras una pared, le lanza el hacha a traves de ella hasta que salga. */
    static final class HeatAxe extends ZombieAttack {
        private static final int WARN = 8;
        private static final int THROW = 28;

        HeatAxe(MutantZombie mob, ZombieBrain brain) {
            super(mob, brain, ReworkConfig.HEAT_VISION, ZombieAnimations.AXE_THROW);
        }

        @Override
        boolean allowed(Stage stage) {
            return stage == Stage.END;
        }

        @Override
        boolean needsSight() {
            return false;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return Boon.CORE.in(this.mob) && this.brain.isHidden() && distance > 3.0 && distance < 40.0 && this.brain.hasAxe() ? 1000 : 0;
        }

        @Override
        void start(ServerLevel level) {
            Vfx.send(level, VfxType.SIGHT_LINE, this.mob.position(), new Vec3(this.target.getId(), 0.0, 0.0), 0.06F, Vfx.DANGER, THROW, this.mob);
            this.sound(SoundEvents.BEACON_ACTIVATE, 2.0F, 1.7F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.aim(tick, THROW - 4);
            if (tick == WARN) this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_GRUNT_SOUND_EVENT, 2.0F, 0.6F);
            if (tick != THROW) return;
            Vec3 from = this.mob.position().add(this.dir.x * 1.5, 2.4, this.dir.z * 1.5);
            ThrownAxe axe = new ThrownAxe(this.mob, from, this.dir, null).boomerang(this.target, null, ReworkConfig.HEAT_VISION);
            ZombieBrain.setGear(this.mob, Gear.AXE, false);
            level.addFreshEntity(axe);
            // Si el hacha se perdiera por el camino, el cerebro le da otra
            this.brain.lend(null, axe);
            this.sound(SoundEvents.TRIDENT_THROW, 3.0F, 0.5F);
        }
    }
}
