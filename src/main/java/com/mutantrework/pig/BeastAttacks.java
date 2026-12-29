package com.mutantrework.pig;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.RiderBolt;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ataques del propio cerdo arana, sea cual sea su jinete. */
final class BeastAttacks {
    private BeastAttacks() {
    }

    static final class Spit extends PigAttack {
        Spit(PigBrain brain) {
            super(brain, ReworkConfig.PIG_SPIT, PigAction.SPIT);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 4.0 && distance < 16.0 ? 4 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(25.0);
            if (tick != 11) return;
            Vec3 from = this.mob.getEyePosition().add(this.toTarget().scale(0.8));
            Vec3 goal = this.ahead(12.0);
            // Tiro con arco que llega en ese tiempo
            double time = Math.max(8.0, from.distanceTo(goal) / 0.9);
            Vec3 motion = goal.subtract(from).scale(1.0 / time).add(0.0, RiderBolt.SPIT_GRAVITY * (time + 1.0) * 0.5, 0.0);
            level.addFreshEntity(new RiderBolt(this.mob, RiderBolt.Kind.SPIT, from, motion, this.config.damage(1.0)));
            this.sound(SoundEvents.LLAMA_SPIT, 2.0F, 0.6F);
        }
    }

    static final class Stomp extends PigAttack {
        private Vec3 from = Vec3.ZERO;
        private Vec3 spot = Vec3.ZERO;

        Stomp(PigBrain brain) {
            super(brain, ReworkConfig.PIG_STOMP, PigAction.STOMP);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 4.0 && distance < 13.0 && this.onFloor() && target.onGround() ? 5 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < 10) {
                this.face(25.0);
                return;
            }
            if (tick == 10) {
                this.from = this.mob.position();
                this.spot = PigCombat.floor(this.target, this.ahead(12.0));
                Vfx.send(level, VfxType.MARK, this.spot, Vec3.ZERO, 3.0F, Vfx.DANGER, 21, this.mob);
                Vfx.send(level, VfxType.TRAIL, this.from, Vec3.ZERO, 0.9F, 0xF2F4F6, 1, this.mob);
                this.sound(SoundEvents.SPIDER_AMBIENT, 1.6F, 0.6F);
            }
            if (tick <= 31) {
                Vec3 next = arc(this.from, this.spot, 5.5, (tick - 10) / 21.0F);
                this.mob.setDeltaMovement(next.subtract(this.mob.position()));
                this.mob.resetFallDistance();
            }
            // Llega, o choca con algo antes
            if (tick >= 31 || tick > 20 && this.mob.onGround()) {
                this.mob.setDeltaMovement(Vec3.ZERO);
                slam(level, this, 4.0);
                this.brain.pause = 14;
                this.finish();
            }
        }
    }

    private static void slam(ServerLevel level, PigAttack attack, double radius) {
        Vec3 at = attack.mob.position();
        Vfx.slam(level, at, 0.0, 0.0, (float) radius, Vfx.DUST);
        attack.sound(SoundEvents.GENERIC_BIG_FALL, 2.0F, 0.6F);
        PigCombat.around(attack.mob, at.add(0.0, 0.4, 0.0), radius, living -> {
            double near = 1.0 - 0.5 * Math.min(1.0, living.distanceTo(attack.mob) / radius);
            PigCombat.hit(attack.mob, null, living, attack.config.damage(near), PigCombat.away(at, living, 0.8, 0.4));
        });
    }

    /** Sube al techo por una cuerda, camina de cabeza hasta quedar encima y se deja caer. */
    static final class Ambush extends PigAttack {
        private double roof;
        private int warnAt;
        private boolean dropped;

        Ambush(PigBrain brain) {
            super(brain, ReworkConfig.PIG_AMBUSH, PigAction.AMBUSH);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            if (!ReworkConfig.PIG_CLIMB.get() || distance > 12.0 || !this.onFloor()) return 0;
            this.roof = PigBrain.roof(this.mob, this.mob.position(), 12.0);
            // Encima del jugador tambien tiene que haber techo, y a una altura parecida
            double over = PigBrain.roof(this.mob, target.position(), 14.0);
            return this.roof > this.mob.getY() + 3.5 && Math.abs(over - this.roof) < 1.5 ? 9 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.warnAt = -1;
            this.dropped = false;
            this.state.mutantrework$set(ReworkedPig.HANGING, true);
            this.sound(SoundEvents.SPIDER_STEP, 2.0F, 0.6F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.dropped) {
                if (!this.mob.onGround() && tick < this.warnAt + 44) return;
                slam(level, this, 3.5);
                this.brain.pause = 16;
                this.finish();
                return;
            }
            if (this.state.mutantrework$surface() != Direction.UP) {
                double left = this.roof - this.mob.getY() - this.mob.getBbHeight();
                this.mob.setDeltaMovement(0.0, Math.min(0.45, left), 0.0);
                if (left < 0.1 || this.mob.verticalCollision && tick > 4) {
                    this.state.mutantrework$set(ReworkedPig.HANGING, false);
                    this.state.mutantrework$setSurface(Direction.UP);
                } else if (tick > 40) {
                    this.finish();
                }
                return;
            }
            Vec3 way = this.target.position().subtract(this.mob.position());
            double flat = way.horizontalDistance();
            if (this.warnAt < 0) {
                this.state.mutantrework$setWish(flat < 0.4 ? Vec3.ZERO : new Vec3(way.x / flat, 0.0, way.z / flat));
                if (flat > 1.2 && tick < 90) return;
                this.warnAt = tick;
                this.state.mutantrework$setWish(Vec3.ZERO);
                Vec3 below = PigCombat.floor(this.mob, new Vec3(this.mob.getX(), this.target.getY() + 0.5, this.mob.getZ()));
                Vfx.send(level, VfxType.PEBBLES, this.mob.position(), below.subtract(this.mob.position()), 3.5F, Vfx.DANGER, 14, this.mob);
                this.sound(SoundEvents.GRAVEL_BREAK, 1.6F, 0.8F);
                return;
            }
            if (tick < this.warnAt + 14) return;
            PigCrawler.drop(this.mob);
            this.mob.setDeltaMovement(0.0, -0.9, 0.0);
            this.dropped = true;
            this.sound(SoundEvents.SPIDER_HURT, 1.6F, 0.6F);
        }

        @Override
        void stop() {
            this.state.mutantrework$set(ReworkedPig.HANGING, false);
            this.state.mutantrework$setWish(Vec3.ZERO);
            if (this.state.mutantrework$surface() == Direction.UP) PigCrawler.drop(this.mob);
        }
    }

    static final class Tusk extends PigAttack {
        Tusk(PigBrain brain) {
            super(brain, ReworkConfig.PIG_TUSK, PigAction.TUSK);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance < 2.8 ? 10 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < 9) this.face(25.0);
            if (tick != 10) return;
            Vec3 way = this.toTarget();
            Vec3 at = this.mob.position().add(way.scale(1.5)).add(0.0, 0.7, 0.0);
            Vfx.send(level, VfxType.HOOK, at, way, 1.7F, 0xF6F8FA, 9, null);
            this.sound(SoundEvents.HOGLIN_ATTACK, 1.6F, 1.0F);
            PigCombat.around(this.mob, at, 1.6, living ->
                    PigCombat.hit(this.mob, null, living, this.config.damage(1.0), way.scale(0.25).add(0.0, 0.85, 0.0)));
        }
    }

    static final class Silk extends PigAttack {
        private boolean cut;

        Silk(PigBrain brain) {
            super(brain, ReworkConfig.PIG_SILK, PigAction.SILK);
        }

        @Override
        int weight(LivingEntity target, double distance, boolean sight) {
            return sight && distance > 6.0 && distance < 16.0 ? 4 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(20.0);
            if (tick < 8 || this.cut) return;
            if (tick == 8) {
                if (!this.mob.hasLineOfSight(this.target)) {
                    this.finish();
                    return;
                }
                Vfx.send(level, VfxType.SILK, this.mob.position(), new Vec3(this.target.getId(), 0.0, 0.0), 0.09F, 0xF4F4F0, 31, this.mob);
                this.sound(SoundEvents.FISHING_BOBBER_THROW, 1.8F, 0.7F);
                PigCombat.hit(this.mob, null, this.target, this.config.damage(1.0), Vec3.ZERO);
                return;
            }
            boolean blade = this.target.getMainHandItem().is(ItemTags.SWORDS) || this.target.getMainHandItem().is(ItemTags.AXES);
            if (blade && this.target.swinging) {
                this.cut = true;
                Vec3 way = this.target.position().subtract(this.mob.position());
                Vfx.send(level, VfxType.SILK_CUT, this.target.getBoundingBox().getCenter().subtract(way.scale(0.15)), way, 1.0F, 0xF4F4F0, 14, this.mob);
                this.sound(SoundEvents.SHEEP_SHEAR, 1.6F, 1.2F);
                this.finish();
                return;
            }
            double distance = this.mob.distanceTo(this.target);
            if (distance < 2.5 || tick > 38) {
                this.finish();
                return;
            }
            double pull = 0.16 * (1.0 - Math.min(1.0, ZombieCombat.resistance(this.target)));
            Vec3 way = this.toTarget().scale(-pull);
            Vec3 motion = this.target.getDeltaMovement();
            if (motion.horizontalDistance() > 0.55) return;
            this.target.setDeltaMovement(motion.add(way.x, this.target.onGround() && tick % 8 == 0 ? 0.12 : 0.0, way.z));
            this.target.hurtMarked = true;
        }

        @Override
        void start(ServerLevel level) {
            this.cut = false;
        }
    }
}
