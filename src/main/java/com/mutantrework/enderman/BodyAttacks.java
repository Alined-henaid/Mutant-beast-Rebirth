package com.mutantrework.enderman;

import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Ataques que hace con su propio cuerpo. */
final class BodyAttacks {
    private BodyAttacks() {
    }

    /** Salida del agujero negro. No es un ataque, pero nada debe interrumpirla. */
    static final class Emerge extends EndermanAttack {
        Emerge(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, null, EndermanAction.EMERGE);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return this.brain.isEmerging() ? URGENT : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(12.0);
        }

        @Override
        void stop() {
            this.brain.emerged();
        }
    }

    static final class Fist extends EndermanAttack {
        private static final double REACH = 5.2;

        Fist(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.VOID_FIST, EndermanAction.FIST);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance < 4.6 && sight ? 45 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(SoundEvents.LAVA_POP, 2.0F, 0.6F);
            this.sound(SoundEvents.LAVA_AMBIENT, 1.5F, 1.4F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < EndermanAction.FIST_HIT - 3) this.face(25.0);
            if (tick == EndermanAction.FIST_HIT - 2) this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.5F);
            if (tick != EndermanAction.FIST_HIT) return;
            Vec3 way = Vec3.directionFromRotation(0.0F, this.mob.yBodyRot);
            Vec3 point = this.at(2.8, 0.0, 1.0);
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(REACH, 1.0, REACH), other -> EndermanCombat.canHarm(this.mob, other))) {
                Vec3 flat = ZombieCombat.flat(this.mob.position(), living.position(), this.mob);
                if (this.mob.distanceTo(living) > REACH || flat.dot(way) < 0.45 || !this.mob.hasLineOfSight(living)) continue;
                EndermanCombat.hit(this.mob, living, ReworkConfig.VOID_FIST.damage(1.0), flat.scale(0.8).add(0.0, 0.25, 0.0));
                point = living.position().add(0.0, living.getBbHeight() * 0.5, 0.0);
            }
            Vfx.send(level, VfxType.LAVA_SPLASH, point, way, 1.4F, Vfx.VOID, 40, null);
            this.sound(SoundEvents.LAVA_EXTINGUISH, 0.8F, 0.6F);
            this.sound(SoundEvents.PLAYER_ATTACK_STRONG, 2.0F, 0.6F);
        }
    }

    /** Coge aire, se corta la imagen y grita. Los controles se invierten en cada cliente: ver client.enderman.RoarControls. */
    static final class Roar extends EndermanAttack {
        Roar(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.VOID_ROAR, EndermanAction.ROAR);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance < 12.0 && sight ? 16 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.sound(SoundEvents.WARDEN_AMBIENT, 2.0F, 0.5F);
            this.sound(SoundEvents.PORTAL_TRIGGER, 0.7F, 1.7F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(tick < EndermanAction.ROAR_CUT ? 10.0 : 2.0);
            if (tick == EndermanAction.ROAR_SCREAM) {
                this.sound(ModSoundEvents.ENTITY_MUTANT_ENDERMAN_SCREAM_SOUND_EVENT.value(), 5.0F, 0.7F);
                this.sound(SoundEvents.ENDERMAN_SCREAM, 4.0F, 0.5F);
                this.sound(SoundEvents.WARDEN_ROAR, 3.0F, 1.5F);
                Vfx.send(level, VfxType.VOID_CRACK, this.mob.position(), new Vec3(0.0, 1.0, 0.0), 8.0F, Vfx.ENDERMAN,
                        EndermanAction.ROAR_END - tick + 20, null);
                Vfx.send(level, VfxType.SMOKE_BURST, this.mob.position(), 5.0F, Vfx.DUST, 1);
            }
            int scream = tick - EndermanAction.ROAR_SCREAM;
            if (scream >= 0 && tick < EndermanAction.ROAR_END - 4 && scream % EndermanAction.ROAR_WAVE == 0) this.wave(level);
            if (tick == EndermanAction.ROAR_END) {
                this.sound(SoundEvents.GLASS_BREAK, 1.5F, 0.5F);
                Vfx.send(level, VfxType.CLOAK, this.at(1.6, 0.0, 3.6), 1.2F, Vfx.ENDERMAN, 1);
            }
            if (tick == EndermanAction.ROAR_END + 6) this.sound(SoundEvents.RAVAGER_AMBIENT, 1.5F, 0.6F);
        }

        private void wave(ServerLevel level) {
            Vfx.send(level, VfxType.ROAR_WAVE, this.mob.position().add(0.0, 2.6, 0.0), (float) EndermanAction.ROAR_REACH, Vfx.ENDERMAN, 22);
            this.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 0.5F);
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(10.0), other -> EndermanCombat.canHarm(this.mob, other))) {
                if (this.mob.distanceTo(living) > 10.0 || ReworkConfig.VOID_ROAR.damage(1.0) <= 0.0F) continue;
                EndermanCombat.hit(this.mob, living, ReworkConfig.VOID_ROAR.damage(1.0),
                        ZombieCombat.flat(this.mob.position(), living.position(), this.mob).scale(0.35));
            }
        }
    }
}
