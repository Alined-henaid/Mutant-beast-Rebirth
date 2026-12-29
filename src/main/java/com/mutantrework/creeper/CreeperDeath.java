package com.mutantrework.creeper;

import com.mutantrework.ReworkConfig;
import com.mutantrework.coop.Truce;
import com.mutantrework.stage.Stage;
import com.mutantrework.entity.DraggedBlock;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

/** Muerte: atrae todo, arranca bloques y estalla. El ultimo tick es el del original, con su explosion y su botin. */
public final class CreeperDeath {
    public static final int TICKS = MutantCreeper.MAX_DEATH_TIME;
    /** Silencio final, con la luz recogiendose. */
    public static final int HUSH = 6;
    private static final int TRIES = 12;

    private CreeperDeath() {
    }

    /** En ambos lados. {@code mob.deathTime} ya cuenta este tick. */
    public static void tick(MutantCreeper mob) {
        pull(mob);
        if (!(mob.level() instanceof ServerLevel level)) return;
        int time = mob.deathTime;
        if (time == 1) {
            Vfx.send(level, VfxType.MARK, mob.position(), Vec3.ZERO, mob.isCharged() ? 12.0F : 9.0F, Vfx.REDSTONE, TICKS, mob);
            Vfx.send(level, VfxType.IMPLOSION, mob.position(), Vec3.ZERO, 5.0F, Vfx.REDSTONE, TICKS - HUSH, mob);
            mob.playSound(SoundEvents.IRON_DOOR_OPEN, 2.0F, 0.5F);
        }
        if (time % 10 == 0 && time < TICKS - HUSH) mob.playSound(SoundEvents.BEACON_AMBIENT, 2.0F, 0.6F + time * 0.013F);
        if (time == TICKS - HUSH) mob.playSound(SoundEvents.BEACON_DEACTIVATE, 2.5F, 0.5F);
        ReworkConfig.Attack drag = ReworkConfig.DEATH_DRAG;
        // El ultimo tiene que llegar antes de la explosion
        if (drag.enabled().get() && time < TICKS - DraggedBlock.WARNING - 14 && time % Math.max(1, drag.cooldown().get()) == 0) {
            drag(level, mob);
        }
    }

    /** La atraccion original, con el doble de alcance desde la segunda etapa y sin su division por cero. */
    private static void pull(MutantCreeper mob) {
        double radius = (mob.isCharged() ? 12.0 : 8.0) * (Stage.isStart(mob) ? 1.5 : 3.0);
        double scale = mob.deathTime / (double) TICKS * 0.09;
        for (Entity entity : mob.level().getEntities(mob, mob.getBoundingBox().inflate(radius), EntitySelector.NO_CREATIVE_OR_SPECTATOR)) {
            if (entity.noPhysics || entity instanceof MutantCreeper || Truce.spares(entity)) continue;
            Vec3 way = mob.position().subtract(entity.position());
            double distance = way.length();
            if (distance > 1.0E-4) entity.setDeltaMovement(entity.getDeltaMovement().add(way.scale(scale / distance)));
        }
    }

    /** Busca un bloque del suelo, mejor si queda detras de un jugador, y lo prepara. */
    private static void drag(ServerLevel level, MutantCreeper mob) {
        Player near = level.getNearestPlayer(mob, 24.0);
        for (int i = 0; i < TRIES; i++) {
            double angle = mob.getRandom().nextDouble() * Mth.TWO_PI;
            if (near != null && i < TRIES / 2) {
                Vec3 way = ZombieCombat.flat(mob.position(), near.position(), mob);
                angle = Mth.atan2(way.z, way.x) + (mob.getRandom().nextDouble() - 0.5) * 0.7;
            }
            double distance = 6.0 + mob.getRandom().nextDouble() * 6.0;
            double x = mob.getX() + Math.cos(angle) * distance;
            double z = mob.getZ() + Math.sin(angle) * distance;
            double ground = ZombieCombat.ground(level, x, mob.getY(), z, 4, 5);
            if (Double.isNaN(ground)) continue;
            BlockPos pos = BlockPos.containing(x, ground - 0.05, z);
            if (!movable(level, mob, pos)) continue;
            BlockState state = level.getBlockState(pos);
            Vec3 start = Vec3.atBottomCenterOf(pos).add(0.0, 1.0, 0.0);
            Vec3 way = ZombieCombat.flat(start, mob.position(), mob);
            level.addFreshEntity(new DraggedBlock(mob, pos, state));
            Vfx.send(level, VfxType.LINE, start, way.scale(distance), 0.45F, Vfx.REDSTONE, DraggedBlock.WARNING + 6, mob);
            return;
        }
    }

    private static boolean movable(ServerLevel level, MutantCreeper mob, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        return !state.isAir() && !state.hasBlockEntity() && hardness >= 0.0F && hardness < 25.0F
                && state.isCollisionShapeFullBlock(level, pos) && state.getFluidState().isEmpty()
                && level.getEntitiesOfClass(DraggedBlock.class, new net.minecraft.world.phys.AABB(pos)).isEmpty()
                && CommonHooks.canEntityDestroy(level, pos, mob);
    }

    /** Justo antes de la explosion original. */
    public static void finish(MutantCreeper mob) {
        if (mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.NOVA, mob.position(), mob.isCharged() ? 12.0F : 8.0F, Vfx.REDSTONE, 60);
        }
    }
}
