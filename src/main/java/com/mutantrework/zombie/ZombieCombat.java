package com.mutantrework.zombie;

import com.mutantrework.coop.Feud;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.coop.Truce;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.ArmorBearer;
import fuzs.mutantmonsters.util.EntityUtil;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Dano, empuje y busqueda de objetivos comunes a todos sus golpes. */
public final class ZombieCombat {
    private ZombieCombat() {
    }

    /** Color de su fuego: morado en la ultima etapa. */
    public static int fire(MutantZombie mob) {
        return Stage.isEnd(mob) ? Vfx.PURPLE_FIRE : Vfx.LAVA;
    }

    public static boolean canHarm(@Nullable Entity entity) {
        return canHarm(null, entity);
    }

    /** @param attacker de quien es el ataque: en una pelea forzada puede danar a los suyos */
    public static boolean canHarm(@Nullable Entity attacker, @Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && entity != attacker && !Truce.spares(attacker, entity)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)
                && !(entity instanceof ArmorBearer) && !(entity instanceof SeveredArm)
                && (!(entity instanceof MutantZombie) && !entity.getType().is(EntityTypeTags.ZOMBIES) || Feud.fights(attacker, entity));
    }

    /**
     * Golpea a una entidad. Si lo bloquea con el escudo no recibe dano, pero el escudo queda inutilizado.
     *
     * @param weapon proyectil que golpea, o nulo si lo hace el propio zombie
     * @return si el golpe entro sin ser bloqueado
     */
    public static boolean hit(MutantZombie mob, @Nullable Entity weapon, LivingEntity target, float damage, Vec3 push) {
        DamageSource source = weapon == null ? mob.damageSources().mobAttack(mob)
                : mob.damageSources().mobProjectile(weapon, mob);
        boolean blocked = target.isDamageSourceBlocked(source);
        boolean hurt = target.hurt(source, damage);
        if (blocked) EntityUtil.disableShield(target, ReworkConfig.ZOMBIE_SHIELD_TICKS.get());
        double force = (1.0 - Mth.clamp(resistance(target), 0.0, 1.0)) * (blocked ? 0.4 : 1.0);
        if ((hurt || blocked) && force > 0.0 && push.lengthSqr() > 1.0E-4) {
            target.setDeltaMovement(push.scale(force));
            target.hurtMarked = true;
        }
        return hurt && !blocked;
    }

    public static double resistance(LivingEntity entity) {
        return entity.getAttributes().hasAttribute(Attributes.KNOCKBACK_RESISTANCE)
                ? entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0.0;
    }

    /** Entidades danables dentro de un cilindro, salvo las que una pared separa del centro. */
    public static List<LivingEntity> around(MutantZombie mob, Vec3 center, double radius, double down, double up) {
        AABB box = new AABB(center.x - radius, center.y - down, center.z - radius,
                center.x + radius, center.y + up, center.z + radius);
        List<LivingEntity> found = new ArrayList<>();
        for (LivingEntity entity : mob.level().getEntitiesOfClass(LivingEntity.class, box, other -> ZombieCombat.canHarm(mob, other))) {
            double reach = radius + entity.getBbWidth() * 0.5;
            double x = entity.getX() - center.x;
            double z = entity.getZ() - center.z;
            if (x * x + z * z <= reach * reach && exposed(mob, center.add(0.0, 1.2, 0.0), entity)) found.add(entity);
        }
        return found;
    }

    private static boolean exposed(MutantZombie mob, Vec3 from, LivingEntity entity) {
        return open(mob, from, entity.getEyePosition()) || open(mob, from, entity.position().add(0.0, 0.3, 0.0));
    }

    private static boolean open(MutantZombie mob, Vec3 from, Vec3 to) {
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob))
                .getType() == HitResult.Type.MISS;
    }

    /** Golpe en area: dano completo hasta la mitad del radio y {@code edge} de el en el borde. Devuelve a quienes alcanzo. */
    public static Set<Integer> area(MutantZombie mob, @Nullable Entity weapon, Vec3 center, double radius, float damage,
                            double edge, double knockback, double lift, @Nullable Entity except) {
        Set<Integer> struck = new HashSet<>();
        for (LivingEntity entity : around(mob, center, radius, 1.5, 2.5)) {
            if (entity == except) continue;
            struck.add(entity.getId());
            double distance = Math.sqrt(entity.distanceToSqr(center.x, entity.getY(), center.z));
            double share = Mth.clampedLerp(1.0, edge, distance / radius * 2.0 - 1.0);
            Vec3 push = flat(center, entity.position(), mob).scale(knockback).add(0.0, lift, 0.0);
            hit(mob, weapon, entity, (float) (damage * share), push);
        }
        return struck;
    }

    /** Direccion horizontal de longitud 1. Si los puntos coinciden usa hacia donde mira el zombie. */
    public static Vec3 flat(Vec3 from, Vec3 to, Entity fallback) {
        double x = to.x - from.x;
        double z = to.z - from.z;
        double length = Math.sqrt(x * x + z * z);
        return length > 1.0E-4 ? new Vec3(x / length, 0.0, z / length) : facing(fallback);
    }

    /** Hacia donde mira la cabeza, sin inclinacion. Es la misma direccion que dibuja el aviso en franja. */
    public static Vec3 facing(Entity entity) {
        return Vec3.directionFromRotation(0.0F, entity.getYHeadRot());
    }

    /** Altura del primer suelo con espacio encima cerca de {@code y}, o NaN. */
    public static double ground(Level level, double x, double y, double z, int up, int down) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int base = Mth.floor(y + 0.01);
        boolean open = false;
        for (int by = base + up; by >= base - down; by--) {
            pos.set(Mth.floor(x), by, Mth.floor(z));
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) open = true;
            else if (open) return by + Math.min(shape.max(Direction.Axis.Y), 1.0);
        }
        return Double.NaN;
    }
}
