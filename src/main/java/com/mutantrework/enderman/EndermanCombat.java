package com.mutantrework.enderman;

import com.mutantrework.coop.Feud;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.util.EntityUtil;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Dano comun a todos sus ataques. */
public final class EndermanCombat {
    /** Cuanto mas pega en la etapa End. */
    private static final float END_POWER = 1.35F;

    private EndermanCombat() {
    }

    public static boolean canHarm(@Nullable Entity entity) {
        return canHarm(null, entity);
    }

    /** @param attacker de quien es el ataque: en una pelea forzada puede danar a los suyos */
    public static boolean canHarm(@Nullable Entity attacker, @Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && entity != attacker && !com.mutantrework.coop.Truce.spares(attacker, entity)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)
                && !(entity instanceof com.mutantrework.entity.Impostor)
                && (!(entity instanceof MutantEnderman) && !(entity instanceof EnderMan) || Feud.fights(attacker, entity));
    }

    /** Golpea. Si lo bloquea con el escudo no hace dano, pero lo deja sin escudo un rato. */
    public static boolean hit(MutantEnderman mob, LivingEntity target, float damage, Vec3 push) {
        DamageSource source = mob.damageSources().mobAttack(mob);
        boolean blocked = target.isDamageSourceBlocked(source);
        boolean hurt = target.hurt(source, Stage.isEnd(mob) ? damage * END_POWER : damage);
        if (blocked && mob.level() instanceof ServerLevel level) {
            EntityUtil.disableShield(target, ReworkConfig.ENDERMAN_SHIELD_TICKS.get());
            Vec3 way = target.getLookAngle();
            Vfx.send(level, VfxType.SHIELD_CRACK, target.getEyePosition().add(way.scale(0.6)).add(0.0, -0.35, 0.0), way, 0.7F,
                    Vfx.ENDERMAN, ReworkConfig.ENDERMAN_SHIELD_TICKS.get(), target);
            target.playSound(SoundEvents.SHIELD_BREAK, 1.0F, 0.6F);
        }
        double force = (1.0 - Mth.clamp(ZombieCombat.resistance(target), 0.0, 1.0)) * (blocked ? 0.4 : 1.0);
        if ((hurt || blocked) && force > 0.0 && push.lengthSqr() > 1.0E-4) {
            target.setDeltaMovement(target.getDeltaMovement().scale(0.4).add(push.scale(force)));
            target.hurtMarked = true;
        }
        return hurt && !blocked;
    }

    /** Estallido de su teletransporte. El original divide entre cero si esta alineado. */
    public static void teleportBurst(MutantEnderman mob) {
        for (LivingEntity living : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(2.0), other -> EndermanCombat.canHarm(mob, other))) {
            if (living.distanceToSqr(mob) > 9.0) continue;
            hit(mob, living, 4.0F, ZombieCombat.flat(mob.position(), living.position(), mob).scale(0.9).add(0.0, 0.3, 0.0));
        }
    }

    /** Sitio seco y con hueco para {@code who} alrededor de un punto. Nulo si no hay. */
    @Nullable
    public static Vec3 room(Level level, Entity who, Vec3 center, double near, double far, float firstYaw) {
        for (int ring = 0; ring < 3; ring++) {
            double radius = Mth.lerp(ring / 2.0, near, far);
            for (int i = 0; i < 8; i++) {
                // Alterna a un lado y a otro empezando por delante
                float yaw = firstYaw + (i + 1) / 2 * 45.0F * (i % 2 == 0 ? 1.0F : -1.0F);
                Vec3 at = center.add(Vec3.directionFromRotation(0.0F, yaw).scale(radius));
                double ground = ZombieCombat.ground(level, at.x, at.y, at.z, 2, 5);
                if (Double.isNaN(ground)) continue;
                Vec3 spot = new Vec3(at.x, ground, at.z);
                AABB box = who.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(spot);
                if (level.noCollision(who, box) && !level.containsAnyLiquid(box)) return spot;
            }
        }
        return null;
    }
}
