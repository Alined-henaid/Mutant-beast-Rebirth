package com.mutantrework.pig;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.entity.PigTrap;
import com.mutantrework.entity.RiderBolt;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ataques de los tres jinetes. */
final class RiderAttacks {
    private RiderAttacks() {
    }

    private static void shoot(ServerLevel level, SpiderPig mob, RiderBolt.Kind kind, Vec3 from, Vec3 motion, float damage) {
        level.addFreshEntity(new RiderBolt(mob, kind, from, motion, damage));
        Vfx.send(level, VfxType.MUZZLE, from, motion.normalize(), 0.5F, kind == RiderBolt.Kind.HEAVY ? Vfx.DANGER : PigCombat.ORANGE, 1, null);
        mob.playSound(SoundEvents.CROSSBOW_SHOOT, 1.6F, kind == RiderBolt.Kind.HEAVY ? 0.6F : 1.0F);
    }

    /** Tambien lo usa la caceria. */
    static void shootMarker(ServerLevel level, SpiderPig mob, LivingEntity target) {
        PigHunter rider = ReworkedPig.of(mob).mutantrework$hunter();
        Vec3 from = (rider == null ? mob : rider).getEyePosition().subtract(0.0, 0.3, 0.0);
        Vec3 way = SkeletonCombat.aim(from, target.getBoundingBox().getCenter(), mob);
        shoot(level, mob, RiderBolt.Kind.MARKER, from.add(way.scale(0.7)), way.scale(2.6), ReworkConfig.PIG_MARK.damage(1.0));
    }

    // --- Tirador ---

    static final class Mark extends PigAttack {
        Mark(PigBrain brain) {
            super(brain, ReworkConfig.PIG_MARK, PigAction.MARK);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 5.0 && !target.hasEffect(PigRegistry.WOUND) ? 8 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(30.0);
            if (tick == 10) shootMarker(level, this.mob, this.target);
        }
    }

    static final class Rain extends PigAttack {
        private final List<Vec3> spots = new ArrayList<>();

        Rain(PigBrain brain) {
            super(brain, ReworkConfig.PIG_RAIN, PigAction.RAIN);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return distance > 5.0 && distance < 32.0 && target.onGround() ? 5 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(12.0);
            if (tick == 12) {
                Vec3 up = this.mob.position().add(0.0, 2.6, 0.0);
                Vfx.send(level, VfxType.MUZZLE, up, new Vec3(0.0, 1.0, 0.0), 0.9F, PigCombat.ORANGE, 1, null);
                this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.8F);
                this.spots.clear();
                Vec3 center = this.ahead(12.0);
                for (int i = 0; i < 9; i++) {
                    double radius = i == 0 ? 0.0 : 1.6 + (i % 3) * 1.4;
                    Vec3 way = Vec3.directionFromRotation(0.0F, i * 137.5F).scale(radius);
                    Vec3 spot = PigCombat.floor(this.target, center.add(way));
                    this.spots.add(spot);
                    Vfx.send(level, VfxType.MARK, spot, Vec3.ZERO, 1.0F, PigCombat.ORANGE, 27 + i, this.mob);
                }
            }
            if (tick < 30 || tick - 30 >= this.spots.size()) return;
            Vec3 spot = this.spots.get(tick - 30);
            // Bajo techo salen de el
            Vec3 roof = level.clip(new ClipContext(spot.add(0.0, 0.5, 0.0), spot.add(0.0, 18.0, 0.0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this.mob)).getLocation();
            double fall = Math.max(1.0, roof.y - spot.y - 0.3);
            level.addFreshEntity(new RiderBolt(this.mob, RiderBolt.Kind.RAIN, spot.add(0.0, fall, 0.0), new Vec3(0.0, -fall / 9.0, 0.0), this.config.damage(1.0)));
        }

        @Override
        void stop() {
            this.spots.clear();
        }
    }

    static final class Charged extends PigAttack {
        private Vec3 way = Vec3.ZERO;

        Charged(PigBrain brain) {
            super(brain, ReworkConfig.PIG_CHARGED, PigAction.CHARGED);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 8.0 ? 6 : 0;
        }

        @Override
        void start(ServerLevel level) {
            PigHunter rider = this.brain.rider();
            if (rider != null) {
                Vfx.send(level, VfxType.SIGHT_LINE, rider.position(), new Vec3(this.target.getId(), 0.0, 0.0), 0.05F, Vfx.REDSTONE, 30, rider);
            }
            this.sound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.6F, 0.6F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(30.0);
            // La punteria queda fija un instante antes: moverse a tiempo la esquiva
            if (tick == 26) this.way = this.aim(this.muzzle());
            if (tick != 30) return;
            Vec3 from = this.muzzle();
            shoot(level, this.mob, RiderBolt.Kind.HEAVY, from, this.way.scale(4.5), this.config.damage(1.0));
            for (int i = 1; i <= 3; i++) Vfx.send(level, VfxType.PIERCE, from.add(this.way.scale(i * 2.5)), this.way, 0.3F + i * 0.1F, 0xF2F4F6, 8 + i, null);
        }
    }

    static final class Explosive extends PigAttack {
        Explosive(PigBrain brain) {
            super(brain, ReworkConfig.PIG_EXPLOSIVE, PigAction.EXPLOSIVE);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 6.0 ? 5 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(30.0);
            if (tick != 12) return;
            Vec3 from = this.muzzle();
            Vec3 way = SkeletonCombat.aim(from, PigCombat.floor(this.target, this.ahead(8.0)), this.mob);
            shoot(level, this.mob, RiderBolt.Kind.EXPLOSIVE, from, way.scale(1.9), this.config.damage(1.0));
        }
    }

    static final class Bounce extends PigAttack {
        Bounce(PigBrain brain) {
            super(brain, ReworkConfig.PIG_BOUNCE, PigAction.BOUNCE);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 4.0 ? 6 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(30.0);
            if (tick != 12) return;
            Vec3 from = this.muzzle();
            shoot(level, this.mob, RiderBolt.Kind.BOUNCE, from, this.aim(from).scale(1.7), this.config.damage(1.0));
        }
    }

    // --- Trampero ---

    static final class Jaws extends PigAttack {
        Jaws(PigBrain brain) {
            super(brain, ReworkConfig.PIG_TRAP, PigAction.TRAP);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return distance < 20.0 && this.brain.countTraps() < 6 ? 7 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(20.0);
            if (tick != 10) return;
            float yaw = this.mob.getRandom().nextFloat() * 360.0F;
            for (int i = 0; i < 3; i++) {
                Vec3 spot = this.ahead(16.0).add(Vec3.directionFromRotation(0.0F, yaw + i * 120.0F).scale(2.4));
                PigTrap.jaw(level, this.mob, PigCombat.floor(this.target, spot));
            }
            this.sound(SoundEvents.CHAIN_PLACE, 1.4F, 0.8F);
        }
    }

    static final class Log extends PigAttack {
        Log(PigBrain brain) {
            super(brain, ReworkConfig.PIG_LOG, PigAction.LOG);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 4.0 && distance < 20.0 && target.onGround() ? 5 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(20.0);
            if (tick != 12) return;
            // El hilo queda entre los dos, cortando el paso
            Vec3 way = this.toTarget();
            Vec3 spot = PigCombat.floor(this.target, this.target.position().subtract(way.scale(Math.min(3.0, this.mob.distanceTo(this.target) * 0.5))));
            level.addFreshEntity(PigTrap.log(this.mob, spot, way));
            this.sound(SoundEvents.LEASH_KNOT_PLACE, 1.6F, 0.7F);
        }
    }

    static final class Cage extends PigAttack {
        private Vec3 from = Vec3.ZERO;
        private Vec3 way = Vec3.ZERO;
        private final Vec3[] spots = new Vec3[9];
        private final Set<LivingEntity> hurt = new HashSet<>();

        Cage(PigBrain brain) {
            super(brain, ReworkConfig.PIG_CAGE, PigAction.CAGE);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return distance < 11.0 && target.onGround() && this.onFloor() ? 7 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < 6) {
                this.face(30.0);
                return;
            }
            if (tick == 6) {
                this.from = this.mob.position();
                this.way = this.toTarget();
                this.hurt.clear();
                this.sound(SoundEvents.BONE_BLOCK_BREAK, 1.6F, 0.6F);
            }
            int crack = tick - 6;
            if (crack < this.spots.length) {
                Vec3 spot = PigCombat.floor(this.mob, this.from.add(this.way.scale(1.8 + crack * 1.25)));
                this.spots[crack] = spot;
                Vfx.send(level, VfxType.CRACK, spot, 0.8F, Vfx.SKELETON, 1);
            }
            int spike = crack - 8;
            if (spike < 0 || spike >= this.spots.length || this.spots[spike] == null) return;
            Vec3 spot = this.spots[spike];
            Vfx.send(level, VfxType.SPIKE, spot, this.way, 1.5F, Vfx.SKELETON, 24, null);
            level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.BONE_BLOCK_PLACE, this.mob.getSoundSource(), 1.4F, 0.7F);
            PigCombat.around(this.mob, spot.add(0.0, 0.4, 0.0), 0.9, living -> {
                if (this.hurt.add(living)) PigCombat.hit(this.mob, null, living, this.config.damage(1.0), new Vec3(0.0, 0.35, 0.0));
            });
        }
    }

    // --- Embestidor ---

    static final class Lance extends PigAttack {
        private Vec3 way = Vec3.ZERO;
        private final Set<LivingEntity> hurt = new HashSet<>();

        Lance(PigBrain brain) {
            super(brain, ReworkConfig.PIG_LANCE, PigAction.LANCE);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 4.0 && distance < 18.0 && this.onFloor() && Math.abs(target.getY() - this.mob.getY()) < 2.5 ? 8 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.way = this.toTarget();
            this.hurt.clear();
            Vfx.send(level, VfxType.LINE, this.mob.position(), this.way.scale(18.0), 1.2F, Vfx.DANGER, 16, this.mob);
            this.sound(SoundEvents.PIG_AMBIENT, 2.0F, 0.5F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.brain.face(this.mob.position().add(this.way), 30.0F);
            if (tick < 16) {
                if (tick % 4 == 0) Vfx.send(level, VfxType.SMOKE_BURST, this.mob.position().subtract(this.way), 0.8F, Vfx.DUST, 1);
                return;
            }
            if (tick == 16) {
                Vfx.send(level, VfxType.DASH, this.mob.position(), this.way, 1.2F, 0xF2F4F6, 26, this.mob);
                this.sound(SoundEvents.RAVAGER_ATTACK, 1.6F, 1.1F);
            }
            if (tick > 42) {
                this.finish();
                return;
            }
            Vec3 speed = this.way.scale(0.72);
            this.mob.setDeltaMovement(speed.x, this.mob.getDeltaMovement().y, speed.z);
            Vec3 tip = this.mob.position().add(this.way.scale(1.6)).add(0.0, 0.8, 0.0);
            PigCombat.around(this.mob, tip, 1.3, living -> {
                if (!this.hurt.add(living)) return;
                if (PigCombat.hit(this.mob, null, living, this.config.damage(1.0), this.way.scale(1.3).add(0.0, 0.35, 0.0))) {
                    Vfx.send(level, VfxType.CLASH, living.getBoundingBox().getCenter(), 1.2F, 0xF2F4F6, 7);
                }
            });
            if (this.mob.horizontalCollision && tick > 18) {
                Vfx.send(level, VfxType.CRACK, this.mob.position().add(this.way), 1.6F, Vfx.DUST, 1);
                Vfx.send(level, VfxType.SMOKE_BURST, tip, 1.6F, Vfx.DUST, 1);
                this.brain.stun(level);
            }
        }
    }

    static final class Sweep extends PigAttack {
        Sweep(PigBrain brain) {
            super(brain, ReworkConfig.PIG_SWEEP, PigAction.SWEEP);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return distance < 4.0 ? 9 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick == 2) Vfx.warning(level, this.mob.position(), 4.0F, 9, this.mob);
            if (tick != 11) return;
            Vec3 center = this.mob.position().add(0.0, 0.9, 0.0);
            Vfx.send(level, VfxType.SWEEP, center, Vec3.ZERO, 4.0F, PigCombat.ORANGE, 11, this.mob);
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.7F);
            PigCombat.around(this.mob, center, 4.0, living ->
                    PigCombat.hit(this.mob, null, living, this.config.damage(1.0), PigCombat.away(this.mob.position(), living, 1.1, 0.35)));
        }
    }

    /** Salta de su cerdo y vuelve. En el aire siguen compartiendo la vida. */
    static final class Relay extends PigAttack {
        private Vec3 from = Vec3.ZERO;
        private Vec3 spot = Vec3.ZERO;
        private PigHunter rider;

        Relay(PigBrain brain) {
            super(brain, ReworkConfig.PIG_RELAY, PigAction.RELAY);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 3.0 && distance < 11.0 && this.onFloor() && this.brain.rider() != null ? 6 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < 6) this.face(30.0);
            if (tick == 6) {
                this.rider = this.brain.rider();
                if (this.rider == null) {
                    this.finish();
                    return;
                }
                this.rider.leapFrom(this.mob);
                this.from = this.rider.position();
                this.spot = PigCombat.floor(this.target, this.ahead(10.0));
                Vfx.send(level, VfxType.MARK, this.spot, Vec3.ZERO, 2.4F, Vfx.DANGER, 18, this.mob);
                Vfx.send(level, VfxType.PIERCE, this.from, new Vec3(0.0, 1.0, 0.0), 0.7F, 0xF2F4F6, 9, null);
                Vfx.send(level, VfxType.TRAIL, this.from, Vec3.ZERO, 0.5F, 0xF2F4F6, 1, this.rider);
                this.sound(SoundEvents.SKELETON_STEP, 2.0F, 0.6F);
            }
            if (this.rider == null || tick < 6) return;
            if (tick <= 24) {
                this.rider.glide(arc(this.from, this.spot, 5.0, (tick - 6) / 18.0F), this.spot);
                if (tick == 24) {
                    Vfx.slam(level, this.spot, 0.0, 0.0, 2.2F, Vfx.DUST);
                    this.sound(SoundEvents.PLAYER_ATTACK_CRIT, 2.0F, 0.6F);
                    PigCombat.around(this.mob, this.spot.add(0.0, 0.5, 0.0), 2.4, living ->
                            PigCombat.hit(this.mob, null, living, this.config.damage(1.0), PigCombat.away(this.spot, living, 0.6, 0.4)));
                }
            } else if (tick > 28 && tick < 42) {
                Vec3 seat = this.mob.position().add(0.0, 0.9, 0.0);
                this.rider.glide(arc(this.spot, seat, 2.5, (tick - 28) / 13.0F), seat);
            } else if (tick >= 42) {
                this.finish();
            }
        }

        @Override
        void stop() {
            if (this.rider != null) this.rider.returnTo(this.mob);
            this.rider = null;
        }
    }
}
