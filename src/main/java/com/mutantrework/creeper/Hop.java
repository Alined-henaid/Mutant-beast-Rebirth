package com.mutantrework.creeper;

import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.stage.Stage;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Salta a otro sitio alrededor de su presa, sin explotar. Es como sale de los agujeros que abre. */
final class Hop extends BodyAttacks.Leap {
    private static final int TRIES = 16;
    private static final double MIN_JUMP = 6.0;
    /** Subida que ya no salva andando. */
    private static final double WALL = 1.6;

    @Nullable
    private Vec3 spot;
    private boolean steep;

    Hop(MutantCreeper mob, CreeperBrain brain) {
        super(mob, brain, ReworkConfig.CREEPER_HOP);
    }

    @Override
    boolean allowed(Stage stage) {
        return true;
    }

    /** Hundido no espera a que se recargue. */
    @Override
    boolean isReady() {
        return super.isReady() || ReworkConfig.CREEPER_HOP.enabled().get() && this.brain.isSunk();
    }

    @Override
    int weight(@Nullable LivingEntity target, double distance, boolean sight) {
        if (target == null || distance > 32.0 || this.isBusy() || !hasHeadroom(this.mob)) return 0;
        return this.brain.isSunk() ? 150 : 25;
    }

    /** En la primera etapa conserva el salto y la carga del original, que van por su cuenta. */
    private boolean isBusy() {
        return this.mob.isJumpAttacking() || this.mob.isCharging();
    }

    @Override
    boolean explodes() {
        return false;
    }

    @Override
    boolean steep() {
        return this.steep;
    }

    @Override
    void start(ServerLevel level) {
        this.steep = this.brain.isSunk();
        this.spot = this.search(level);
        if (this.spot == null) this.finish();
        else super.start(level);
    }

    @Override
    void tick(ServerLevel level, int tick) {
        if (this.isBusy()) this.finish();
        else super.tick(level, tick);
    }

    @Override
    Vec3 spot() {
        return this.spot == null ? this.mob.position() : this.spot;
    }

    @Nullable
    private Vec3 search(ServerLevel level) {
        if (this.target == null) return null;
        Vec3 from = this.mob.position();
        Vec3 prey = this.target.position();
        for (int i = 0; i < TRIES; i++) {
            double angle = this.mob.getRandom().nextDouble() * Mth.TWO_PI;
            double radius = 6.0 + this.mob.getRandom().nextDouble() * 8.0;
            // Hundido vale tambien alrededor suyo: la presa puede estar dentro del mismo agujero
            Vec3 center = this.steep && i % 2 == 1 ? from : prey;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            double way = Math.sqrt(Mth.square(x - from.x) + Mth.square(z - from.z));
            if (way < MIN_JUMP || way > 26.0 || !level.hasChunkAt(BlockPos.containing(x, center.y, z))) continue;
            double y = ZombieCombat.ground(level, x, center.y, z, this.steep ? 16 : 8, 8);
            if (Double.isNaN(y) || y - from.y > (this.steep ? 18.0 : 10.0) || from.y - y > 12.0) continue;
            Vec3 to = new Vec3(x, y, z);
            if (!level.getFluidState(BlockPos.containing(x, y + 0.1, z)).isEmpty() || isSunk(level, to)) continue;
            // Mismo arco que takeOff
            double height = 6.0 + Math.max(0.0, y - from.y);
            Vec3 top = this.steep ? from.add(0.0, (y - from.y) * CLIMB + 4.0 * height * CLIMB * (1.0 - CLIMB), 0.0)
                    : from.add(to).scale(0.5).add(0.0, height, 0.0);
            if (SkeletonCombat.isOpen(level, from.add(0.0, 2.5, 0.0), top, this.mob)
                    && SkeletonCombat.isOpen(level, top, to.add(0.0, 1.5, 0.0), this.mob)) return to;
        }
        return null;
    }

    private static boolean hasHeadroom(MutantCreeper mob) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int up = 2; up <= 6; up++) {
            pos.set(mob.getX(), mob.getY() + up, mob.getZ());
            if (!mob.level().getBlockState(pos).getCollisionShape(mob.level(), pos).isEmpty()) return false;
        }
        return true;
    }

    /** Con paredes en la mayoria de las direcciones. */
    static boolean isSunk(Level level, Vec3 pos) {
        int walls = 0;
        for (int i = 0; i < 8; i++) {
            Vec3 way = Vec3.directionFromRotation(0.0F, i * 45.0F);
            if (isWall(level, pos, way.scale(2.5)) || isWall(level, pos, way.scale(5.0))) walls++;
        }
        return walls >= 5;
    }

    private static boolean isWall(Level level, Vec3 pos, Vec3 way) {
        double x = pos.x + way.x;
        double z = pos.z + way.z;
        double ground = ZombieCombat.ground(level, x, pos.y, z, 6, 0);
        if (!Double.isNaN(ground)) return ground - pos.y > WALL;
        // Sin suelo: o es todo pared o es un hueco
        BlockPos at = BlockPos.containing(x, pos.y + 1.1, z);
        return !level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }
}
