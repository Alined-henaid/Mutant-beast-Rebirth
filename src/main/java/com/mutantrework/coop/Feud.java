package com.mutantrework.coop;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.skeleton.HoverPart;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * El Warden y el Wither son los unicos mobs a los que un mutante responde, y solo si le pegan primero a el o a otro mutante
 * cercano: entonces van todos a la vez y se ayudan como contra un jugador. Mientras dura la
 * pelea ese es su objetivo y el jugador espera; al acabar, {@link Hunt} vuelve a ponerle al jugador.
 */
@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class Feud {
    /** Sin golpes entre ellos durante este tiempo, se acabo. */
    private static final int MEMORY_TICKS = 600;
    private static final double RANGE = 64.0;
    /** Hasta donde llega la llamada del que recibe el golpe, y ticks entre una y otra. */
    private static final double CALL_RANGE = 48.0;
    private static final int CALL_EVERY = 20;

    /** Por mutante, con quien pelea. Solo hilo del servidor. */
    private static final Map<Mob, Feud> ACTIVE = new WeakHashMap<>();

    /** Por mutante golpeado, cuando puede volver a llamar. */
    private static final Map<Mob, Long> CALLS = new WeakHashMap<>();

    private final int rival;
    private long until;

    private Feud(int rival) {
        this.rival = rival;
    }

    private static boolean isBoss(@Nullable Entity entity) {
        return entity instanceof Warden || entity instanceof WitherBoss;
    }

    /** El jefe con el que pelea este mutante, o nulo. */
    @Nullable
    public static LivingEntity rival(@Nullable Entity mutant) {
        if (ACTIVE.isEmpty() || !(mutant instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return null;
        Feud feud = ACTIVE.get(mob);
        if (feud == null) return null;
        if (ReworkConfig.BOSS_FEUD.get() && level.getGameTime() < feud.until && level.getEntity(feud.rival) instanceof LivingEntity boss
                && isBoss(boss) && boss.isAlive() && boss.distanceToSqr(mob) < RANGE * RANGE) return boss;
        ACTIVE.remove(mob);
        return null;
    }

    /** Un jugador, o el jefe con el que pelea: contra ellos saca todo lo que tiene. */
    public static boolean isWorthy(Mob mutant, @Nullable LivingEntity target) {
        return target instanceof Player || target != null && rival(mutant) == target;
    }

    /** Este jefe ha atacado a algun mutante: sus golpes ya no lo atraviesan. */
    static boolean isRival(@Nullable Entity boss) {
        if (ACTIVE.isEmpty() || !isBoss(boss) || boss.level().isClientSide()) return false;
        for (Mob mob : ACTIVE.keySet().toArray(new Mob[0])) {
            if (rival(mob) == boss) return true;
        }
        return false;
    }

    /** Cada 10 ticks: mantiene al rival como objetivo, y lo suelta cuando se acaba la pelea. */
    static void update(Mob mob) {
        LivingEntity target = mob.getTarget();
        LivingEntity boss = rival(mob);
        if (boss != null) {
            if (target != boss) mob.setTarget(boss);
        } else if (isBoss(target) && Truce.spares(target)) {
            mob.setTarget(null);
        }
    }

    private static void provoke(@Nullable Entity attacker, Entity victim) {
        if (!Truce.isMutant(victim) || !(victim instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !mob.isAlive()
                || !isBoss(attacker) || !attacker.isAlive() || attacker.level() != level || !ReworkConfig.BOSS_FEUD.get()) return;
        LivingEntity boss = (LivingEntity) attacker;
        // El jinete va a por lo que vaya su cerdo
        if (!(mob instanceof PigHunter) && !join(mob, boss)) return;
        long now = level.getGameTime();
        if (!ReworkConfig.BOSS_FEUD_HELP.get() || now < CALLS.getOrDefault(mob, 0L)) return;
        CALLS.put(mob, now + CALL_EVERY);
        for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(CALL_RANGE), found -> found != mob && found.isAlive()
                && Truce.isMutant(found) && !(found instanceof PigHunter) && found.distanceToSqr(boss) < RANGE * RANGE)) join(other, boss);
    }

    /** @return false si ya pelea con el otro jefe: con uno le basta, no salta entre los dos a cada golpe */
    private static boolean join(Mob mob, LivingEntity boss) {
        LivingEntity current = rival(mob);
        if (current != null && current != boss) return false;
        Feud feud = ACTIVE.computeIfAbsent(mob, key -> new Feud(boss.getId()));
        feud.until = mob.level().getGameTime() + MEMORY_TICKS;
        if (mob.getTarget() != boss) mob.setTarget(boss);
        return true;
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        provoke(attacker, event.getEntity());
        if (attacker instanceof Mob mob && isBoss(event.getEntity()) && rival(mob) == event.getEntity()) {
            ACTIVE.get(mob).until = mob.level().getGameTime() + MEMORY_TICKS;
        }
    }

    /**
     * El creeper se cura con las explosiones y el portal del enderman devuelve los proyectiles: a ellos no les llega el dano. Va antes que el
     * portal (LOW), que se pone como dueno de lo que devuelve.
     */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit) provoke(event.getProjectile().getOwner(), HoverPart.whole(hit.getEntity()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExplosion(ExplosionEvent.Detonate event) {
        LivingEntity source = event.getExplosion().getIndirectSourceEntity();
        if (isBoss(source)) event.getAffectedEntities().forEach(entity -> provoke(source, entity));
    }

    /** Sus otras busquedas no lo distraen hasta que termine. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() == null) return;
        LivingEntity boss = rival(event.getEntity());
        if (boss != null) event.setNewAboutToBeSetTarget(boss);
    }
}
