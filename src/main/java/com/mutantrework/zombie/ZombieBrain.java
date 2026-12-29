package com.mutantrework.zombie;

import com.mutantrework.coop.Feud;
import com.mutantrework.coop.Hunt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.coop.Boon;
import com.mutantrework.coop.BackTurret;
import com.mutantrework.coop.Convoy;
import com.mutantrework.coop.Allies;
import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.ArmorBearer;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.ai.goal.TrackSummonerGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Memoria de combate de un zombie mutante. Solo existe en el servidor y no se guarda, salvo el equipo. */
public final class ZombieBrain {
    private static final double CHASE_RANGE = 48.0;

    private final MutantZombie mob;
    private final List<GroundCrack> cracks = new ArrayList<>();
    private final List<ArmorBearer> bearers = new ArrayList<>();
    /** Jugador descubierto. Lo recuerda aunque se esconda. */
    @Nullable
    private Player prey;
    private final Hunt hunt;
    /** Ticks hasta poder atacar otra vez. */
    int pause;
    /** Rocas lanzadas sin que el objetivo se acerque. */
    int rocks;
    private boolean reachable = true;
    private boolean walled;
    private int horde;
    /** Primera etapa: a quien le toca atacar, a los golpes nuevos o a los del original. */
    private boolean newTurn;
    private int turnTicks;

    public final Allies allies;
    private final Convoy convoy;
    private final BackTurret turret;
    /** Ticks que le quedan al prestamo del hacha. 0: no la ha prestado. */
    private int loan;
    @Nullable
    private MutantSkeleton borrower;
    @Nullable
    private ThrownAxe loanAxe;
    /** Ticks en los que debe saltar porque un esqueleto lo lanza con el ancla. */
    int flung;

    /** Ticks que lleva el objetivo tras una pared. */
    private int hiddenTicks;
    /** Ya recibio el nucleo del creeper. */
    private boolean powered;
    private float shield;
    /** Ticks hasta que vuelve el escudo roto. Derribado no piensa, asi que no bajan. */
    private int shieldWait;
    private int shieldHitAt = -100;
    private float shieldHit;

    public ZombieBrain(MutantZombie mob) {
        this.mob = mob;
        this.allies = new Allies(mob);
        this.hunt = new Hunt(mob, CHASE_RANGE);
        this.convoy = new Convoy(mob);
        this.turret = new BackTurret(mob);
    }

    /** Cada tick con vida, despues de los goals. */
    public void think() {
        if (this.pause > 0) this.pause--;
        if (this.mob.isAnimationPlaying()) this.turnTicks = 0;
        else if (this.turnTicks++ == 0) this.newTurn = this.mob.getRandom().nextInt(5) < 2;
        else if (this.turnTicks > 40) this.newTurn = false;
        this.cracks.removeIf(crack -> !crack.tick());
        if (this.flung > 0) this.flung--;
        this.allies.tick();
        if (this.loan > 0 && (--this.loan == 0 || this.loan % 10 == 0 && this.isAxeLost())) this.recoverAxe();
        if (Stage.isEnd(this.mob) && this.mob.level() instanceof ServerLevel level) {
            if (this.mob.tickCount % 10 == 0 && ReworkConfig.COOP.get()) this.convoy.tick(level, this.allies);
            if (Boon.TURRET.in(this.mob)) this.turret.tick(level);
        }
        if (Boon.CORE.in(this.mob)) this.power();
        if (this.mob.tickCount % 10 == 0) this.remember();
        if (this.mob.tickCount % 20 == 0) this.look();
    }

    /** Los golpes del original salen en cuanto hay contacto: sin turnos no dejarian sitio a los nuevos. */
    public boolean usesOldAttack() {
        if (!Stage.isStart(this.mob) || this.newTurn) return false;
        // Primero pide su equipo
        return !ReworkConfig.ZOMBIE_GEAR.get() || !Feud.isWorthy(this.mob, this.mob.getTarget()) || this.missing().isEmpty();
    }

    private void remember() {
        this.bearers.removeIf(ArmorBearer::isRemoved);
        LivingEntity target = this.mob.getTarget();
        if (target != null && !(target instanceof Player) && !this.isValid(target)) this.mob.setTarget(null);
        this.prey = this.hunt.update();
    }

    private boolean isValid(LivingEntity entity) {
        return ZombieCombat.canHarm(entity) && entity.level() == this.mob.level()
                && this.mob.distanceToSqr(entity) < CHASE_RANGE * CHASE_RANGE;
    }

    /** Una vez por segundo: si hay camino, si estorba una pared y cuantos zombies quedan. */
    private void look() {
        LivingEntity target = this.mob.getTarget();
        this.reachable = true;
        this.walled = false;
        if (target == null) {
            this.hiddenTicks = 0;
            return;
        }
        // De lejos solo se acerca: ni camino entero ni paredes que mirar
        if (Hunt.isFar(this.mob, target)) {
            this.hiddenTicks = 0;
            return;
        }
        if (this.mob.distanceToSqr(target) > 9.0 || Math.abs(target.getY() - this.mob.getY()) > 2.0) {
            Path path = this.mob.getNavigation().createPath(target, 1);
            this.reachable = path != null && path.canReach();
        }
        boolean hidden = !this.mob.hasLineOfSight(target);
        this.hiddenTicks = hidden && this.hunts(target) ? this.hiddenTicks + 20 : 0;
        if (this.hunts(target) && (!this.reachable || hidden && this.mob.distanceToSqr(target) < 16.0)) {
            this.walled = !WallBreaker.obstacles(this.mob, target, false).isEmpty();
        }
        this.horde = this.mob.level().getEntitiesOfClass(Zombie.class, this.mob.getBoundingBox().inflate(40.0),
                zombie -> zombie.isAlive() && zombie.getTags().contains(HordeEquipment.TAG)).size();
    }

    /** El jugador al que ya descubrio, o el jefe con el que pelea. */
    private boolean hunts(LivingEntity target) {
        return target == this.prey || Feud.rival(this.mob) == target;
    }

    boolean isReachable() {
        return this.reachable;
    }

    /** Hay una pared o suelo que romper entre el y un jugador ya descubierto. */
    boolean isWalled() {
        return this.walled;
    }

    /** Lleva un par de segundos sin ver a un jugador ya descubierto. */
    boolean isHidden() {
        LivingEntity target = this.mob.getTarget();
        return this.hiddenTicks >= 40 && target != null && !this.mob.hasLineOfSight(target);
    }

    void checkWall(LivingEntity target) {
        this.walled = this.hunts(target) && !WallBreaker.obstacles(this.mob, target, false).isEmpty()
                && (!this.mob.hasLineOfSight(target) || !this.reachable);
    }

    @Nullable
    Player prey() {
        return this.prey;
    }

    int hordeRoom() {
        return Math.max(0, ReworkConfig.ZOMBIE_HORDE_MAX.get() - this.horde);
    }

    void addCrack(GroundCrack crack) {
        this.cracks.add(crack);
    }

    // --- Ayuda del esqueleto ---

    /** Un ancla lo engancho: salta sobre {@code prey} en cuanto pueda. */
    public void fling(LivingEntity prey) {
        this.mob.setTarget(prey);
        this.flung = 40;
        this.pause = 0;
    }

    void lend(@Nullable MutantSkeleton skeleton, ThrownAxe axe) {
        this.loan = 640;
        this.borrower = skeleton;
        this.loanAxe = axe;
    }

    /** El esqueleto la lanzo de vuelta. */
    public void track(ThrownAxe axe) {
        this.loanAxe = axe;
    }

    public void endLoan() {
        this.loan = 0;
        this.borrower = null;
        this.loanAxe = null;
    }

    /** Ni vuela ni la tiene el esqueleto. */
    private boolean isAxeLost() {
        return (this.loanAxe == null || this.loanAxe.isRemoved()) && (this.borrower == null || !this.borrower.isAlive()
                || !ReworkedSkeleton.of(this.borrower).mutantrework$flag(ReworkedSkeleton.HOLDS_AXE));
    }

    private void recoverAxe() {
        if (this.borrower != null) SkeletonBrain.dropAxe(this.borrower);
        if (this.loanAxe != null) this.loanAxe.discard();
        this.endLoan();
        if (!this.hasAxe()) this.equip(Gear.AXE);
    }

    // --- Nucleo del creeper ---

    private void power() {
        if (!this.powered) {
            // La armadura se rehace entera
            this.powered = true;
            ReworkedZombie zombie = ReworkedZombie.of(this.mob);
            zombie.mutantrework$restoreGear();
            zombie.mutantrework$setGear(zombie.mutantrework$gear() | Gear.ALL & ~Gear.AXE.mask());
            if (this.mob.level() instanceof ServerLevel level) {
                Vfx.send(level, VfxType.ELECTRIC, this.mob.position(), Vec3.ZERO, 1.6F, Vfx.CREEPER_CHARGED, 24, this.mob);
            }
            this.mob.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0F, 0.5F);
            this.shieldWait = 20;
        }
        if (this.shield > 0.0F || ReworkConfig.ENERGY_SHIELD.get() <= 0 || --this.shieldWait > 0) return;
        this.shield = ReworkConfig.ENERGY_SHIELD.get();
        ReworkedZombie.of(this.mob).mutantrework$setShield(1.0F);
        if (this.mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.SHELL, this.mob.getBoundingBox().getCenter(), 3.2F, Vfx.CREEPER_CHARGED, 10);
        }
        this.mob.playSound(SoundEvents.BEACON_ACTIVATE, 2.0F, 1.3F);
    }

    /** Lo que el escudo de energia no para de un golpe. */
    float absorb(ServerLevel level, DamageSource source, float amount) {
        if (this.shield <= 0.0F || amount <= 0.0F) return amount;
        // La misma tregua de medio segundo que da el juego entre dos golpes: el fuego y las zonas pegan cada tick
        float fresh = this.mob.tickCount - this.shieldHitAt < 10 ? Math.max(0.0F, amount - this.shieldHit) : amount;
        if (fresh <= 0.0F) return 0.0F;
        if (fresh == amount) this.shieldHitAt = this.mob.tickCount;
        this.shieldHit = amount;
        float left = Math.max(0.0F, fresh - this.shield);
        this.shield -= fresh;
        ReworkedZombie.of(this.mob).mutantrework$setShield(this.shield / Math.max(1.0F, ReworkConfig.ENERGY_SHIELD.get()));
        if (this.shield <= 0.0F) {
            this.shield = 0.0F;
            this.shieldWait = ReworkConfig.ENERGY_SHIELD_WAIT.get();
            Vfx.send(level, VfxType.SHATTER, this.mob.getBoundingBox().getCenter(), 2.6F, Vfx.CREEPER_CHARGED, 1);
            this.mob.playSound(SoundEvents.GLASS_BREAK, 3.0F, 0.5F);
            this.mob.playSound(SoundEvents.BEACON_DEACTIVATE, 2.0F, 1.2F);
            return left;
        }
        Vec3 from = source.getSourcePosition();
        Vec3 way = from == null ? ZombieCombat.facing(this.mob) : ZombieCombat.flat(this.mob.position(), from, this.mob);
        Vec3 point = this.mob.position().add(way.scale(1.5)).add(0.0, 1.8, 0.0);
        Vfx.send(level, VfxType.PLATE_HIT, point, way, 1.3F, Vfx.CREEPER_CHARGED, 7, null);
        this.mob.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2.0F, 0.7F);
        return 0.0F;
    }

    public void save(CompoundTag tag) {
        if (!this.powered) return;
        tag.putFloat("MutantReworkShield", this.shield);
        tag.putInt("MutantReworkShieldWait", this.shieldWait);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("MutantReworkShield")) return;
        this.powered = true;
        this.shield = Math.min(tag.getFloat("MutantReworkShield"), ReworkConfig.ENERGY_SHIELD.get());
        this.shieldWait = tag.getInt("MutantReworkShieldWait");
        ReworkedZombie.of(this.mob).mutantrework$setShield(this.shield / Math.max(1.0F, ReworkConfig.ENERGY_SHIELD.get()));
    }

    // --- Equipo ---

    /** Piezas que faltan y que nadie trae ya. */
    List<Gear> missing() {
        List<Gear> missing = new ArrayList<>();
        int worn = ReworkedZombie.of(this.mob).mutantrework$gear();
        for (Gear gear : Gear.values()) {
            if (gear.in(worn) || gear == Gear.AXE && this.loan > 0) continue;
            boolean coming = false;
            for (ArmorBearer bearer : this.bearers) coming |= !bearer.isRemoved() && bearer.piece() == gear;
            if (!coming) missing.add(gear);
        }
        return missing;
    }

    boolean hasAxe() {
        return Gear.AXE.in(ReworkedZombie.of(this.mob).mutantrework$gear());
    }

    void summonBearer(ServerLevel level, Gear gear, Vec3 pos) {
        ArmorBearer bearer = new ArmorBearer(this.mob, gear, pos);
        this.bearers.add(bearer);
        level.addFreshEntity(bearer);
    }

    /** Un portador entrega su pieza. */
    public void equip(Gear gear) {
        setGear(this.mob, gear, true);
        if (this.mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.FORGE, this.mob.position().add(0.0, this.mob.getBbHeight() * gear.height, 0.0), 1.6F, ZombieCombat.fire(this.mob), 1);
        }
        this.mob.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0F, 0.6F);
        this.mob.playSound(SoundEvents.ANVIL_USE, 0.7F, 0.7F);
    }

    /** Lo derribaron: se le cae una pieza, pero sigue igual de protegido. */
    public void loseArmor() {
        if (!ReworkConfig.ZOMBIE_LOSE_ARMOR.get() || Stage.isStart(this.mob) || !(this.mob.level() instanceof ServerLevel level)) return;
        ReworkedZombie zombie = ReworkedZombie.of(this.mob);
        List<Gear> shown = new ArrayList<>();
        for (Gear gear : Gear.values()) if (gear != Gear.AXE && gear.in(zombie.mutantrework$shownGear())) shown.add(gear);
        if (shown.isEmpty()) return;
        Gear gear = shown.get(this.mob.getRandom().nextInt(shown.size()));
        zombie.mutantrework$loseGear(gear);
        Vec3 pos = this.mob.position().add(0.0, this.mob.getBbHeight() * gear.height, 0.0);
        Vec3 way = Vec3.directionFromRotation(0.0F, this.mob.getRandom().nextInt(360));
        Vfx.send(level, VfxType.PART, pos, way.scale(0.2).add(0.0, 0.4, 0.0),
                Vfx.GEAR_PART + gear.ordinal() + Gear.look(this.mob) * Gear.values().length, 0xFFFFFF, 120, null);
        Vfx.send(level, VfxType.FORGE, pos, 1.8F, ZombieCombat.fire(this.mob), 1);
        this.mob.playSound(SoundEvents.ITEM_BREAK, 2.0F, 0.6F);
        this.mob.playSound(SoundEvents.ANVIL_LAND, 1.0F, 0.6F);
    }

    public static void setGear(MutantZombie mob, Gear gear, boolean worn) {
        ReworkedZombie zombie = ReworkedZombie.of(mob);
        int gears = zombie.mutantrework$gear();
        zombie.mutantrework$setGear(worn ? gears | gear.mask() : gears & ~gear.mask());
    }

    public static void applyArmor(MutantZombie mob, int worn) {
        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        if (armor == null) return;
        armor.addOrUpdateTransientModifier(new AttributeModifier(MutantRework.id("zombie_gear"), Gear.armor(worn, Stage.of(mob)),
                AttributeModifier.Operation.ADD_VALUE));
    }

    // --- Horda ---

    /** El portador, ya sin su carga, se une a la horda si queda sitio. */
    public void spawnSoldier(Vec3 pos, float yaw) {
        if (this.hordeRoom() <= 0 || !(this.mob.level() instanceof ServerLevel level)) return;
        Zombie zombie = HordeEquipment.randomType(this.mob.getRandom()).create(level);
        if (zombie == null) return;
        zombie.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(pos)), MobSpawnType.MOB_SUMMONED, HordeEquipment.adults());
        HordeEquipment.equip(zombie, Stage.of(this.mob));
        zombie.goalSelector.addGoal(0, new TrackSummonerGoal(zombie, this.mob));
        level.addFreshEntity(zombie);
        this.horde++;
    }
}
