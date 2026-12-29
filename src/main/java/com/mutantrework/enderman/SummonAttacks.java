package com.mutantrework.enderman;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.EnderDecoy;
import com.mutantrework.entity.Impostor;
import com.mutantrework.entity.VoidArm;
import com.mutantrework.entity.VoidBlocks;
import com.mutantrework.entity.VoidChains;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Ataques que traen algo de otro lado: portales, senuelos, cadenas, bloques y la copia. */
final class SummonAttacks {
    private SummonAttacks() {
    }

    /** Alterna un portal al lado del jugador con una grieta en el suelo o la pared. */
    static final class Portals extends EndermanAttack {
        private static final int FIRST = 6;
        private static final int EVERY = 11;
        private static final int COUNT = 5;

        Portals(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.PORTAL_FISTS, EndermanAction.PORTALS);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance > 3.5 && distance < 22.0 && sight ? 26 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(12.0);
            int step = tick - FIRST;
            if (step < 0 || step % EVERY != 0 || step / EVERY >= COUNT || this.gone()) return;
            int index = step / EVERY;
            boolean opened = index % 2 == 0 ? this.portal(level, index) : this.crack(level) || this.portal(level, index);
            if (opened) this.sound(SoundEvents.ENDER_EYE_DEATH, 2.0F, 0.6F);
        }

        private boolean portal(ServerLevel level, int index) {
            Vec3 center = this.target.getBoundingBox().getCenter();
            Vec3 away = ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
            Vec3 side = new Vec3(-away.z, 0.0, away.x).scale(index % 4 == 0 ? 1.0 : -1.0);
            for (double turn : new double[]{0.0, 0.7, -0.7, 1.4}) {
                Vec3 out = side.yRot((float) (turn + (this.mob.getRandom().nextFloat() - 0.5) * 0.5));
                Vec3 at = center.add(out.scale(3.0)).add(0.0, 0.5, 0.0);
                if (!SkeletonCombat.isOpen(level, center, at, this.mob)) continue;
                level.addFreshEntity(new VoidArm(this.mob, this.target, VoidArm.PORTAL, at, out.scale(-1.0)));
                return true;
            }
            return false;
        }

        private boolean crack(ServerLevel level) {
            Vec3 center = this.target.getBoundingBox().getCenter();
            Vec3 out = Vec3.directionFromRotation(0.0F, this.mob.getRandom().nextFloat() * 360.0F);
            BlockHitResult wall = level.clip(new ClipContext(center, center.add(out.scale(4.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob));
            if (wall.getType() == HitResult.Type.BLOCK && wall.getDirection().getAxis() != Direction.Axis.Y) {
                level.addFreshEntity(new VoidArm(this.mob, this.target, VoidArm.CRACK, wall.getLocation(), Vec3.atLowerCornerOf(wall.getDirection().getNormal())));
                return true;
            }
            Vec3 at = this.target.position().add(out.scale(2.2));
            double ground = ZombieCombat.ground(level, at.x, at.y, at.z, 1, 3);
            if (Double.isNaN(ground)) return false;
            level.addFreshEntity(new VoidArm(this.mob, this.target, VoidArm.CRACK, new Vec3(at.x, ground, at.z), new Vec3(0.0, 1.0, 0.0)));
            return true;
        }
    }

    static final class Decoys extends EndermanAttack {
        Decoys(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.DECOYS, EndermanAction.DECOYS);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            // Al principio de la pelea no: primero hay que verlo a el
            return !this.state.mutantrework$has(ReworkedEnderman.SHIELDED) && this.mob.getHealth() < this.mob.getMaxHealth() * 0.85F ? 14 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(12.0);
            if (tick == 2) this.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 2.0F, 0.6F);
            if (tick != 12) return;
            int count = ReworkConfig.ENDERMAN_DECOYS.get();
            for (int i = 0; i < count; i++) {
                EnderDecoy decoy = new EnderDecoy(this.mob, this.mob.yBodyRot + 45.0F + 360.0F * i / count);
                level.addFreshEntity(decoy);
                this.brain.addDecoy(decoy);
            }
            Vfx.send(level, VfxType.PIXELS, this.mob.position().add(0.0, 2.0, 0.0), 2.0F, Vfx.ENDERMAN, 14);
            this.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 2.5F, 0.5F);
        }
    }

    /** Hunde un brazo por cadena; el que ya uso queda apagado. */
    static final class Chains extends EndermanAttack {
        private final VoidChains[] chains = new VoidChains[4];

        Chains(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.VOID_CHAINS, EndermanAction.CHAINS);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance < 20.0 && sight && !Double.isNaN(ZombieCombat.ground(this.mob.level(), target.getX(), target.getY(), target.getZ(), 1, 3)) ? 18 : 0;
        }

        @Override
        void start(ServerLevel level) {
            java.util.Arrays.fill(this.chains, null);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(6.0);
            for (int i = 0; i < 4; i++) {
                VoidChains chain = this.chains[i];
                if (chain != null && chain.hasCaught()) {
                    // Atrapo a alguien: espera a que lo suelte y termina
                    if (chain.isRemoved()) this.finish();
                    return;
                }
            }
            int step = tick - EndermanAction.CHAINS_START;
            if (step < 0) return;
            int index = step / EndermanAction.CHAINS_EVERY;
            if (index >= 4) return;
            int part = step % EndermanAction.CHAINS_EVERY;
            if (part == VoidChains.MARK) this.state.mutantrework$set(ReworkedEnderman.SPENT << index, true);
            if (part != 0) return;
            if (this.gone()) {
                this.finish();
                return;
            }
            double ground = ZombieCombat.ground(level, this.target.getX(), this.target.getY(), this.target.getZ(), 1, 6);
            if (Double.isNaN(ground)) return;
            this.chains[index] = new VoidChains(this.mob, new Vec3(this.target.getX(), ground, this.target.getZ()));
            level.addFreshEntity(this.chains[index]);
            this.sound(SoundEvents.CHAIN_PLACE, 2.0F, 0.5F);
            this.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5F, 0.6F);
        }

        @Override
        void stop() {
            for (int i = 0; i < 4; i++) this.state.mutantrework$set(ReworkedEnderman.SPENT << i, false);
        }
    }

    static final class Blocks extends EndermanAttack {
        private static final int GROUPS = 3;
        private int theme;

        Blocks(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.STOLEN_BLOCKS, EndermanAction.BLOCKS);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return distance > 6.0 && distance < 26.0 && sight ? 26 : 0;
        }

        @Override
        void start(ServerLevel level) {
            this.theme = this.mob.getRandom().nextInt(3);
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(15.0);
            Vec3 hole = this.at(0.4, 0.0, 4.6);
            if (tick == 3) {
                Vfx.send(level, VfxType.PORTAL, hole, this.toTarget(), 1.3F, Vfx.ENDERMAN,
                        EndermanAction.BLOCKS_FIRST + EndermanAction.BLOCKS_EVERY * GROUPS - 3, null);
                this.sound(SoundEvents.PORTAL_TRIGGER, 0.5F, 1.6F);
            }
            int step = tick - EndermanAction.BLOCKS_FIRST;
            if (step < 0 || step % EndermanAction.BLOCKS_EVERY != 0 || step / EndermanAction.BLOCKS_EVERY >= GROUPS || this.gone()) return;
            Vec3 aim = this.target.position().add(this.target.getKnownMovement().multiply(10.0, 0.0, 10.0));
            double ground = ZombieCombat.ground(level, aim.x, aim.y, aim.z, 2, 5);
            Vec3 land = new Vec3(aim.x, Double.isNaN(ground) ? this.target.getY() : ground, aim.z);
            level.addFreshEntity(new VoidBlocks(this.mob, hole, land, this.theme));
            this.theme = (this.theme + 1) % 3;
            this.sound(SoundEvents.ENDER_DRAGON_FLAP, 2.0F, 0.6F);
        }
    }

    static final class Copy extends EndermanAttack {
        Copy(MutantEnderman mob, EndermanBrain brain) {
            super(mob, brain, ReworkConfig.IMPOSTOR, EndermanAction.IMPOSTOR);
        }

        @Override
        int weight(@Nullable LivingEntity target, double distance, boolean sight) {
            return target instanceof Player && sight && distance < 24.0 && !this.brain.hasImpostor() ? 12 : 0;
        }

        @Override
        void tick(ServerLevel level, int tick) {
            this.face(12.0);
            if (tick == 2) this.sound(SoundEvents.ILLUSIONER_CAST_SPELL, 2.0F, 0.5F);
            if (tick != 16 || !(this.target instanceof Player player) || this.gone()) return;
            float yaw = this.mob.yBodyRot;
            Vec3 spot = EndermanCombat.room(level, player, this.mob.position(), 2.5, 5.0, yaw);
            if (spot == null) return;
            Impostor impostor = new Impostor(this.mob, player, spot);
            level.addFreshEntity(impostor);
            this.brain.setImpostor(impostor);
        }
    }
}
