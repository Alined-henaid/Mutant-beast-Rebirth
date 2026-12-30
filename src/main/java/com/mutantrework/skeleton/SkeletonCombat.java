package com.mutantrework.skeleton;

import com.mutantrework.coop.Feud;
import net.minecraft.world.entity.Mob;
import com.mutantrework.coop.Truce;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** Dano comun a los ataques y trampas del esqueleto mutante. */
public final class SkeletonCombat {
    private SkeletonCombat() {
    }

    public static boolean canHarm(@Nullable Entity entity) {
        return canHarm(null, entity);
    }

    /** @param attacker de quien es el ataque: en una pelea forzada puede danar a los suyos */
    public static boolean canHarm(@Nullable Entity attacker, @Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && entity != attacker && !Truce.spares(attacker, entity)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)
                && !(entity instanceof SeveredArm)
                && (!(entity instanceof MutantSkeleton) && !entity.getType().is(EntityTypeTags.SKELETONS) || Feud.fights(attacker, entity));
    }

    /** @return si el golpe entro sin ser bloqueado con el escudo */
    public static boolean hit(Mob mob, @Nullable Entity weapon, LivingEntity target, float damage, Vec3 push) {
        DamageSource source = weapon == null ? mob.damageSources().mobAttack(mob)
                : mob.damageSources().mobProjectile(weapon, mob);
        boolean blocked = target.isDamageSourceBlocked(source);
        boolean hurt = target.hurt(source, damage);
        double force = (1.0 - Mth.clamp(ZombieCombat.resistance(target), 0.0, 1.0)) * (blocked ? 0.4 : 1.0);
        if ((hurt || blocked) && force > 0.0 && push.lengthSqr() > 1.0E-4) {
            target.setDeltaMovement(target.getDeltaMovement().scale(0.4).add(push.scale(force)));
            target.hurtMarked = true;
        }
        return hurt && !blocked;
    }

    /** Explosion que no rompe bloques. Dano completo hasta la mitad del radio y la mitad en el borde. */
    public static void blast(ServerLevel level, Mob mob, Entity weapon, Vec3 pos, double radius, float damage, int color) {
        burst(level, mob, pos, radius, weapon, living -> {
            Vec3 way = living.getBoundingBox().getCenter().subtract(pos);
            double share = Mth.clampedLerp(1.0, 0.5, way.length() / radius * 2.0 - 1.0);
            Vec3 push = ZombieCombat.flat(pos, living.position(), mob).scale(0.7).add(0.0, 0.35, 0.0);
            hit(mob, weapon, living, (float) (damage * share), push);
        });
        double ground = ZombieCombat.ground(level, pos.x, pos.y, pos.z, 1, 3);
        Vfx.send(level, VfxType.BLAST, new Vec3(pos.x, Double.isNaN(ground) ? pos.y : ground, pos.z), (float) radius, color, 10);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.9F + mob.getRandom().nextFloat() * 0.2F);
    }

    /** Recorre a los danables dentro de una esfera que no esten detras de una pared. */
    public static void burst(Level level, @Nullable Entity mob, Vec3 pos, double radius, Entity weapon, Consumer<LivingEntity> action) {
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius), other -> SkeletonCombat.canHarm(mob, other))) {
            if (living.getBoundingBox().distanceToSqr(pos) > radius * radius) continue;
            if (isOpen(level, pos, living.getEyePosition(), weapon) || isOpen(level, pos, living.position().add(0.0, 0.3, 0.0), weapon)) {
                action.accept(living);
            }
        }
    }

    public static boolean isOpen(Level level, Vec3 from, Vec3 to, Entity context) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context)).getType() == HitResult.Type.MISS;
    }

    /** Direccion de longitud 1 de un punto a otro; si coinciden, hacia donde mira {@code fallback}. */
    public static Vec3 aim(Vec3 from, Vec3 to, Entity fallback) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        return length > 1.0E-4 ? way.scale(1.0 / length) : ZombieCombat.facing(fallback);
    }
}
