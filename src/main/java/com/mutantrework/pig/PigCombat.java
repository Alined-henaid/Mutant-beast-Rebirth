package com.mutantrework.pig;

import com.mutantrework.coop.Feud;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** Dano comun a los cerdos cazadores, sus jinetes y lo que dejan. */
public final class PigCombat {
    public static final int ORANGE = 0xFF8A2A;
    public static final int VENOM = 0x86D83A;

    private PigCombat() {
    }

    /** Los esqueletos son de los suyos; los demas cerdos arana, no. */
    public static boolean canHarm(@Nullable Entity entity) {
        return canHarm(null, entity);
    }

    public static boolean canHarm(@Nullable Entity attacker, @Nullable Entity entity) {
        return SkeletonCombat.canHarm(attacker, entity) && (!(entity instanceof PigHunter)
                && !(entity instanceof SpiderPig pig && !pig.isTame() && ReworkedPig.of(pig).mutantrework$role() != RiderRole.NONE)
                || Feud.fights(attacker, entity));
    }

    /** Un cuarto mas de velocidad, para siempre. */
    public static void hasten(LivingEntity mob) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addOrReplacePermanentModifier(new AttributeModifier(MutantRework.id("end_hunter"), 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** @return si el golpe entro sin ser bloqueado con el escudo */
    public static boolean hit(SpiderPig mob, @Nullable Entity weapon, LivingEntity target, float damage, Vec3 push) {
        DamageSource source = weapon == null ? mob.damageSources().mobAttack(mob) : mob.damageSources().mobProjectile(weapon, mob);
        boolean blocked = target.isDamageSourceBlocked(source);
        boolean hurt = target.hurt(source, damage);
        double force = (1.0 - Mth.clamp(ZombieCombat.resistance(target), 0.0, 1.0)) * (blocked ? 0.4 : 1.0);
        if ((hurt || blocked) && force > 0.0 && push.lengthSqr() > 1.0E-4) {
            target.setDeltaMovement(target.getDeltaMovement().scale(0.4).add(push.scale(force)));
            target.hurtMarked = true;
        }
        return hurt && !blocked;
    }

    /** Presa herida: recibe mas dano. No se acumula. */
    public static void wound(LivingEntity target) {
        int ticks = ReworkConfig.PIG_WOUND_TICKS.get();
        if (ticks <= 0 || !(target.level() instanceof ServerLevel level)) return;
        boolean fresh = !target.hasEffect(PigRegistry.WOUND);
        target.addEffect(new MobEffectInstance(PigRegistry.WOUND, ticks, 0, false, false, true));
        if (fresh) Vfx.send(level, VfxType.CLAWS, target.getBoundingBox().getCenter(), Vec3.ZERO, target.getBbHeight(), ORANGE, ticks, target);
    }

    /** Todos los danables a esa distancia o menos, sin paredes por medio. */
    public static void around(SpiderPig mob, Vec3 pos, double radius, Consumer<LivingEntity> action) {
        for (LivingEntity living : mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius), other -> PigCombat.canHarm(mob, other))) {
            if (living.getBoundingBox().distanceToSqr(pos) > radius * radius) continue;
            if (SkeletonCombat.isOpen(mob.level(), pos.add(0.0, 0.3, 0.0), living.getBoundingBox().getCenter(), mob)) action.accept(living);
        }
    }

    /** Empuje horizontal alejandose de un punto. */
    public static Vec3 away(Vec3 from, LivingEntity target, double flat, double up) {
        return ZombieCombat.flat(from, target.position(), target).scale(flat).add(0.0, up, 0.0);
    }

    /** Explosion pequena que no rompe bloques. */
    public static void blast(ServerLevel level, SpiderPig mob, Entity weapon, Vec3 pos, double radius, float damage) {
        around(mob, pos, radius, living -> hit(mob, weapon, living, damage, away(pos, living, 0.7, 0.35)));
        Vfx.send(level, VfxType.BLAST, pos, (float) radius * 0.8F, ORANGE, 10);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.6F, 1.2F);
    }

    /** Suelo bajo un punto, o el propio punto si no hay. */
    public static Vec3 floor(Entity context, Vec3 pos) {
        double ground = ZombieCombat.ground(context.level(), pos.x, pos.y, pos.z, 3, 8);
        return Double.isNaN(ground) ? pos : new Vec3(pos.x, ground, pos.z);
    }
}
