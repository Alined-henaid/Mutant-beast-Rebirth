package com.mutantrework.skeleton;

import com.mutantrework.stage.Staged;
import com.mutantrework.entity.Courier;
import com.mutantrework.coop.Feud;
import com.mutantrework.coop.Hunt;
import com.mutantrework.zombie.ZombieCombat;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.coop.Boon;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import java.util.UUID;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import com.mutantrework.zombie.ZombieBrain;
import com.mutantrework.zombie.ReworkedZombie;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.coop.Allies;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.Flare;
import com.mutantrework.entity.NetTrap;
import com.mutantrework.entity.SeveredArm;
import com.mutantrework.entity.SkeletonTrap;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Memoria de combate de un esqueleto mutante. Solo existe en el servidor y no se guarda. */
public final class SkeletonBrain {
    /** Con las botas: cada cuanto sube del todo y cuanto se queda. */
    private static final int SOAR_EVERY = 200;
    private static final int SOAR_TICKS = 100;
    private static final double CHASE_RANGE = 56.0;
    private static final double CLOSE = 7.0;
    private static final double ARM_RANGE = 40.0;
    private static final String HOLDER_TAG = "MutantReworkArmHolder";
    private static final int HOLDER_PATIENCE = 1200;

    private final MutantSkeleton mob;
    private final List<SkeletonTrap> traps = new ArrayList<>();
    /** Jugador descubierto. Lo recuerda aunque se esconda. */
    @Nullable
    private Player prey;
    private final Hunt hunt;
    /** Ticks hasta poder atacar otra vez. */
    int pause;
    /** Acaba de descubrir a un jugador y aun no lo ha mostrado. */
    boolean surprised;
    /** Bengala que acaba de atrapar al llegar. */
    @Nullable
    Flare caught;
    /** Golpes de mano acertados seguidos. */
    private int strikes;
    private int strikeTicks;
    /** Ticks que lleva el objetivo cubriendose. */
    private int shieldTicks;
    /** Ticks que lleva el jugador fuera de la vista. */
    private int hiddenTicks;
    private boolean reachable = true;
    @Nullable
    private SeveredArm arm;
    @Nullable
    private NetTrap net;
    /** Escondido y agarrado a un sitio. Un golpe lo descubre. */
    boolean stalking;
    boolean discovered;
    /** Ticks que lleva el objetivo cerca. */
    private int closeTicks;
    /** Ticks hasta poder dar otro salto. */
    int dashWait;
    /** Ticks que descansa quieto tras un salto. */
    int rest;
    /** Va a por el cuerpo a cuerpo. */
    boolean rushing;

    /** Ticks que sigue bajo tras un golpe cuerpo a cuerpo, para no subir y bajar entre uno y otro. */
    private int lowTicks;
    /** Ticks de pelea hasta la siguiente subida, y los que le quedan arriba. */
    private int soarWait = SOAR_EVERY;
    private int soarTicks;

    /** Lineas de fuego de sus ultimos dash. */
    private final List<FireTrail> fires = new ArrayList<>();
    /** Mejora que le traen y lleva demasiado tiempo en camino. */
    @Nullable
    private Courier parcel;

    final Allies allies;
    /** Zombie del que tiene el hacha, y ticks que lleva con ella. */
    @Nullable
    private MutantZombie axeOwner;
    private int axeTicks;
    /** Ticks que espera quieto de ataques a que le llegue el hacha. */
    private int awaiting;
    /** Zombie que lleva su brazo en la espalda. Se guarda. */
    @Nullable
    private UUID holder;
    private int holderGone;
    /** Ese zombie murio: ya puede reponer el brazo. */
    private boolean regrow;

    public SkeletonBrain(MutantSkeleton mob) {
        this.mob = mob;
        this.allies = new Allies(mob);
        this.hunt = new Hunt(mob, CHASE_RANGE);
    }

    /** Cada tick con vida, despues de los goals. */
    public void think() {
        if (this.pause > 0) this.pause--;
        if (this.dashWait > 0) this.dashWait--;
        if (this.rest > 0) this.rest--;
        this.allies.tick();
        if (this.awaiting > 0) this.awaiting--;
        if (Hover.hasBoots(this.mob)) {
            this.mob.resetFallDistance();
            this.soar();
        }
        // Escondido no se oyen las botas
        if (this.mob.tickCount % 24 == 0 && !this.stalking && Hover.isOn(this.mob)) this.mob.playSound(SoundEvents.FIRECHARGE_USE, 0.18F, 0.5F);
        if (!this.fires.isEmpty() && this.mob.level() instanceof ServerLevel level) this.fires.removeIf(fire -> !fire.tick(level));
        if (this.holdsAxe()) {
            this.axeTicks++;
            this.rushing = true;
            if (this.axeOwner == null || this.axeOwner.isRemoved()) dropAxe(this.mob);
        }
        if (this.holder != null && this.mob.tickCount % 20 == 0) this.watchHolder();
        if (this.strikeTicks > 0 && --this.strikeTicks == 0) this.strikes = 0;
        LivingEntity target = this.mob.getTarget();
        if (target != null && target.isBlocking()) this.shieldTicks++;
        else if (this.shieldTicks > 0) this.shieldTicks = Math.max(0, this.shieldTicks - 3);
        if (target != null && !this.stalking && !this.isNetting(target) && this.mob.distanceToSqr(target) < CLOSE * CLOSE) this.closeTicks++;
        else if (this.closeTicks > 0) this.closeTicks = Math.max(0, this.closeTicks - 2);
        if (this.mob.tickCount % 10 == 0) this.remember();
        if (this.mob.tickCount % 20 == 0) this.look();
    }

    private void remember() {
        this.traps.removeIf(SkeletonTrap::isRemoved);
        LivingEntity target = this.mob.getTarget();
        if (target != null && !(target instanceof Player) && !this.isValid(target)) this.mob.setTarget(null);
        Player found = this.hunt.update();
        if (found == null) {
            if (this.prey != null) this.forget();
        } else {
            if (this.prey == null) this.discover(found);
            this.prey = found;
        }
        target = this.mob.getTarget();
        // El Warden o el Wither con el que pelea cuenta igual que el jugador
        this.hiddenTicks = target != null && (target == this.prey || Feud.rival(this.mob) == target) && !this.stalking
                && !this.mob.hasLineOfSight(target) ? this.hiddenTicks + 10 : 0;
    }

    private void discover(Player player) {
        this.prey = player;
        this.hunt.mark(player);
        this.surprised = true;
        this.traps.forEach(SkeletonTrap::recall);
        ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.EYE, true);
    }

    private void forget() {
        this.prey = null;
        this.surprised = false;
        this.strikes = 0;
        ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.EYE, false);
    }

    private boolean isValid(LivingEntity entity) {
        return SkeletonCombat.canHarm(entity) && entity.level() == this.mob.level()
                && this.mob.distanceToSqr(entity) < CHASE_RANGE * CHASE_RANGE;
    }

    /** Una vez por segundo: si hay camino hasta el objetivo y si el brazo quedo demasiado lejos. */
    private void look() {
        if (this.arm != null && !this.arm.isRemoved() && this.arm.distanceToSqr(this.mob) > ARM_RANGE * ARM_RANGE) this.arm.discard();
        LivingEntity target = this.mob.getTarget();
        this.reachable = true;
        if (target == null || this.stalking || this.hiddenTicks == 0 || Hunt.isFar(this.mob, target)) return;
        Path path = this.mob.getNavigation().createPath(target, 1);
        this.reachable = path != null && path.canReach();
    }

    /** Algo le dice donde esta un jugador: una trampa que salta. */
    public static void alert(MutantSkeleton mob, Player player) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain == null || !mob.isAlive() || !SkeletonCombat.canHarm(player)) return;
        if (brain.prey == null) brain.discover(player);
        else if (brain.prey == player) brain.hunt.mark(player);
        if (!(mob.getTarget() instanceof Player)) mob.setTarget(player);
    }

    /** Lo golpearon. */
    void onHurt() {
        if (this.stalking) this.discovered = true;
    }

    boolean isCalm() {
        return this.prey == null && this.mob.getTarget() == null;
    }

    boolean isShielding() {
        return this.shieldTicks >= ReworkConfig.SKELETON_SHIELD_PATIENCE.get();
    }

    void forgetShield() {
        this.shieldTicks = 0;
    }

    /** El jugador lleva un rato escondido donde no puede llegar, o mucho rato a secas. */
    boolean isHiding() {
        return this.hiddenTicks >= 60 && !this.reachable || this.hiddenTicks >= 240;
    }

    /** El objetivo lleva demasiado rato encima. Si esta por atraparlo, aguanta un poco mas. */
    boolean isCrowded() {
        return this.closeTicks >= ReworkConfig.SKELETON_RETREAT_TICKS.get() + (this.wantsGrab() ? 60 : 0);
    }

    void forgetCrowd() {
        this.closeTicks = 0;
    }

    // --- Golpes y red ---

    void countStrike() {
        this.strikes++;
        this.strikeTicks = 300;
    }

    boolean wantsGrab() {
        return this.strikes >= 3;
    }

    void forgetStrikes() {
        this.strikes = 0;
    }

    void setNet(NetTrap net) {
        this.net = net;
    }

    boolean isNetting(LivingEntity target) {
        return this.net != null && !this.net.isRemoved() && this.net.holds(target);
    }

    // --- Trampas ---

    /** Cuenta como suya una trampa y la pone en el mundo. */
    public static void addTrap(MutantSkeleton mob, SkeletonTrap trap) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain == null) return;
        brain.traps.add(trap);
        mob.level().addFreshEntity(trap);
    }

    int count(SkeletonTrap.Kind kind) {
        int count = 0;
        for (SkeletonTrap trap : this.traps) if (!trap.isRemoved() && trap.kind() == kind) count++;
        return count;
    }

    /** Si el punto queda lejos de las trampas que ya puso. */
    boolean isClear(Vec3 pos, double distance) {
        for (SkeletonTrap trap : this.traps) {
            if (!trap.isRemoved() && trap.distanceToSqr(pos) < distance * distance) return false;
        }
        return true;
    }

    // --- Hacha del zombie ---

    /** Libre para atrapar el hacha que le lancen. */
    public static boolean canCatch(MutantSkeleton mob) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        return brain != null && brain.hasArm() && !brain.stalking && !brain.isAxeBusy() && !mob.isAnimationPlaying() && !mob.isInvisible();
    }

    public static void awaitAxe(MutantSkeleton mob) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain != null) brain.awaiting = 110;
    }

    /** @return si la agarro */
    public static boolean takeAxe(MutantSkeleton mob, MutantZombie owner) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain == null || !brain.hasArm() || brain.holdsAxe()) return false;
        brain.awaiting = 0;
        brain.axeOwner = owner;
        brain.axeTicks = 0;
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(mob);
        int traits = ((Staged) mob).mutantrework$traits() & ~ReworkedSkeleton.ROBOT_AXE;
        ((Staged) mob).mutantrework$syncTraits(Boon.CORE.in(owner) ? traits | ReworkedSkeleton.ROBOT_AXE : traits);
        skeleton.mutantrework$setFlag(ReworkedSkeleton.HOLDS_AXE, true);
        mob.playSound(SoundEvents.TRIDENT_RETURN, 2.0F, 0.6F);
        mob.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0F, 0.6F);
        return true;
    }

    public static void dropAxe(MutantSkeleton mob) {
        ReworkedSkeleton.of(mob).mutantrework$setFlag(ReworkedSkeleton.HOLDS_AXE, false);
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain != null) brain.axeOwner = null;
    }

    boolean holdsAxe() {
        return ReworkedSkeleton.of(this.mob).mutantrework$flag(ReworkedSkeleton.HOLDS_AXE);
    }

    /** Espera a que le llegue el hacha: ningun ataque lo puede pillar ocupado. */
    boolean isAwaitingAxe() {
        return this.awaiting > 0;
    }

    /** La tiene o la esta esperando. */
    boolean isAxeBusy() {
        return this.awaiting > 0 || this.holdsAxe();
    }

    boolean wantsToss() {
        return this.holdsAxe() && this.axeTicks > 160 && this.axeOwner != null && this.axeOwner.isAlive();
    }

    boolean isTired() {
        return this.axeTicks > 280;
    }

    void tossAxe(ServerLevel level, Vec3 from, Vec3 dir, LivingEntity prey) {
        MutantZombie owner = this.axeOwner;
        dropAxe(this.mob);
        if (owner == null || !owner.isAlive()) return;
        ThrownAxe axe = new ThrownAxe(owner, from, dir, null).boomerang(prey, null);
        level.addFreshEntity(axe);
        ZombieBrain brain = ReworkedZombie.of(owner).mutantrework$brain();
        if (brain != null) brain.track(axe);
    }

    // --- Brazo ---

    /** Un zombie mutante se puso su brazo en la espalda. */
    public void giveArm(MutantZombie zombie) {
        this.arm = null;
        this.holder = zombie.getUUID();
        this.holderGone = 0;
        this.mob.getPersistentData().putUUID(HOLDER_TAG, this.holder);
        zombie.getPersistentData().putUUID(HOLDER_TAG, this.mob.getUUID());
        ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.ARM_LOST, true);
    }

    /** Al cargar el mundo: si un zombie tiene su brazo, sigue sin el. */
    public static void recallArm(MutantSkeleton mob) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain == null || !mob.getPersistentData().hasUUID(HOLDER_TAG)) return;
        brain.holder = mob.getPersistentData().getUUID(HOLDER_TAG);
        ReworkedSkeleton.of(mob).mutantrework$setFlag(ReworkedSkeleton.ARM_LOST, true);
    }

    /** Murio un zombie con torreta: el esqueleto que perdio ese brazo puede reponerlo. */
    public static void zombieGone(ServerLevel level, MutantZombie zombie) {
        if (!zombie.getPersistentData().hasUUID(HOLDER_TAG)) return;
        if (!(level.getEntity(zombie.getPersistentData().getUUID(HOLDER_TAG)) instanceof MutantSkeleton mob)) return;
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain != null && zombie.getUUID().equals(brain.holder)) brain.release();
    }

    /** Por si el zombie desaparecio lejos o en otra sesion. */
    private void watchHolder() {
        if (!(this.mob.level() instanceof ServerLevel level) || this.holder == null) return;
        if (level.getEntity(this.holder) != null) this.holderGone = 0;
        else if ((this.holderGone += 20) > HOLDER_PATIENCE) this.release();
    }

    private void release() {
        this.holder = null;
        this.regrow = true;
        this.mob.getPersistentData().remove(HOLDER_TAG);
    }

    void setArm(@Nullable SeveredArm arm) {
        this.arm = arm;
        this.regrow = false;
        ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.ARM_LOST, arm != null || this.holder != null);
    }

    boolean hasArm() {
        return this.arm == null && this.holder == null && !this.regrow;
    }

    boolean isArmDestroyed() {
        return this.regrow || this.arm != null && (this.arm.isRemoved() || this.arm.isDeadOrDying());
    }

    // --- Botas propulsoras ---

    private void soar() {
        if (Hover.isMelee(this.mob)) this.lowTicks = 30;
        else if (this.lowTicks > 0) this.lowTicks--;
        if (this.soarTicks > 0) {
            this.soarTicks--;
            return;
        }
        if (this.mob.getTarget() == null || !ReworkConfig.BOOTS_SOAR.get() || --this.soarWait > 0) return;
        // En pleno ataque a ras de suelo, espera
        if (this.lowTicks > 0 || this.stalking || this.isAxeBusy() || !Hover.isOn(this.mob)) return;
        this.soarWait = SOAR_EVERY - 40 + this.mob.getRandom().nextInt(80);
        this.soarTicks = SOAR_TICKS;
        this.mob.playSound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F);
    }

    /** Altura a la que quiere ir, si hay sitio. */
    public float hoverHeight() {
        return this.stalking ? 0.0F : this.lowTicks > 0 ? Hover.LOW : this.soarTicks > 0 ? Hover.HIGH : Hover.HEIGHT;
    }

    /** Demasiado alto para un ataque a ras de suelo. */
    boolean isAloft() {
        return this.soarTicks > 0 || Hover.lift(this.mob) > Hover.HEIGHT + 0.5;
    }

    /** Sale disparado hacia {@code goal}: con las botas, deja el suelo ardiendo. */
    void burnPath(ServerLevel level, Vec3 goal) {
        if (!Hover.hasBoots(this.mob) || !ReworkConfig.DASH_FIRE.enabled().get()) return;
        FireTrail trail = FireTrail.start(level, this.mob, goal);
        if (trail != null) this.fires.add(trail);
    }

    // --- Mejoras en camino ---

    /** Un mensajero lleva demasiado tiempo andando: que vaya a buscarlo con el arpon. */
    public static void fetch(MutantSkeleton mob, Courier courier) {
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain != null) brain.parcel = courier;
    }

    @Nullable
    Courier parcel() {
        if (this.parcel != null && (this.parcel.isRemoved() || !this.parcel.isAlive() || this.parcel.isHooked())) this.parcel = null;
        return this.parcel;
    }

    /** Suspendido en el aire. Es un modificador temporal: al recargar el mundo vuelve a pesar. */
    static void setWeightless(MutantSkeleton mob, boolean on) {
        AttributeInstance gravity = mob.getAttribute(Attributes.GRAVITY);
        if (gravity == null) return;
        gravity.removeModifier(MutantRework.id("cling"));
        if (on) gravity.addTransientModifier(new AttributeModifier(MutantRework.id("cling"), -1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
