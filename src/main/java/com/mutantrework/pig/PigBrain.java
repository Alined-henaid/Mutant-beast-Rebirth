package com.mutantrework.pig;

import com.mutantrework.coop.Hunt;
import com.mutantrework.entity.CallBeacon;
import com.mutantrework.entity.HookShot;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.entity.PigTrap;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Cabeza de un cerdo cazador y su jinete. Solo en el servidor. */
public final class PigBrain {
    /** Menos que la distancia para espantarlos, para que se les pueda disparar sin que vean a nadie. */
    private static final double NOTICE = 17.0;
    private static final double SCARE_FROM = 20.0;
    private static final double CHASE = 56.0;
    /** Ticks sin jugadores cerca hasta que un trio escondido se va. */
    private static final int FORGOTTEN = 1200;

    final SpiderPig mob;
    private final ReworkedPig state;
    private final List<PigAttack> attacks;
    private final List<PigTrap> traps = new ArrayList<>();
    private final Hunt hunt;
    @Nullable
    private PigAttack attack;
    /** Ticks hasta poder atacar otra vez. */
    int pause = 30;
    /** Su jinete, tambien mientras salta. */
    @Nullable
    private PigHunter rider;
    @Nullable
    private HookShot hook;
    private int unseen;
    private int lonely;
    private int wallTicks;
    private int scaredTicks = -1;
    /** Se entierra nada mas caer, en vez de huir corriendo. */
    private boolean digs;

    public PigBrain(SpiderPig mob) {
        this.mob = mob;
        this.hunt = new Hunt(mob, CHASE);
        this.state = ReworkedPig.of(mob);
        List<PigAttack> list = new ArrayList<>(switch (this.state.mutantrework$role()) {
            case SHOOTER -> List.of(new RiderAttacks.Mark(this), new RiderAttacks.Rain(this), new RiderAttacks.Charged(this),
                    new RiderAttacks.Explosive(this), new RiderAttacks.Bounce(this));
            case TRAPPER -> List.of(new RiderAttacks.Jaws(this), new RiderAttacks.Log(this), new RiderAttacks.Cage(this));
            case LANCER -> List.of(new RiderAttacks.Lance(this), new RiderAttacks.Sweep(this), new RiderAttacks.Relay(this));
            case NONE -> List.<PigAttack>of();
        });
        list.addAll(List.of(new BeastAttacks.Spit(this), new BeastAttacks.Stomp(this), new BeastAttacks.Ambush(this),
                new BeastAttacks.Tusk(this), new BeastAttacks.Silk(this)));
        this.attacks = List.copyOf(list);
    }

    @Nullable
    private HuntPack pack() {
        return this.state.mutantrework$pack() == null ? null : HuntPack.of(this.state.mutantrework$pack());
    }

    @Nullable
    PigHunter rider() {
        return this.rider;
    }

    public void think() {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        if (this.state.mutantrework$has(ReworkedPig.SCARED)) {
            this.flee(level);
            return;
        }
        PigHunter mounted = this.state.mutantrework$hunter();
        if (mounted != null) this.rider = mounted;
        if (this.state.mutantrework$has(ReworkedPig.WEAK) || this.state.mutantrework$role() == RiderRole.NONE) return;
        // Se quedo sin jinete de una forma no prevista: queda libre
        if (this.rider == null || this.rider.isRemoved() || !this.rider.isAlive()) {
            if (this.mob.tickCount > 40) this.weaken(level);
            return;
        }
        HuntPack pack = this.pack();
        if (pack != null) {
            pack.seen(this.mob);
            pack.seen(this.rider);
        }
        if (this.hook != null) {
            if (this.hook.isRemoved()) this.hook = null;
            this.stopAttack();
            this.mob.getNavigation().stop();
            this.state.mutantrework$setWish(Vec3.ZERO);
            return;
        }
        if (this.state.mutantrework$has(ReworkedPig.HIDING)) {
            this.hide(level, pack);
            return;
        }
        if (this.pause > 0) this.pause--;
        if (this.mob.tickCount % 10 == 0) this.look();
        PigAction action = this.state.mutantrework$action();
        if (action == PigAction.STUNNED || action == PigAction.KICK) {
            this.mob.getNavigation().stop();
            if (this.state.mutantrework$actionTick() >= action.duration) this.state.mutantrework$setAction(PigAction.NONE);
            return;
        }
        if (pack != null) pack.tick(level);
        LivingEntity target = this.mob.getTarget();
        if (this.attack != null) {
            // El ataque pudo cambiar de accion o terminar el mismo
            if (this.state.mutantrework$action() == this.attack.action && this.state.mutantrework$actionTick() < this.attack.action.duration
                    && this.attack.target.isAlive() && !this.attack.target.isRemoved()) {
                this.attack.tick(level, this.state.mutantrework$actionTick());
            }
            if (this.attack != null && (this.state.mutantrework$action() != this.attack.action
                    || this.state.mutantrework$actionTick() >= this.attack.action.duration || !this.attack.target.isAlive())) {
                this.stopAttack();
            }
            return;
        }
        if (target == null) {
            this.idle(level);
            return;
        }
        if (pack != null && pack.isHunting()) {
            Vec3 post = pack.post(this.mob);
            if (post != null) this.go(post, 1.45, 1.5);
            this.face(target.position(), 20.0F);
            return;
        }
        if (this.pause <= 0) this.choose(level, target);
        if (this.attack == null) this.stalk(target, pack != null && pack.isRushing());
    }

    // --- Atacar ---

    private void choose(ServerLevel level, LivingEntity target) {
        double distance = this.mob.distanceTo(target);
        boolean sight = this.mob.hasLineOfSight(target);
        int[] weights = new int[this.attacks.size()];
        int total = 0;
        for (int i = 0; i < weights.length; i++) {
            if (this.attacks.get(i).isReady()) total += weights[i] = this.attacks.get(i).weight(target, distance, sight);
        }
        if (total <= 0) {
            this.pause = 5;
            return;
        }
        int roll = this.mob.getRandom().nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll >= 0) continue;
            this.begin(level, this.attacks.get(i), target);
            return;
        }
    }

    private void begin(ServerLevel level, PigAttack next, LivingEntity target) {
        this.stopAttack();
        this.mob.getNavigation().stop();
        this.state.mutantrework$setWish(Vec3.ZERO);
        this.attack = next;
        next.begin(level, target);
    }

    /** Empieza ya ese ataque, sin mirar si procede. */
    void force(Class<? extends PigAttack> type, LivingEntity target) {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        for (PigAttack next : this.attacks) if (type.isInstance(next)) this.begin(level, next, target);
    }

    private void stopAttack() {
        if (this.attack == null) return;
        PigAttack old = this.attack;
        this.attack = null;
        old.end();
        if (this.state.mutantrework$action() == old.action) this.state.mutantrework$setAction(PigAction.NONE);
        this.pause = Math.max(this.pause, (14 + this.mob.getRandom().nextInt(18)) / (this.state.mutantrework$has(ReworkedPig.STEEL) ? 2 : 1));
    }

    /** Tres segundos sin hacer nada, con estrellas. */
    void stun(ServerLevel level) {
        this.stopAttack();
        this.mob.setDeltaMovement(Vec3.ZERO);
        this.state.mutantrework$setAction(PigAction.STUNNED);
        Vfx.send(level, VfxType.DIZZY, this.mob.position(), Vec3.ZERO, 0.9F, 0xFFE27A, PigAction.STUNNED.duration, this.mob);
        this.mob.playSound(SoundEvents.ANVIL_LAND, 0.8F, 0.7F);
    }

    /** Sin ataque, sin arpon y sin aturdir. */
    boolean isFree() {
        return this.attack == null && this.hook == null && this.state.mutantrework$action() == PigAction.NONE
                && !this.state.mutantrework$has(ReworkedPig.HIDING);
    }

    public void addTrap(PigTrap trap) {
        this.traps.add(trap);
    }

    int countTraps() {
        this.traps.removeIf(Entity::isRemoved);
        return this.traps.size();
    }

    // --- Moverse ---

    private void look() {
        Player prey = this.hunt.update();
        if (prey != null && this.mob.getTarget() == prey) this.lonely = 0;
        LivingEntity target = this.mob.getTarget();
        if (target != null) {
            boolean lost = !PigCombat.canHarm(this.mob, target) || target.level() != this.mob.level()
                    || !(target instanceof Player && Hunt.isEndless()) && this.mob.distanceToSqr(target) > CHASE * CHASE;
            this.unseen = this.mob.hasLineOfSight(target) ? 0 : this.unseen + 10;
            if (lost || this.unseen > 600 && !Hunt.isEndless()) this.mob.setTarget(null);
            else return;
        }
        Player near = this.mob.level().getNearestPlayer(this.mob.getX(), this.mob.getY(), this.mob.getZ(), 32.0, other -> PigCombat.canHarm(this.mob, other));
        if (near != null && this.mob.hasLineOfSight(near)) {
            this.mob.setTarget(near);
            this.unseen = 0;
        }
    }

    private void idle(ServerLevel level) {
        this.state.mutantrework$setWish(Vec3.ZERO);
        if (this.state.mutantrework$surface() != Direction.DOWN) PigCrawler.drop(this.mob);
        if (this.mob.tickCount % 80 != 0 || !this.mob.getNavigation().isDone()) return;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.mob.getRandom().nextFloat() * 360.0F).scale(6.0);
        Vec3 spot = PigCombat.floor(this.mob, this.mob.position().add(way));
        this.mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.8);
        // Un trio que ya no tiene a nadie cerca no se queda para siempre
        this.lonely = level.getNearestPlayer(this.mob, 96.0) == null ? this.lonely + 80 : 0;
        if (this.lonely > FORGOTTEN) this.vanish();
    }

    /** Cada uno guarda su distancia. */
    private void stalk(LivingEntity target, boolean rushing) {
        double distance = this.mob.distanceTo(target);
        RiderRole role = this.state.mutantrework$role();
        double near = role == RiderRole.SHOOTER ? 9.0 : role == RiderRole.TRAPPER ? 6.0 : 0.0;
        double far = role == RiderRole.SHOOTER ? 16.0 : role == RiderRole.TRAPPER ? 11.0 : 2.4;
        boolean sight = this.unseen == 0;
        double speed = rushing && role != RiderRole.SHOOTER ? 1.6 : 1.2;
        if (Hunt.isFar(this.mob, target) && this.state.mutantrework$surface() == Direction.DOWN) {
            this.state.mutantrework$setWish(Vec3.ZERO);
            if (this.mob.tickCount % 10 == 0) Hunt.approach(this.mob, target, speed);
        } else if (distance > far || !sight) {
            this.go(target.position(), speed, far * 0.8);
        } else if (distance < near) {
            Vec3 back = this.mob.position().add(ZombieCombat.flat(target.position(), this.mob.position(), this.mob).scale(6.0));
            this.go(PigCombat.floor(this.mob, back), speed, 1.0);
        } else {
            // Da vueltas sin acercarse
            Vec3 way = ZombieCombat.flat(target.position(), this.mob.position(), this.mob);
            double side = (this.mob.tickCount / 100 + this.mob.getId()) % 2 == 0 ? 1.0 : -1.0;
            Vec3 spot = target.position().add(way.scale(distance)).add(-way.z * side * 4.0, 0.0, way.x * side * 4.0);
            this.go(PigCombat.floor(this.mob, spot), 1.0, 1.0);
        }
        this.mob.getLookControl().setLookAt(target, 30.0F, 40.0F);
    }

    /** Por el suelo busca camino; si lo para una pared, trepa. */
    private void go(Vec3 to, double speed, double stop) {
        Vec3 way = to.subtract(this.mob.position());
        double length = way.length();
        if (this.state.mutantrework$surface() != Direction.DOWN) {
            this.wallTicks++;
            boolean done = length < stop + 1.0 || this.wallTicks > 140;
            if (done) PigCrawler.drop(this.mob);
            this.state.mutantrework$setWish(done || length < 1.0E-4 ? Vec3.ZERO : way.scale(1.0 / length));
            return;
        }
        this.wallTicks = 0;
        // Solo trepa si el jugador esta mas arriba
        this.state.mutantrework$setWish(way.y > 2.5 && way.horizontalDistance() > 1.0E-2 ? new Vec3(way.x, 0.0, way.z).normalize() : Vec3.ZERO);
        if (length < stop) {
            this.mob.getNavigation().stop();
        } else if (this.mob.tickCount % 10 == 0 || this.mob.getNavigation().isDone() && this.mob.tickCount % 5 == 0) {
            this.mob.getNavigation().moveTo(to.x, to.y, to.z, speed);
        }
    }

    void face(Vec3 to, float turn) {
        if (this.state.mutantrework$surface() != Direction.DOWN) return;
        Vec3 way = to.subtract(this.mob.position());
        if (way.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), yaw, turn));
        this.mob.yBodyRot = this.mob.getYRot();
        this.mob.setYHeadRot(this.mob.getYRot());
    }

    /** Altura del techo sobre un punto, o NaN si no hay. */
    static double roof(Entity context, Vec3 pos, double reach) {
        Vec3 from = pos.add(0.0, 0.6, 0.0);
        var hit = context.level().clip(new ClipContext(from, from.add(0.0, reach, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
        return hit.getType() == HitResult.Type.MISS ? Double.NaN : hit.getLocation().y;
    }

    // --- Escondido ---

    private void hide(ServerLevel level, @Nullable HuntPack pack) {
        this.mob.getNavigation().stop();
        if (this.state.mutantrework$has(ReworkedPig.HANGING)) this.mob.setDeltaMovement(Vec3.ZERO);
        if ((this.mob.tickCount + this.mob.getId()) % 10 != 0) return;
        this.lonely = level.getNearestPlayer(this.mob, 96.0) == null ? this.lonely + 10 : 0;
        if (this.lonely > FORGOTTEN) {
            this.vanish();
            return;
        }
        Player near = level.getNearestPlayer(this.mob.getX(), this.mob.getY(), this.mob.getZ(), NOTICE, other -> PigCombat.canHarm(this.mob, other));
        if (near == null || !this.mob.hasLineOfSight(near)) return;
        if (pack != null) pack.alert(level, this.mob, near);
        else this.wake(level, near);
    }

    /** Corta la cuerda y cae. */
    void wake(ServerLevel level, LivingEntity target) {
        this.mob.setTarget(target);
        if (!this.state.mutantrework$has(ReworkedPig.HIDING)) return;
        boolean hanging = this.state.mutantrework$has(ReworkedPig.HANGING);
        this.state.mutantrework$set(ReworkedPig.HIDING, false);
        this.state.mutantrework$set(ReworkedPig.HANGING, false);
        this.pause = 40 + this.mob.getRandom().nextInt(30);
        if (this.rider != null) {
            Vfx.send(level, VfxType.SIGHT_LINE, this.rider.position(), new Vec3(target.getId(), 0.0, 0.0), 0.05F, Vfx.REDSTONE, 24, this.rider);
        }
        this.mob.playSound(SoundEvents.SPIDER_AMBIENT, 1.8F, 0.6F);
        if (hanging) {
            Vfx.send(level, VfxType.SILK_CUT, this.mob.position().add(0.0, 1.6, 0.0), new Vec3(0.0, 4.0, 0.0), 1.0F, 0xF4F4F0, 14, null);
            Vfx.send(level, VfxType.SHOCKWAVE, PigCombat.floor(this.mob, this.mob.position()), 1.8F, Vfx.DUST, 12);
            this.mob.playSound(SoundEvents.SHEEP_SHEAR, 1.4F, 0.8F);
        }
    }

    /** Se va sin dejar nada. */
    private void vanish() {
        if (this.rider != null) this.rider.discard();
        this.mob.discard();
    }

    // --- Golpes y arpon ---

    public void onHurt(ServerLevel level, DamageSource source) {
        HuntPack pack = this.pack();
        Entity attacker = source.getEntity();
        boolean shot = source.getDirectEntity() instanceof Projectile;
        if (this.state.mutantrework$has(ReworkedPig.HIDING)) {
            if (!(attacker instanceof Player player)) return;
            boolean far = player.distanceToSqr(this.mob) >= SCARE_FROM * SCARE_FROM;
            if (far && pack != null) pack.scareAll();
            else if (far) this.scare(true);
            else if (pack != null) pack.alert(level, this.mob, player);
            else this.wake(level, player);
            return;
        }
        if (this.state.mutantrework$has(ReworkedPig.WEAK)) return;
        if (pack != null && attacker != null) pack.hurt(level, this.mob);
        if (this.mob.getTarget() == null && attacker instanceof LivingEntity living && PigCombat.canHarm(this.mob, living)) this.mob.setTarget(living);
        // Una flecha lo tumba del techo
        if (shot && this.state.mutantrework$surface() == Direction.UP) {
            PigCrawler.drop(this.mob);
            this.stun(level);
        }
    }

    public boolean isHooked() {
        return this.hook != null;
    }

    public void setHook(@Nullable HookShot hook) {
        this.hook = hook;
        this.state.mutantrework$set(ReworkedPig.HANGING, false);
        PigCrawler.drop(this.mob);
    }

    /** El arpon arranca al jinete: sale volando con la vida que queda y el cerdo queda libre. */
    public void tearOff(ServerLevel level, Vec3 toPlayer) {
        PigHunter hunter = this.rider;
        this.hook = null;
        if (hunter == null) return;
        Vec3 at = this.mob.position().add(0.0, 1.2, 0.0);
        Vfx.send(level, VfxType.SADDLE_BREAK, at, toPlayer, 1.0F, 0x6B4226, 1, this.mob);
        this.mob.playSound(SoundEvents.LEASH_KNOT_BREAK, 2.0F, 0.6F);
        this.mob.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 2.0F, 0.6F);
        this.stopAttack();
        this.weaken(level);
        hunter.tearOff(level, this.mob, toPlayer.scale(0.9).add(0.0, 0.7, 0.0));
        this.rider = null;
    }

    private void weaken(ServerLevel level) {
        this.stopAttack();
        this.state.mutantrework$setAction(PigAction.NONE);
        for (int flag : new int[]{ReworkedPig.HIDING, ReworkedPig.HANGING}) this.state.mutantrework$set(flag, false);
        this.state.mutantrework$setWish(Vec3.ZERO);
        PigCrawler.drop(this.mob);
        this.state.mutantrework$set(ReworkedPig.WEAK, true);
        this.state.mutantrework$release();
    }

    /** Murio: suelta una baliza si llevaba a su jinete. */
    public void died() {
        this.stopAttack();
        if (this.rider == null || this.state.mutantrework$has(ReworkedPig.WEAK) || !(this.mob.level() instanceof ServerLevel level)) return;
        // Si estaba en el aire, no va de pasajero
        PigHunter last = this.rider;
        this.rider = null;
        if (last.isAlive()) last.dieWithPig(this.mob.damageSources().generic());
        level.addFreshEntity(new CallBeacon(level, this.mob.position().add(0.0, 0.5, 0.0), this.mob));
    }

    // --- Susto ---

    /** @param digs se entierra donde caiga, en vez de huir corriendo */
    public void scare(boolean digs) {
        if (this.state.mutantrework$has(ReworkedPig.SCARED)) return;
        this.stopAttack();
        this.state.mutantrework$setAction(PigAction.NONE);
        for (int flag : new int[]{ReworkedPig.HIDING, ReworkedPig.HANGING}) this.state.mutantrework$set(flag, false);
        this.state.mutantrework$set(ReworkedPig.SCARED, true);
        this.digs = digs;
        this.scaredTicks = 0;
        this.mob.goalSelector.removeAllGoals(goal -> true);
        this.mob.targetSelector.removeAllGoals(goal -> true);
        this.mob.setTarget(null);
        this.mob.playSound(SoundEvents.PIG_HURT, 2.0F, 1.4F);
        if (!digs) {
            this.mob.ejectPassengers();
            if (this.mob.level() instanceof ServerLevel level) Vfx.send(level, VfxType.SMOKE_BURST, this.mob.position(), 1.6F, Vfx.DUST, 1);
        }
    }

    private void flee(ServerLevel level) {
        if (this.scaredTicks < 0) this.digs = true; // cargado del disco a medio susto
        this.scaredTicks = Math.max(0, this.scaredTicks) + 1;
        this.state.mutantrework$setWish(Vec3.ZERO);
        PigCrawler.drop(this.mob);
        if (!this.digs) {
            Player near = level.getNearestPlayer(this.mob, 64.0);
            if (this.scaredTicks > 240 || this.scaredTicks > 60 && (near == null || near.distanceToSqr(this.mob) > 40.0 * 40.0)) {
                this.digs = true;
                this.scaredTicks = 1;
            } else if (near != null && this.scaredTicks % 10 == 1) {
                Vec3 to = this.mob.position().add(ZombieCombat.flat(near.position(), this.mob.position(), this.mob).scale(12.0));
                Vec3 spot = PigCombat.floor(this.mob, to);
                this.mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 2.0);
            }
            return;
        }
        this.mob.getNavigation().stop();
        if (!this.mob.onGround() && this.scaredTicks < 60) {
            this.scaredTicks = Math.min(this.scaredTicks, 59);
            if (this.mob.tickCount % 200 != 0) return;
        }
        if (this.scaredTicks < 60) this.scaredTicks = 60;
        // Un segundo escarbando
        if (this.scaredTicks % 4 == 0) Vfx.send(level, VfxType.BURROW, this.mob.position(), 1.2F, Vfx.DUST, 1);
        if (this.scaredTicks < 82) return;
        Vfx.send(level, VfxType.MOUND, this.mob.position(), 1.4F, Vfx.DUST, 60);
        this.vanish();
    }
}
