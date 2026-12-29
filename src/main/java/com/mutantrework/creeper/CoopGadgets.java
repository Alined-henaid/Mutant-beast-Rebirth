package com.mutantrework.creeper;

import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import com.mutantrework.zombie.ZombieCombat;
import com.mutantrework.entity.CreeperHead;
import com.mutantrework.entity.CrossbowDrone;
import com.mutantrework.ReworkConfig;
import com.mutantrework.coop.Allies;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.entity.GiftDrone;
import com.mutantrework.entity.RepairTorch;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Lo que el creeper saca de la espalda para ayudar a los otros mutantes. */
final class CoopGadgets {
    private static final double BACK = -0.9;
    private static final double UP = 2.7;

    private CoopGadgets() {
    }

    /** Un dron con una mejora para quien le falte. */
    static final class Gifts extends CreeperAttack {
        private static final int FIRST = 16;
        private static final int EVERY = 7;
        private static final int REST = 240;

        private int giftAt = 100;
        private GiftDrone.Gift gift = GiftDrone.Gift.SPARK;
        @Nullable
        private LivingEntity friend;

        Gifts(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, null, CreeperAction.DRONES);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            if (this.mob.tickCount < this.giftAt || distance < 5.0) return 0;
            Allies allies = this.brain.allies;
            return this.offer(GiftDrone.Gift.CORE, allies.zombie()) || this.offer(GiftDrone.Gift.CLOAK, allies.skeleton())
                    || this.offer(GiftDrone.Gift.BOOTS, allies.skeleton())
                    || this.mob.tickCount >= this.sparkAt && this.offer(GiftDrone.Gift.SPARK, allies.enderman()) ? 90 : 0;
        }

        private int sparkAt;

        private boolean offer(GiftDrone.Gift gift, @Nullable LivingEntity friend) {
            if (friend == null || !gift.isEnabled() || !gift.isWanted(friend)) return false;
            this.gift = gift;
            this.friend = friend;
            return true;
        }

        @Override
        void start(ServerLevel level) {
            Vfx.send(level, VfxType.ROAR, this.at(0.0, 3.2), Vec3.ZERO, 2.0F, Vfx.CREEPER_CHARGED, 24, this.mob);
            this.sound(SoundEvents.NOTE_BLOCK_BIT.value(), 2.0F, 1.7F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(8.0);
            int index = (tick - FIRST) / EVERY;
            // La capa la escanean entre tres
            if (this.friend == null || tick < FIRST || (tick - FIRST) % EVERY != 0 || index >= (this.gift == GiftDrone.Gift.CLOAK ? 3 : 1)) return;
            level.addFreshEntity(new GiftDrone(this.mob, this.friend, this.gift, this.at(BACK, UP), index));
            this.sound(SoundEvents.PISTON_EXTEND, 1.2F, 1.6F);
        }

        @Override
        void stop() {
            this.giftAt = this.mob.tickCount + REST;
            if (this.gift == GiftDrone.Gift.SPARK) this.sparkAt = this.mob.tickCount + ReworkConfig.ELECTRIC_KINESIS.cooldown().get();
            this.friend = null;
        }
    }

    /** Dos ballestas voladoras que acompanan al esqueleto y disparan con su rafaga. */
    static final class Crossbows extends CreeperAttack {
        private static final int FIRST = 16;

        private final CrossbowDrone[] drones = new CrossbowDrone[2];

        Crossbows(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.CROSSBOW_DRONES, CreeperAction.DRONES);
        }

        private boolean isMissing(int index) {
            return this.drones[index] == null || this.drones[index].isRemoved();
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance > 5.0 && this.brain.allies.skeleton() != null && (this.isMissing(0) || this.isMissing(1)) ? 70 : 0;
        }

        @Override
        void start(ServerLevel level) {
            Vfx.send(level, VfxType.ROAR, this.at(0.0, 3.2), Vec3.ZERO, 2.0F, Vfx.REDSTONE, 24, this.mob);
            this.sound(SoundEvents.CROSSBOW_LOADING_START.value(), 2.0F, 0.8F);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(8.0);
            int index = tick - FIRST == 0 ? 0 : tick - FIRST == 10 ? 1 : -1;
            MutantSkeleton friend = this.brain.allies.skeleton();
            if (index < 0 || friend == null || !this.isMissing(index)) return;
            this.drones[index] = new CrossbowDrone(this.mob, friend, this.at(BACK, UP), index);
            level.addFreshEntity(this.drones[index]);
            this.sound(SoundEvents.PISTON_EXTEND, 1.2F, 1.3F);
        }
    }

    /** Se quita la cabeza, la clava cerca del jugador y ella sigue lanzando TNT. */
    static final class HeadThrow extends CreeperAttack {
        HeadThrow(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.HEAD_THROW, CreeperAction.HEAD_OFF);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return this.brain.phase() >= 2 && !this.brain.isHeadless() && this.brain.allies.skeleton() != null
                    && distance > 6.0 && distance < 24.0 && sight ? 40 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            if (tick < CreeperAction.HEAD_RELEASE) this.face(12.0);
            if (tick == 6) this.sound(SoundEvents.PISTON_CONTRACT, 2.0F, 0.6F);
            if (tick == 14) {
                this.sound(SoundEvents.COPPER_BREAK, 2.0F, 0.6F);
                Vfx.send(level, VfxType.ELECTRIC, this.mob.position(), Vec3.ZERO, 0.8F, Vfx.REDSTONE, 14, this.mob);
            }
            if (tick != CreeperAction.HEAD_RELEASE || this.target == null) return;
            // Cae a un lado del objetivo, no encima
            Vec3 dir = this.toTarget();
            double side = this.mob.getRandom().nextBoolean() ? 4.0 : -4.0;
            Vec3 goal = this.target.position().subtract(dir.scale(3.0)).add(-dir.z * side, 0.0, dir.x * side);
            double ground = ZombieCombat.ground(level, goal.x, goal.y, goal.z, 3, 6);
            if (!Double.isNaN(ground)) goal = new Vec3(goal.x, ground, goal.z);
            CreeperHead head = new CreeperHead(this.mob, this.at(0.6, 3.0), goal);
            level.addFreshEntity(head);
            this.brain.throwHead(head);
            this.sound(SoundEvents.PISTON_EXTEND, 2.0F, 0.8F);
            this.sound(SoundEvents.TNT_PRIMED, 1.5F, 0.6F);
        }
    }

    /** Antorchas moradas que curan al Enderman mientras nada puede herirlo. */
    static final class FriendTorches extends CreeperAttack {
        private static final int RELEASE = 12;

        FriendTorches(MutantCreeper mob, CreeperBrain brain) {
            super(mob, brain, ReworkConfig.FRIEND_TORCHES, CreeperAction.TORCHES);
        }

        static boolean isSafe(MutantEnderman enderman) {
            ReworkedEnderman state = ReworkedEnderman.of(enderman);
            return state.mutantrework$has(ReworkedEnderman.SHIELDED) || state.mutantrework$action() == EndermanAction.ROAR;
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            MutantEnderman enderman = this.brain.allies.enderman();
            return enderman != null && enderman.getHealth() < enderman.getMaxHealth() * 0.95F && isSafe(enderman) ? 3000 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(8.0);
            MutantEnderman enderman = this.brain.allies.enderman();
            if (enderman == null || tick < RELEASE || (tick - RELEASE) % 4 != 0 || (tick - RELEASE) / 4 > 2) return;
            level.addFreshEntity(new RepairTorch(this.mob, enderman, this.at(BACK, UP - 0.4), (tick - RELEASE) / 4));
            this.sound(SoundEvents.FLINTANDSTEEL_USE, 1.6F, 0.8F);
        }
    }
}
