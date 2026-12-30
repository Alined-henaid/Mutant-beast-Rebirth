package com.mutantrework.skeleton;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.Harpoon;
import com.mutantrework.entity.NetTrap;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Golpe de mano, red y arpon. */
final class CloseAttacks {
    private CloseAttacks() {
    }

    static final class Strike extends SkeletonAttack {
        Strike(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.HAND_STRIKE, SkeletonAnimations.STRIKE);
        }

        @Override
        boolean needsGround() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return distance < 4.0 && Math.abs(target.getY() - this.mob.getY()) < 3.0 ? 120 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.track(tick, 8, 0.0);
            if (tick == 9) this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F);
            if (tick != 11) return;
            Vec3 facing = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
            Vec3 way = ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
            if (!SkeletonCombat.canHarm(this.mob, this.target) || this.mob.distanceTo(this.target) > 4.3
                    || facing.dot(way) < 0.4 || !this.mob.hasLineOfSight(this.target)) return;
            if (SkeletonCombat.hit(this.mob, null, this.target, this.config.damage(1.0), way.scale(0.45).add(0.0, 0.2, 0.0))
                    && this.target instanceof ServerPlayer) {
                this.brain.countStrike();
            }
            this.sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.5F, 0.7F);
        }
    }

    /** Agarra al jugador, lo levanta y lo dispara envuelto en una red contra lo que tenga delante. */
    static final class Net extends SkeletonAttack {
        private static final int GRAB = 12;
        private static final int FIRE = 28;
        private boolean holding;

        Net(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.NET, SkeletonAnimations.NET);
        }

        @Override
        boolean needsGround() {
            return true;
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.wantsGrab() && target instanceof ServerPlayer && distance < 4.5 ? 4000 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.holding = false;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (!this.holding) this.track(tick, GRAB - 3, 0.0);
            if (tick == 3) this.sound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.5F, 0.6F);
            if (tick < GRAB || !(this.target instanceof ServerPlayer player)) return;
            if (tick == GRAB) {
                this.brain.forgetStrikes();
                Vec3 facing = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
                Vec3 way = ZombieCombat.flat(this.mob.position(), player.position(), this.mob);
                this.holding = SkeletonCombat.canHarm(this.mob, player) && this.mob.distanceTo(player) < 4.2 && facing.dot(way) > 0.3
                        && this.mob.hasLineOfSight(player);
                if (!this.holding) return; // retrocedio a tiempo
                player.stopRiding();
                player.stopUsingItem();
                this.sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 2.0F, 0.6F);
            }
            if (!this.holding) return;
            if (!SkeletonCombat.canHarm(this.mob, player) || player.level() != level || this.mob.distanceTo(player) > 7.0) {
                this.holding = false;
                return;
            }
            Vec3 dir = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
            if (tick < FIRE) {
                Vec3 hand = this.mob.position().add(dir.scale(1.7)).add(0.0, 1.3, 0.0);
                Vec3 pull = hand.subtract(player.position()).scale(0.45);
                player.setDeltaMovement(pull.lengthSqr() > 1.0 ? pull.scale(1.0 / pull.length()) : pull);
                player.hurtMarked = true;
                player.resetFallDistance();
                return;
            }
            this.holding = false;
            this.fire(level, player, dir);
        }

        private void fire(ServerLevel level, ServerPlayer player, Vec3 dir) {
            Vec3 center = player.getBoundingBox().getCenter();
            BlockHitResult wall = level.clip(new ClipContext(center, center.add(dir.scale(8.0)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 pin = null;
            Direction face = Direction.UP;
            if (wall.getType() == HitResult.Type.BLOCK && wall.getDirection().getAxis().isHorizontal()) {
                face = wall.getDirection();
                Vec3 spot = wall.getLocation().add(face.getStepX() * 0.32, -player.getBbHeight() * 0.5, face.getStepZ() * 0.32);
                if (fits(level, player, spot)) pin = spot;
            }
            for (double reach = 5.0; pin == null && reach >= 0.0; reach -= 1.0) {
                face = Direction.UP;
                Vec3 spot = player.position().add(dir.scale(reach));
                if (!SkeletonCombat.isOpen(level, center, spot.add(0.0, 1.0, 0.0), player)) continue;
                double ground = ZombieCombat.ground(level, spot.x, spot.y, spot.z, 1, 8);
                if (Double.isNaN(ground)) continue;
                spot = new Vec3(spot.x, ground, spot.z);
                if (fits(level, player, spot)) pin = spot;
            }
            if (pin == null) return; // sobre el vacio: solo lo suelta
            NetTrap net = new NetTrap(this.mob, player, pin, face);
            this.brain.setNet(net);
            level.addFreshEntity(net);
            this.flash(level, center, 1.2F, Vfx.SKELETON);
            this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.5F);
            this.sound(SoundEvents.DISPENSER_LAUNCH, 2.0F, 0.6F);
        }

        private static boolean fits(ServerLevel level, ServerPlayer player, Vec3 spot) {
            return level.noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())).deflate(0.02));
        }
    }

    /** Arpon al escudo. Si lo arranca, lo parte de un pisoton. */
    static final class Hook extends SkeletonAttack {
        private Harpoon harpoon;

        Hook(MutantSkeleton mob, SkeletonBrain brain) {
            super(mob, brain, ReworkConfig.HARPOON, SkeletonAnimations.HARPOON);
        }

        @Override
        int weight(LivingEntity target, double distance) {
            return this.brain.isShielding() && distance > 2.0 && distance < 18.0 ? 4000 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.harpoon = null;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (this.animation() == SkeletonAnimations.STOMP) {
                this.mob.getLookControl().setLookAt(this.harpoon.getX(), this.harpoon.getY(), this.harpoon.getZ(), 10.0F, 40.0F);
                if (tick == 14) {
                    Vfx.slam(level, this.harpoon.position(), 0.0, 0.0, 1.6F, Vfx.SKELETON);
                    this.harpoon.crush(level);
                    this.sound(SoundEvents.BONE_BLOCK_BREAK, 1.5F, 0.6F);
                }
                return;
            }
            this.track(tick, 13, 2.0);
            if (tick == 2) this.sound(SoundEvents.CHAIN_PLACE, 2.0F, 0.6F);
            if (tick == 8) this.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 2.0F, 0.5F);
            if (tick == 16) {
                this.brain.forgetShield();
                Vec3 pos = this.muzzle();
                this.harpoon = new Harpoon(this.mob, pos, SkeletonCombat.aim(pos, this.aim, this.mob).scale(1.8));
                level.addFreshEntity(this.harpoon);
                this.flash(level, pos, 1.0F, Vfx.SKELETON);
                this.sound(SoundEvents.CROSSBOW_SHOOT, 2.0F, 0.5F);
                this.sound(SoundEvents.TRIDENT_THROW.value(), 1.5F, 0.6F);
            } else if (this.harpoon != null) {
                if (this.harpoon.hasLanded()) this.play(SkeletonAnimations.STOMP);
                else if (this.harpoon.isRemoved()) this.finish();
            }
        }

        @Override
        void stop() {
            if (this.harpoon != null) this.harpoon.letGo();
            this.harpoon = null;
        }
    }
}
