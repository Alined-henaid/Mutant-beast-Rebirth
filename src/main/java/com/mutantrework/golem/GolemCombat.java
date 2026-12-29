package com.mutantrework.golem;

import com.mutantrework.ReworkConfig;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.CreeperMinion;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Dano en area y objetivos del golem de nieve. Nunca toca a jugadores, aldeanos, mascotas ni otros golems. */
public final class GolemCombat {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private GolemCombat() {
    }

    public static boolean canHarm(MutantSnowGolem mob, Entity entity) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvulnerable()) return false;
        if (living instanceof Player || living instanceof AbstractVillager || living instanceof AbstractGolem) return false;
        if (living instanceof CreeperMinion minion && minion.isTame()) return false;
        if (living instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        return MutantSnowGolem.canHarm(mob, living);
    }

    public static boolean hit(MutantSnowGolem mob, @Nullable Entity weapon, LivingEntity target, float damage, Vec3 push) {
        DamageSource source = weapon == null ? mob.damageSources().mobAttack(mob) : mob.damageSources().mobProjectile(weapon, mob);
        // Rafagas y areas que se pisan: cada golpe cuenta
        target.invulnerableTime = 0;
        Vec3 motion = target.getDeltaMovement();
        boolean hurt = target.hurt(source, damage * (1.0F + 0.05F * ReworkedGolem.of(mob).mutantrework$level()));
        double force = 1.0 - Mth.clamp(ZombieCombat.resistance(target), 0.0, 1.0);
        if (push.lengthSqr() <= 1.0E-4) {
            // Todo golpe empuja: sin esto el aliento y las cadenas echarian a la victima de su alcance
            target.setDeltaMovement(motion);
        } else if (hurt && force > 0.0) {
            target.setDeltaMovement(target.getDeltaMovement().scale(0.4).add(push.scale(force)));
            target.hurtMarked = true;
        }
        return hurt;
    }

    /** Enemigos en un cilindro, del mas cercano al mas lejano, sin los que tapa una pared. */
    public static List<LivingEntity> around(MutantSnowGolem mob, Vec3 center, double radius, double height) {
        return around(mob, center, radius, height, entity -> true);
    }

    public static List<LivingEntity> around(MutantSnowGolem mob, Vec3 center, double radius, double height, Predicate<LivingEntity> test) {
        AABB box = new AABB(center, center).inflate(radius + 1.0, height, radius + 1.0);
        List<LivingEntity> found = new ArrayList<>();
        for (LivingEntity entity : mob.level().getEntitiesOfClass(LivingEntity.class, box, entity -> canHarm(mob, entity) && test.test(entity))) {
            double reach = radius + entity.getBbWidth() * 0.5;
            double x = entity.getX() - center.x;
            double z = entity.getZ() - center.z;
            if (x * x + z * z <= reach * reach && open(mob, center.add(0.0, 0.8, 0.0), entity)) found.add(entity);
        }
        found.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(center)));
        return found;
    }

    private static boolean open(MutantSnowGolem mob, Vec3 from, LivingEntity entity) {
        return clear(mob, from, entity.getEyePosition()) || clear(mob, from, entity.position().add(0.0, 0.3, 0.0));
    }

    private static boolean clear(MutantSnowGolem mob, Vec3 from, Vec3 to) {
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }

    /** Dano completo hasta la mitad del radio y la mitad en el borde. Devuelve a quienes alcanzo. */
    public static List<LivingEntity> area(MutantSnowGolem mob, @Nullable Entity weapon, Vec3 center, double radius, float damage, double knockback, double lift) {
        List<LivingEntity> struck = around(mob, center, radius, 3.0);
        for (LivingEntity entity : struck) {
            double distance = Math.sqrt(entity.distanceToSqr(center.x, entity.getY(), center.z));
            double share = Mth.clampedLerp(1.0, 0.5, distance / radius * 2.0 - 1.0);
            hit(mob, weapon, entity, (float) (damage * share), ZombieCombat.flat(center, entity.position(), mob).scale(knockback).add(0.0, lift, 0.0));
        }
        return struck;
    }

    public static void chill(LivingEntity target, int ticks, int amplifier) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amplifier));
        if (target.canFreeze()) target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + ticks));
    }

    /** Las estacas gastan la armadura puesta. A quien no lleva le quitan puntos durante un rato. */
    public static void wear(LivingEntity target) {
        int amount = ReworkConfig.GOLEM_ARMOR_WEAR.get();
        if (amount <= 0 || !target.isAlive()) return;
        boolean worn = false;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = target.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem()) continue;
            stack.hurtAndBreak(amount, target, slot);
            worn = true;
        }
        if (worn || target instanceof Mob == false) return;
        MobEffectInstance old = target.getEffect(GolemItems.BRITTLE);
        target.addEffect(new MobEffectInstance(GolemItems.BRITTLE, 200, old == null ? 0 : Math.min(9, old.getAmplifier() + 1)));
    }

    /** Los jefes no se dejan sujetar tanto tiempo. */
    public static boolean isBoss(LivingEntity entity) {
        return entity.getMaxHealth() >= 100.0F;
    }
}
