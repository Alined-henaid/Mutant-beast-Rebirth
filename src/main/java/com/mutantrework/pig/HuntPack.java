package com.mutantrework.pig;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.CallBeacon;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.entity.PigTrap;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Los tres cazadores de una misma pelea. Solo hilo del servidor; al reiniciar se rehace con quien siga vivo. */
public final class HuntPack {
    private static final Map<UUID, HuntPack> ALL = new HashMap<>();
    /** Momentos de la caceria, en ticks desde que empieza. */
    private static final int SIGNAL = 20;
    private static final int TRAPS = 60;
    private static final int THREADS = 70;
    private static final int LANE = 104;
    static final int CHARGE = 124;
    private static final int END = 190;

    /** Cerdos con jinete encima, y la ultima vez que se les vio. */
    private final Map<SpiderPig, Long> pigs = new HashMap<>();
    /** Jinetes vivos, montados o a pie. */
    private final Map<PigHunter, Long> riders = new HashMap<>();
    private long now;
    private boolean beaconDropped;
    /** El esqueleto mutante ya vino a esta pelea. */
    private boolean masterCalled;
    private long rushUntil;
    private long huntAt;
    private long huntStart = -1;
    private long lastTick = -1;
    @Nullable
    private LivingEntity prey;

    private HuntPack() {
    }

    public static HuntPack of(UUID id) {
        return ALL.computeIfAbsent(id, key -> new HuntPack());
    }

    /** Al cerrar el servidor. */
    static void clear() {
        ALL.clear();
    }

    /** De vez en cuando: olvida las peleas en las que ya no queda nadie. */
    static void prune(long time) {
        ALL.values().removeIf(pack -> time - pack.now > 6000 || time < pack.now - 100);
    }

    void seen(SpiderPig pig) {
        this.now = pig.level().getGameTime();
        this.pigs.put(pig, this.now);
    }

    public void seen(PigHunter rider) {
        this.now = Math.max(this.now, rider.level().getGameTime());
        this.riders.put(rider, this.now);
    }

    /** Sin jinetes vivos: los cerdos que queden ya no se pierden. */
    public boolean isOver(long time) {
        this.riders.entrySet().removeIf(entry -> !entry.getKey().isAlive() || time - entry.getValue() > 100);
        return this.riders.isEmpty();
    }

    List<SpiderPig> mounted() {
        this.pigs.entrySet().removeIf(entry -> !entry.getKey().isAlive() || entry.getKey().isRemoved() || this.now - entry.getValue() > 20);
        return new ArrayList<>(this.pigs.keySet());
    }

    // --- Inicio ---

    /** Uno ha visto al jugador: se descuelgan todos y cae la primera baliza. */
    void alert(ServerLevel level, SpiderPig finder, LivingEntity target) {
        for (SpiderPig pig : this.mounted()) {
            PigBrain brain = ReworkedPig.of(pig).mutantrework$brain();
            if (brain != null) brain.wake(level, target);
        }
        if (this.beaconDropped) return;
        this.beaconDropped = true;
        this.huntAt = this.now + ReworkConfig.PIG_HUNT.cooldown().get() / 2;
        level.addFreshEntity(new CallBeacon(level, finder.position().add(0.0, 0.5, 0.0), finder));
    }

    /** Les dispararon de lejos sin que vieran a nadie. */
    void scareAll() {
        for (SpiderPig pig : this.mounted()) {
            PigBrain brain = ReworkedPig.of(pig).mutantrework$brain();
            if (brain != null) brain.scare(true);
        }
    }

    public void callMaster() {
        this.masterCalled = true;
    }

    public boolean hasMaster() {
        return this.masterCalled;
    }

    public void rush(int ticks) {
        this.rushUntil = this.now + ticks;
    }

    boolean isRushing() {
        return this.now < this.rushUntil;
    }

    // --- Caceria ---

    boolean isHunting() {
        return this.huntStart >= 0;
    }

    int huntTick() {
        return (int) (this.now - this.huntStart);
    }

    /** Lo llama cada cerdo, pero solo cuenta una vez por tick. */
    void tick(ServerLevel level) {
        if (this.lastTick == this.now) return;
        this.lastTick = this.now;
        if (!this.isHunting()) {
            if (this.now % 10 == 0 && this.now >= this.huntAt) this.tryHunt(level);
            return;
        }
        int t = this.huntTick();
        List<SpiderPig> all = this.mounted();
        if (all.size() < 3 || !PigCombat.canHarm(all.get(0), this.prey) || this.isAnyHooked(all) || t > END) {
            this.endHunt(level, null);
            return;
        }
        SpiderPig shooter = find(all, RiderRole.SHOOTER);
        SpiderPig trapper = find(all, RiderRole.TRAPPER);
        SpiderPig lancer = find(all, RiderRole.LANCER);
        if (shooter == null || trapper == null || lancer == null) {
            this.endHunt(level, null);
            return;
        }
        if (t == SIGNAL) RiderAttacks.shootMarker(level, shooter, this.prey);
        if (t == TRAPS) {
            for (int i = 0; i < 3; i++) {
                Vec3 way = Vec3.directionFromRotation(0.0F, lancer.getYRot() + 60.0F + i * 120.0F).scale(5.0);
                PigTrap.jaw(level, trapper, PigCombat.floor(trapper, this.prey.position().add(way)));
            }
        }
        if (t == THREADS) {
            for (int i = 0; i < 3; i++) {
                Vfx.send(level, VfxType.THREADS, all.get(i).position(), new Vec3(all.get((i + 1) % 3).getId(), 0.0, 0.0), 0.06F,
                        PigCombat.ORANGE, END - THREADS, all.get(i));
            }
            shooter.playSound(SoundEvents.SPIDER_AMBIENT, 2.0F, 0.6F);
        }
        if (t >= THREADS && t % 5 == 0) this.cutCrossers(level, all);
        if (t == LANE) {
            Vec3 way = ZombieCombat.flat(lancer.position(), this.prey.position(), lancer).scale(18.0);
            Vfx.send(level, VfxType.LINE, lancer.position(), way, 1.3F, Vfx.DANGER, CHARGE - LANE, lancer);
            lancer.playSound(SoundEvents.RAVAGER_ROAR, 1.6F, 1.5F);
        }
        if (t == CHARGE) {
            PigBrain brain = ReworkedPig.of(lancer).mutantrework$brain();
            if (brain != null) brain.force(RiderAttacks.Lance.class, this.prey);
        }
    }

    private void tryHunt(ServerLevel level) {
        List<SpiderPig> all = this.mounted();
        if (!ReworkConfig.PIG_HUNT.enabled().get() || all.size() < 3 || this.isAnyHooked(all)) return;
        LivingEntity target = null;
        for (SpiderPig pig : all) {
            PigBrain brain = ReworkedPig.of(pig).mutantrework$brain();
            if (brain == null || !brain.isFree() || pig.getTarget() == null) return;
            if (target == null) target = pig.getTarget();
        }
        if (target == null || find(all, RiderRole.LANCER) == null) return;
        this.prey = target;
        this.huntStart = this.now;
        for (int i = 0; i < 3; i++) {
            all.get(i).setTarget(target);
            ReworkedPig.of(all.get(i)).mutantrework$setAction(PigAction.HUNT);
            Vfx.send(level, VfxType.THREADS, all.get(i).position(), new Vec3(all.get((i + 1) % 3).getId(), 1.0, 0.0), 0.05F,
                    PigCombat.ORANGE, SIGNAL, all.get(i));
        }
        all.getFirst().playSound(SoundEvents.RAID_HORN.value(), 1.0F, 1.4F);
    }

    /** Alguien golpeo a uno: si aun no ha cargado, se rompe. */
    void hurt(ServerLevel level, SpiderPig pig) {
        if (this.isHunting() && this.huntTick() < CHARGE) this.endHunt(level, pig);
    }

    private void endHunt(ServerLevel level, @Nullable SpiderPig hurt) {
        this.huntStart = -1;
        this.huntAt = this.now + ReworkConfig.PIG_HUNT.cooldown().get();
        for (SpiderPig pig : this.mounted()) {
            if (ReworkedPig.of(pig).mutantrework$action() == PigAction.HUNT) ReworkedPig.of(pig).mutantrework$setAction(PigAction.NONE);
        }
        SpiderPig from = hurt != null ? hurt : this.mounted().stream().findFirst().orElse(null);
        if (from != null) {
            Vfx.send(level, VfxType.THREADS_BURN, from.position(), Vec3.ZERO, 1.0F, PigCombat.ORANGE, 14, from);
            from.playSound(SoundEvents.FIRE_EXTINGUISH, 1.2F, 1.2F);
        }
    }

    /** Los hilos van de cerdo a cerdo, a dos alturas. */
    private void cutCrossers(ServerLevel level, List<SpiderPig> all) {
        for (int i = 0; i < 3; i++) {
            SpiderPig pig = all.get(i);
            Vec3 a = pig.position();
            Vec3 b = all.get((i + 1) % 3).position();
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, pig.getBoundingBox().minmax(all.get((i + 1) % 3).getBoundingBox()).inflate(0.5), other -> PigCombat.canHarm(pig, other))) {
                if (living.invulnerableTime > 10) continue;
                if (living.getBoundingBox().inflate(0.15).clip(a.add(0.0, 0.5, 0.0), b.add(0.0, 0.5, 0.0)).isEmpty()
                        && living.getBoundingBox().inflate(0.15).clip(a.add(0.0, 1.3, 0.0), b.add(0.0, 1.3, 0.0)).isEmpty()) continue;
                if (PigCombat.hit(pig, null, living, ReworkConfig.PIG_HUNT.damage(1.0), Vec3.ZERO)) {
                    Vfx.send(level, VfxType.SILK_CUT, living.getBoundingBox().getCenter(), b.subtract(a), 1.0F, PigCombat.ORANGE, 12, null);
                }
            }
        }
    }

    /** Sitio de cada uno en el cerco. */
    @Nullable
    Vec3 post(SpiderPig pig) {
        if (this.prey == null) return null;
        RiderRole role = ReworkedPig.of(pig).mutantrework$role();
        int slot = role == RiderRole.LANCER ? 0 : role == RiderRole.SHOOTER ? 1 : 2;
        // El embestidor se queda por donde venga y los otros dos se reparten
        List<SpiderPig> all = this.mounted();
        SpiderPig lancer = find(all, RiderRole.LANCER);
        Vec3 way = ZombieCombat.flat(this.prey.position(), (lancer == null ? pig : lancer).position(), pig);
        float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG) + slot * 120.0F;
        return this.prey.position().add(Vec3.directionFromRotation(0.0F, yaw).scale(8.0));
    }

    private boolean isAnyHooked(List<SpiderPig> all) {
        for (SpiderPig pig : all) {
            PigBrain brain = ReworkedPig.of(pig).mutantrework$brain();
            if (brain != null && brain.isHooked()) return true;
        }
        return false;
    }

    @Nullable
    private static SpiderPig find(List<SpiderPig> all, RiderRole role) {
        for (SpiderPig pig : all) if (ReworkedPig.of(pig).mutantrework$role() == role) return pig;
        return null;
    }
}
