package com.mutantrework.creeper;

import com.mutantrework.coop.Feud;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.coop.Truce;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.CreeperMinion;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Dano y explosiones comunes a todos sus ataques. */
public final class CreeperCombat {
    /** Rompe bloques sin tocar a nadie: el dano lo reparte {@link #blast}. */
    private static final ExplosionDamageCalculator ONLY_BLOCKS = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
            return false;
        }

        @Override
        public float getKnockbackMultiplier(Entity entity) {
            return 0.0F;
        }
    };

    private static final float END_POWER = 1.25F;

    private CreeperCombat() {
    }

    public static boolean canHarm(@Nullable Entity entity) {
        return canHarm(null, entity);
    }

    /** @param attacker de quien es el ataque: en una pelea forzada puede danar a los suyos */
    public static boolean canHarm(@Nullable Entity attacker, @Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && entity != attacker && !Truce.spares(attacker, entity)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)
                && !(entity instanceof SeveredArm)
                && (!(entity instanceof MutantCreeper) && !(entity instanceof Creeper) && !(entity instanceof CreeperMinion minion && !minion.isTame())
                || Feud.fights(attacker, entity));
    }

    /** Explosion de radio {@code radius}: dano completo hasta la mitad y la mitad en el borde. */
    public static void blast(ServerLevel level, MutantCreeper mob, Entity weapon, Vec3 pos, double radius, float damage,
                             boolean breaksBlocks) {
        DamageSource source = level.damageSources().explosion(weapon, mob);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius), other -> CreeperCombat.canHarm(mob, other))) {
            if (living.getBoundingBox().distanceToSqr(pos) > radius * radius) continue;
            Vec3 open = pos.add(0.0, 0.3, 0.0);
            if (!SkeletonCombat.isOpen(level, open, living.getEyePosition(), weapon)
                    && !SkeletonCombat.isOpen(level, open, living.position().add(0.0, 0.3, 0.0), weapon)) continue;
            double distance = living.getBoundingBox().getCenter().distanceTo(pos);
            double share = Mth.clampedLerp(1.0, 0.5, distance / radius * 2.0 - 1.0);
            Vec3 push = ZombieCombat.flat(pos, living.position(), mob).scale(0.8).add(0.0, 0.35, 0.0);
            hit(mob, source, living, (float) (damage * share), push);
        }
        if (breaksBlocks) {
            // Comprueba mobGriefing por dentro
            level.explode(mob, source, ONLY_BLOCKS, pos.x, pos.y + 0.2, pos.z, (float) radius * 0.75F, false,
                    Level.ExplosionInteraction.MOB, ParticleTypes.SMOKE, ParticleTypes.SMOKE, SoundEvents.GENERIC_EXPLODE);
            Vfx.send(level, VfxType.BLAST, pos, (float) radius, Vfx.REDSTONE, 12);
        } else {
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F,
                    1.05F + mob.getRandom().nextFloat() * 0.2F);
            Vfx.send(level, VfxType.SHELL, pos.add(0.0, 0.4, 0.0), (float) radius, 0xFF8A3C, 7);
        }
    }

    /** @return si el golpe entro sin ser bloqueado con el escudo */
    public static boolean hit(MutantCreeper mob, DamageSource source, LivingEntity target, float damage, Vec3 push) {
        boolean blocked = target.isDamageSourceBlocked(source);
        boolean hurt = target.hurt(source, Stage.isEnd(mob) ? damage * END_POWER : damage);
        CreeperBrain brain = ReworkedCreeper.of(mob).mutantrework$brain();
        if (blocked && brain != null && target instanceof Player player && source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            brain.countBlock(player);
        }
        double force = (1.0 - Mth.clamp(ZombieCombat.resistance(target), 0.0, 1.0)) * (blocked ? 0.4 : 1.0);
        if ((hurt || blocked) && force > 0.0 && push.lengthSqr() > 1.0E-4) {
            target.setDeltaMovement(target.getDeltaMovement().scale(0.4).add(push.scale(force)));
            target.hurtMarked = true;
        }
        return hurt && !blocked;
    }

    /** Blindaje: multiplica el dano segun el lado por el que llega. */
    static float armor(MutantCreeper mob, DamageSource source, float amount) {
        ReworkedCreeper creeper = ReworkedCreeper.of(mob);
        CreeperBrain brain = creeper.mutantrework$brain();
        Vec3 from = source.getSourcePosition();
        if (brain == null || from == null || creeper.mutantrework$phase() < 2 || !(mob.level() instanceof ServerLevel level)
                || ReworkConfig.CREEPER_PLATE_HEALTH.get() <= 0.0) return amount;
        int side = side(mob, from);
        Vec3 way = ZombieCombat.flat(mob.position(), from, mob);
        double height = Mth.clamp((source.getDirectEntity() == null ? from.y : source.getDirectEntity().getEyeY()) - mob.getY(), 0.6, 2.4);
        Vec3 point = mob.position().add(way.scale(1.1)).add(0.0, height, 0.0);
        if (creeper.mutantrework$plate(side) > 0) {
            Vfx.send(level, VfxType.PLATE_HIT, point, way, 1.0F, Vfx.REDSTONE, 7, null);
            brain.damagePlate(level, side, amount, point, way);
            return amount * (1.0F - ReworkConfig.CREEPER_PLATE_REDUCTION.get().floatValue() / 100.0F);
        }
        Vfx.send(level, VfxType.FORGE, point, 0.6F, 0xFFE24A, 1);
        return amount * (1.0F + ReworkConfig.CREEPER_WEAK_POINT.get().floatValue() / 100.0F);
    }

    private static int side(MutantCreeper mob, Vec3 from) {
        float yaw = (float) (Mth.atan2(from.z - mob.getZ(), from.x - mob.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float turn = Mth.wrapDegrees(yaw - mob.yBodyRot);
        if (Math.abs(turn) <= 45.0F) return ReworkedCreeper.CHEST;
        if (Math.abs(turn) >= 135.0F) return ReworkedCreeper.BACK;
        return turn > 0.0F ? ReworkedCreeper.RIGHT : ReworkedCreeper.LEFT;
    }
}
