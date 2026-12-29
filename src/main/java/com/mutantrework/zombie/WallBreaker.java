package com.mutantrework.zombie;

import com.mutantrework.ReworkConfig;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;

/** Que bloques estorban al zombie para llegar a su presa: de frente, en escalera hacia arriba o abajo, o a plomo. */
public final class WallBreaker {
    private WallBreaker() {
    }

    /** Desplazamiento de un bloque hacia la presa. */
    static Vec3 step(MutantZombie mob, LivingEntity prey) {
        double x = prey.getX() - mob.getX();
        double z = prey.getZ() - mob.getZ();
        double y = prey.getY() - mob.getY();
        double flat = Math.sqrt(x * x + z * z);
        if (y < -1.0 && flat < 1.6) return new Vec3(0.0, -1.0, 0.0);
        double rise = Math.abs(y) < 1.0 || Math.abs(y) < flat * 0.35 ? 0.0 : Math.signum(y);
        Vec3 dir = ZombieCombat.flat(mob.position(), prey.position(), mob);
        return new Vec3(dir.x, rise, dir.z);
    }

    /** Bloques que ocupan el hueco siguiente. {@code all}: la lista entera; si no, basta el primero. */
    static List<BlockPos> obstacles(MutantZombie mob, LivingEntity prey, boolean all) {
        List<BlockPos> found = new ArrayList<>();
        if (!EventHooks.canEntityGrief(mob.level(), mob)) return found;
        Vec3 step = step(mob, prey);
        AABB body = mob.getBoundingBox().deflate(0.05);
        AABB space = step.y > 0.0 ? body.move(0.0, 1.0, 0.0).expandTowards(step.x * 1.3, 0.0, step.z * 1.3)
                : body.expandTowards(step.x * 1.3, step.y, step.z * 1.3);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(space.minX, space.minY, space.minZ),
                BlockPos.containing(space.maxX, space.maxY, space.maxZ))) {
            if (!breakable(mob, pos)) continue;
            found.add(pos.immutable());
            if (!all) break;
        }
        return found;
    }

    private static boolean breakable(MutantZombie mob, BlockPos pos) {
        BlockState state = mob.level().getBlockState(pos);
        if (state.isAir() || state.getCollisionShape(mob.level(), pos).isEmpty() || state.is(BlockTags.WITHER_IMMUNE)) return false;
        float hardness = state.getDestroySpeed(mob.level(), pos);
        return hardness >= 0.0F && hardness <= ReworkConfig.ZOMBIE_MAX_HARDNESS.get();
    }

    /** Rompe lo que estorba, soltando los bloques. Las zonas protegidas por otros mods se respetan. */
    static int smash(MutantZombie mob, LivingEntity prey) {
        int broken = 0;
        for (BlockPos pos : obstacles(mob, prey, true)) {
            if (CommonHooks.canEntityDestroy(mob.level(), pos, mob) && mob.level().destroyBlock(pos, true, mob)) broken++;
        }
        return broken;
    }
}
