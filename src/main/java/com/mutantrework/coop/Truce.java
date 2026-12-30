package com.mutantrework.coop;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperDeath;
import com.mutantrework.entity.ArmorBearer;
import com.mutantrework.entity.Courier;
import com.mutantrework.entity.Impostor;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.skeleton.HoverPart;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.Staged;
import fuzs.mutantmonsters.world.entity.CreeperMinion;
import fuzs.mutantmonsters.world.entity.EndersoulClone;
import fuzs.mutantmonsters.world.entity.EndersoulFragment;
import fuzs.mutantmonsters.world.entity.MutantSkeletonBodyPart;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Los ataques de un mutante solo son para los jugadores: ni a los demas mutantes ni a ningun otro mob les hacen dano,
 * empujon o efectos, y tampoco los eligen como objetivo. Se salvan de la regla la explosion con la que muere el creeper,
 * y las peleas de {@link Feud}: jefes y defensores que les peguen, y las que fuerce otro mod.
 */
@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class Truce {
    private static final String SUMMONED = "mutantrework:summoned";

    private Truce() {
    }

    /** Los cuatro jefes y los cazadores. El cerdo domado y el golem de nieve pelean por el jugador. */
    static boolean isMutant(@Nullable Entity entity) {
        return entity instanceof Staged || entity instanceof PigHunter || entity instanceof SpiderPig pig && !pig.isTame();
    }

    /** Un mutante o algo que ha salido de el. */
    public static boolean isHostile(@Nullable Entity entity) {
        return isMutant(entity) || entity instanceof EndersoulClone || entity instanceof MutantSkeletonBodyPart
                || entity instanceof EndersoulFragment fragment && !fragment.isTamed()
                || entity instanceof CreeperMinion minion && !minion.isTame()
                || entity instanceof ArmorBearer || entity instanceof Impostor
                || entity instanceof Zombie zombie && isSummoned(zombie);
    }

    /** Los zombies de la horda siguen siendo de ella al recargar el mundo. */
    public static void markSummoned(Zombie zombie) {
        zombie.getPersistentData().putBoolean(SUMMONED, true);
    }

    public static boolean isSummoned(Zombie zombie) {
        return zombie.getPersistentData().getBoolean(SUMMONED);
    }

    /** Los ataques de {@code attacker} no lo tocan. Con el atacante nulo vale la regla general, sin peleas entre mutantes. */
    public static boolean spares(@Nullable Entity attacker, @Nullable Entity target) {
        return (isBystander(target) || isFriend(target)) && !Feud.fights(attacker, target);
    }

    /** Mob que no tiene nada que ver en la pelea. */
    private static boolean isBystander(@Nullable Entity target) {
        return target instanceof Mob && !isMutant(target) && ReworkConfig.SPARE_MOBS.get() && !Feud.isEngaged(target);
    }

    /** Un mutante busca objetivo por su cuenta: ese mob no le sirve. */
    public static boolean ignores(@Nullable LivingEntity hunter, LivingEntity target) {
        return target instanceof Mob && isHostile(hunter) && (isMutant(target) ? isFriend(target) : ReworkConfig.SPARE_MOBS.get())
                && Feud.rival(hunter) != target;
    }

    /** Del mismo bando que los mutantes. */
    public static boolean isFriend(@Nullable Entity target) {
        if (target instanceof Courier) return true;
        if (ReworkConfig.TRUCE.get()) return isMutant(target);
        return target instanceof Staged && ReworkConfig.COOP.get() && Stage.isEnd(target);
    }

    /** Lo que queda de una busqueda del original al quitar a los mutantes. */
    public static <T extends Entity> List<T> filter(@Nullable Entity attacker, List<T> found) {
        List<T> left = new ArrayList<>(found);
        left.removeIf(entity -> spares(attacker, entity));
        return left;
    }

    private static boolean isFinalBlast(@Nullable Entity direct) {
        return direct instanceof MutantCreeper creeper && creeper.deathTime >= CreeperDeath.TICKS;
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        Entity attacker = source.getEntity();
        if (attacker == event.getEntity() || !isHostile(attacker) || !spares(attacker, event.getEntity())) return;
        if (source.is(DamageTypeTags.IS_EXPLOSION) && isFinalBlast(source.getDirectEntity())) return;
        event.setCanceled(true);
    }

    /** Una explosion empuja aunque no haga dano. */
    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        Entity direct = event.getExplosion().getDirectSourceEntity();
        if (isFinalBlast(direct)) return;
        Entity source = event.getExplosion().getIndirectSourceEntity();
        if (isHostile(direct) || isHostile(source)) event.getAffectedEntities().removeIf(entity -> spares(source == null ? direct : source, entity));
    }

    /** Los proyectiles atraviesan a los demas mutantes, y el portal del enderman no los devuelve. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && isHostile(event.getProjectile().getOwner()) && spares(event.getProjectile().getOwner(), HoverPart.whole(hit.getEntity()))) {
            event.setCanceled(true);
        }
    }
}
