package com.mutantrework.coop;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.skeleton.HoverPart;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.CreeperMinion;
import fuzs.mutantmonsters.world.entity.EndersoulFragment;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Con que mobs pelea un mutante. Los golpes de casi todos le rebotan. Los de los jefes (Warden y Wither) y los de quienes
 * defienden aldeas o jugadores le entran, y responde. Ademas otro mod puede forzar una pelea con cualquier mob u otro
 * mutante: las busquedas propias ya descartan esas parejas ({@link #refuses}), asi que si llega un cambio de objetivo asi,
 * lo ha puesto otro. Mientras dura la pelea el jugador espera; al acabar, {@link Hunt} vuelve a ponerselo.
 */
@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class Feud {
    /** Mobs que defienden aldeas o jugadores. Se amplia con un paquete de datos. */
    private static final TagKey<EntityType<?>> DEFENDERS = TagKey.create(Registries.ENTITY_TYPE, MutantRework.id("defenders"));

    /** Sin golpes entre ellos durante este tiempo, se acabo. */
    private static final int MEMORY_TICKS = 600;
    private static final int FORCED_TICKS = 1200;
    private static final double RANGE = 64.0;
    /** Hasta donde llega la llamada del que recibe el golpe, y ticks entre una y otra. */
    private static final double CALL_RANGE = 48.0;
    private static final int CALL_EVERY = 20;
    /** Ticks entre dos avisos de rebote. */
    private static final int BOUNCE_EVERY = 6;

    /** Por mutante, con quien pelea. Solo hilo del servidor, como los demas. */
    private static final Map<Mob, Feud> ACTIVE = new WeakHashMap<>();

    /** Los que no son mutantes y estan en pelea con alguno, y hasta cuando: los ataques de todos los mutantes les afectan. */
    private static final Map<Entity, Long> ENGAGED = new WeakHashMap<>();

    /** Por mutante golpeado, cuando puede volver a llamar. */
    private static final Map<Mob, Long> CALLS = new WeakHashMap<>();
    private static final Map<Entity, Long> BOUNCES = new WeakHashMap<>();

    private final int rival;
    private final boolean forced;
    private long until;

    private Feud(int rival, boolean forced) {
        this.rival = rival;
        this.forced = forced;
    }

    private static boolean isBoss(@Nullable Entity entity) {
        return entity instanceof Warden || entity instanceof WitherBoss;
    }

    /** Golems, lobos, zorros y todo lo que tenga dueno. */
    private static boolean isDefender(@Nullable Entity entity) {
        if (entity == null || Truce.isHostile(entity)) return false;
        return entity.getType().is(DEFENDERS) || entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                || entity instanceof CreeperMinion minion && minion.isTame() || entity instanceof EndersoulFragment fragment && fragment.isTamed();
    }

    /** Puede danar a un mutante sin que nadie fuerce la pelea. */
    private static boolean isNatural(@Nullable Entity entity) {
        return isBoss(entity) || isDefender(entity);
    }

    /** El jinete y su cerdo cuentan como uno, y las partes como su cuerpo. */
    @Nullable
    private static Entity body(@Nullable Entity entity) {
        return entity instanceof PigHunter hunter && hunter.getVehicle() instanceof SpiderPig pig ? pig : HoverPart.whole(entity);
    }

    private static boolean isOn(boolean forced, Entity foe) {
        return (forced ? ReworkConfig.FORCED_FIGHTS : isBoss(foe) ? ReworkConfig.BOSS_FEUD : ReworkConfig.DEFENDER_FEUD).get();
    }

    /** El mob con el que pelea este mutante, o nulo. */
    @Nullable
    public static LivingEntity rival(@Nullable Entity mutant) {
        if (ACTIVE.isEmpty() || !(mutant instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return null;
        Feud feud = ACTIVE.get(mob);
        if (feud == null) return null;
        if (Truce.isMutant(mob) && level.getGameTime() < feud.until && level.getEntity(feud.rival) instanceof LivingEntity foe
                && isOn(feud.forced, foe) && foe.isAlive() && foe.distanceToSqr(mob) < RANGE * RANGE) return foe;
        ACTIVE.remove(mob);
        return null;
    }

    /** Un jugador, o un rival a su altura: contra ellos saca todo lo que tiene. */
    public static boolean isWorthy(Mob mutant, @Nullable LivingEntity target) {
        return target instanceof Player || target != null && rival(mutant) == target
                && (isBoss(target) || Truce.isMutant(target) || target.getMaxHealth() >= 80.0F);
    }

    /** No es mutante y pelea ahora mismo con alguno. */
    static boolean isEngaged(@Nullable Entity entity) {
        if (entity == null || ENGAGED.isEmpty() || entity.level().isClientSide()) return false;
        Long until = ENGAGED.get(entity);
        return until != null && entity.level().getGameTime() < until && !Truce.isMutant(entity);
    }

    /** Los ataques del uno le entran al otro. */
    public static boolean fights(@Nullable Entity one, @Nullable Entity other) {
        Entity a = body(one);
        Entity b = body(other);
        if (a == null || b == null || a == b || a.level().isClientSide()) return false;
        return rival(a) == b || rival(b) == a || isEngaged(a) && Truce.isMutant(b) || isEngaged(b) && Truce.isHostile(a);
    }

    /** Pelea puesta por otro mod: ni la especie ni las inmunidades del original cuentan. */
    public static boolean isForced(@Nullable Entity mutant, @Nullable Entity foe) {
        return fights(mutant, foe) && !isNatural(body(mutant)) && !isNatural(body(foe));
    }

    /** Un mob busca objetivo por su cuenta y no debe elegir a este mutante. */
    public static boolean refuses(@Nullable LivingEntity hunter, LivingEntity target) {
        return hunter instanceof Mob && Truce.isMutant(target) && !hunter.level().isClientSide() && ReworkConfig.FORCED_FIGHTS.get()
                && !Truce.isHostile(hunter) && !isNatural(hunter) && !fights(hunter, target);
    }

    /** Cada 10 ticks: mantiene al rival como objetivo, y lo suelta cuando se acaba la pelea. */
    static void update(Mob mob) {
        LivingEntity target = mob.getTarget();
        LivingEntity foe = rival(mob);
        if (foe != null) {
            if (target != foe) mob.setTarget(foe);
        } else if (target instanceof Mob && Truce.spares(mob, target)) {
            mob.setTarget(null);
        }
    }

    /** Un golpe, o un proyectil que llega. */
    private static void provoke(@Nullable Entity from, @Nullable Entity to) {
        Entity attacker = body(from);
        Entity victim = body(to);
        if (attacker == null || victim == null || attacker == victim || !(victim.level() instanceof ServerLevel level) || attacker.level() != level
                || !attacker.isAlive() || !victim.isAlive()) return;
        renew(attacker, victim);
        if (!Truce.isMutant(victim) || !(victim instanceof Mob mob) || !(attacker instanceof LivingEntity foe)) return;
        boolean forced = !isNatural(foe);
        if (!isOn(forced, foe) || forced && !fights(foe, mob)) return;
        if (!Truce.isMutant(foe)) engage(foe, forced);
        // El jinete va a por lo que vaya su cerdo
        if (!(mob instanceof PigHunter) && !join(mob, foe, forced)) return;
        long now = level.getGameTime();
        if (!isBoss(foe) || !ReworkConfig.BOSS_FEUD_HELP.get() || now < CALLS.getOrDefault(mob, 0L)) return;
        CALLS.put(mob, now + CALL_EVERY);
        for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(CALL_RANGE), found -> found != mob && found.isAlive()
                && Truce.isMutant(found) && !(found instanceof PigHunter) && found.distanceToSqr(foe) < RANGE * RANGE)) join(other, foe, false);
    }

    /** El mutante golpea a su rival: la pelea sigue. */
    private static void renew(Entity attacker, Entity victim) {
        if (!(attacker instanceof Mob mob) || rival(mob) != victim) return;
        Feud feud = ACTIVE.get(mob);
        feud.until = mob.level().getGameTime() + memory(feud.forced);
        if (!Truce.isMutant(victim)) engage(victim, feud.forced);
    }

    private static int memory(boolean forced) {
        return forced ? FORCED_TICKS : MEMORY_TICKS;
    }

    private static void engage(Entity foe, boolean forced) {
        ENGAGED.put(foe, foe.level().getGameTime() + memory(forced));
    }

    /** @return false si ya pelea con otro: con uno le basta, no salta entre los dos a cada golpe. Un jefe pasa delante de un defensor */
    private static boolean join(Mob mob, LivingEntity foe, boolean forced) {
        LivingEntity current = rival(mob);
        if (current != null && current != foe && (!isBoss(foe) || isBoss(current) || ACTIVE.get(mob).forced)) return false;
        if (current != foe) ACTIVE.put(mob, new Feud(foe.getId(), forced));
        ACTIVE.get(mob).until = mob.level().getGameTime() + memory(forced);
        // Demasiado lejos o fuera del mundo no hay pelea, y ponerlo de objetivo la empezaria otra vez
        if (rival(mob) != foe) return false;
        if (mob.getTarget() != foe) mob.setTarget(foe);
        return true;
    }

    /**
     * Otro mod ha puesto a {@code foe} como objetivo de {@code mob}. No toca el objetivo de {@code mob}: se lo estan poniendo.
     *
     * @return false si no puede haber pelea: lejos, muerto o fuera del mundo
     */
    private static boolean force(Mob mob, Mob foe) {
        Feud feud = new Feud(foe.getId(), true);
        feud.until = mob.level().getGameTime() + FORCED_TICKS;
        ACTIVE.put(mob, feud);
        if (rival(mob) != foe) return false;
        if (!Truce.isMutant(foe)) engage(foe, true);
        else if (!(foe instanceof PigHunter)) join(foe, mob, true);
        return true;
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        provoke(event.getSource().getEntity(), event.getEntity());
    }

    /**
     * El creeper se cura con las explosiones y el portal del enderman devuelve los proyectiles: a ellos no les llega el dano. Va antes que el
     * portal (LOW), que se pone como dueno de lo que devuelve.
     */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit) provoke(event.getProjectile().getOwner(), hit.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExplosion(ExplosionEvent.Detonate event) {
        LivingEntity source = event.getExplosion().getIndirectSourceEntity();
        if (source instanceof Mob) event.getAffectedEntities().forEach(entity -> provoke(source, entity));
    }

    /** Durante una pelea sus otras busquedas no lo distraen, y si el objetivo no lo habria elegido el, empieza una. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        LivingEntity hunter = event.getEntity();
        if (target == null || hunter.level().isClientSide() || !(body(hunter) instanceof Mob self)) return;
        Entity foe = body(target);
        boolean canForce = ReworkConfig.FORCED_FIGHTS.get() && foe instanceof Mob && foe != self;
        if (Truce.isMutant(self)) {
            LivingEntity rival = rival(self);
            if (rival == foe) return;
            // El Warden, un golem o un lobo que ya les ha pegado los puede elegir el solo
            boolean own = isNatural(foe) && isEngaged(foe);
            if (canForce && !own && force(self, (Mob) foe)) return;
            rival = rival(self);
            if (rival != null) event.setNewAboutToBeSetTarget(rival);
            else if (Truce.spares(self, target)) event.setCanceled(true);
        } else if (canForce && Truce.isMutant(foe) && !isNatural(self)) {
            if (!fights(self, foe)) {
                engage(self, true);
                if (!(foe instanceof PigHunter)) join((Mob) foe, self, true);
            }
        } else if (Truce.isHostile(self) && Truce.spares(self, target)) {
            event.setCanceled(true);
        }
    }

    // --- Rebote ---

    /** El ataque de {@code attacker} no le hace nada a {@code victim}. */
    private static boolean bounces(@Nullable Entity attacker, @Nullable Entity victim) {
        return attacker instanceof Mob && Truce.isMutant(victim) && !attacker.level().isClientSide() && ReworkConfig.BOUNCE_MOBS.get()
                && !Truce.isHostile(attacker) && !isNatural(attacker) && !fights(attacker, victim);
    }

    /** Antes que nadie: un golpe que rebota no gasta escudos ni despierta nada. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onBounce(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !bounces(attacker, victim)) return;
        event.setCanceled(true);
        if (!(victim.level() instanceof ServerLevel level) || level.getGameTime() < BOUNCES.getOrDefault(victim, 0L)) return;
        BOUNCES.put(victim, level.getGameTime() + BOUNCE_EVERY);
        Entity direct = event.getSource().getDirectEntity();
        Vec3 from = (direct == null ? attacker : direct).getBoundingBox().getCenter();
        Vec3 center = victim.getBoundingBox().getCenter();
        // Donde la linea entre los dos entra en el cuerpo
        Vec3 at = victim.getBoundingBox().clip(from, center).orElse(from);
        Vfx.send(level, VfxType.FORGE, at, 0.6F, Vfx.DUST, 1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, victim.getSoundSource(), 0.8F, 1.2F + victim.getRandom().nextFloat() * 0.2F);
    }

    @SubscribeEvent
    static void onEffect(MobEffectEvent.Applicable event) {
        if (bounces(event.getEffectSource(), event.getEntity())) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Tampoco lo empujan. El creeper se queda dentro: las explosiones lo curan. */
    @SubscribeEvent
    static void onBlast(ExplosionEvent.Detonate event) {
        LivingEntity source = event.getExplosion().getIndirectSourceEntity();
        if (source instanceof Mob) event.getAffectedEntities().removeIf(entity -> !(entity instanceof MutantCreeper) && bounces(source, entity));
    }
}
