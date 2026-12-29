package com.mutantrework.golem;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.FrostHold;
import com.mutantrework.entity.GolemShot;
import com.mutantrework.entity.MiniGolem;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Combate, experiencia, equipo y derribo del golem de nieve. Solo servidor. */
public final class GolemBrain {
    /** Las piezas 0-4 son del esqueleto; el 5 es el hacha, el huevo o la mano. */
    static final int GEAR_SLOT = 5;
    /** La ballesta, que es el arma del equipo del esqueleto. */
    static final int BOW_SLOT = 4;
    /** Chemical X con la que se levanta solo. */
    static final int POTION_SLOT = 6;
    /** Ticks que pasa en el suelo antes de tomarsela. */
    private static final int SELF_REVIVE = 40;
    private static final double BASE_HEALTH = 80.0;
    private static final double MELEE = 4.6;

    private final MutantSnowGolem mob;
    private final ReworkedGolem state;
    final NonNullList<ItemStack> items = NonNullList.withSize(7, ItemStack.EMPTY);
    private final int[] ready = new int[GolemAction.values().length];
    /** Cuanto lleva helado cada uno por el aliento. */
    private final Map<Integer, Integer> frost = new HashMap<>();
    private int xp;
    private int downTicks;
    private int sipTicks;
    @Nullable
    private BlockPos anchor;
    @Nullable
    private LivingEntity prey;
    private Vec3 aim = Vec3.ZERO;
    private boolean fresh = true;

    public GolemBrain(MutantSnowGolem mob) {
        this.mob = mob;
        this.state = ReworkedGolem.of(mob);
    }

    // --- Guardado ---

    public void save(CompoundTag tag) {
        CompoundTag own = new CompoundTag();
        own.putInt("state", this.state.mutantrework$state());
        own.putInt("xp", this.xp);
        own.putInt("down", this.downTicks);
        if (this.anchor != null) own.put("anchor", NbtUtils.writeBlockPos(this.anchor));
        ContainerHelper.saveAllItems(own, this.items, this.mob.registryAccess());
        tag.put("mutantrework:golem", own);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("mutantrework:golem")) return;
        CompoundTag own = tag.getCompound("mutantrework:golem");
        this.state.mutantrework$setState(own.getInt("state"));
        this.xp = own.getInt("xp");
        this.downTicks = own.getInt("down");
        this.anchor = NbtUtils.readBlockPos(own, "anchor").orElse(null);
        this.items.clear();
        ContainerHelper.loadAllItems(own, this.items, this.mob.registryAccess());
        this.state.mutantrework$setDowned(Mth.positiveCeilDiv(this.downTicks, 20));
    }

    // --- Nivel ---

    public int xp() {
        return this.xp;
    }

    /** Vida de enemigos que hace falta matar para el siguiente nivel. */
    public int needed() {
        int base = ReworkConfig.GOLEM_XP.get();
        return base + base / 2 * this.state.mutantrework$level();
    }

    /** Tanto por ciento hasta el siguiente nivel. */
    int progress() {
        return this.state.mutantrework$level() >= ReworkedGolem.MAX_LEVEL ? 100 : this.xp * 100 / Math.max(1, this.needed());
    }

    public void addXp(int amount) {
        if (!ReworkConfig.GOLEM_LEVELS.get()) return;
        this.xp += Math.max(0, amount);
        while (this.state.mutantrework$level() < ReworkedGolem.MAX_LEVEL && this.xp >= this.needed()) {
            this.xp -= this.needed();
            this.setLevel(this.state.mutantrework$level() + 1);
        }
        if (this.state.mutantrework$level() >= ReworkedGolem.MAX_LEVEL) this.xp = 0;
    }

    public void setLevel(int level) {
        int old = this.state.mutantrework$level();
        this.state.mutantrework$setBits(8, 4, Mth.clamp(level, 0, ReworkedGolem.MAX_LEVEL));
        this.refresh();
        if (this.state.mutantrework$level() <= old || !(this.mob.level() instanceof ServerLevel server)) return;
        this.mob.heal(8.0F);
        this.mob.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 0.8F);
        Vfx.send(server, VfxType.SPIRAL, this.mob.position(), Vec3.ZERO, 1.6F, Vfx.ICE, 30, this.mob);
        GolemCare.tell(this.mob, "level_up", this.state.mutantrework$level());
    }

    /** Vida y armadura segun nivel y equipo. */
    public void refresh() {
        AttributeInstance health = this.mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(BASE_HEALTH + 8.0 * this.state.mutantrework$level());
        AttributeInstance armor = this.mob.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(this.state.mutantrework$gear().armor);
        if (this.mob.getHealth() > this.mob.getMaxHealth()) this.mob.setHealth(this.mob.getMaxHealth());
    }

    // --- Equipo: solo uno a la vez ---

    /** Lo que ocupa el hueco del arma. */
    ItemStack weapon() {
        ItemStack stack = this.items.get(GEAR_SLOT);
        return stack.isEmpty() ? this.items.get(BOW_SLOT) : stack;
    }

    /**
     * Cambia el arma. La anterior es cosa de quien llama; las piezas sueltas que ya no pegan con la nueva van a {@code spare}.
     * Mira los bits y no los objetos: al sacarla con Mayus el objeto ya llega gastado.
     */
    void setWeapon(ItemStack stack, Consumer<ItemStack> spare) {
        int pieces = this.state.mutantrework$pieces();
        GolemGear old = this.state.mutantrework$gear();
        boolean armed = old != GolemGear.NONE || (pieces & 1 << BOW_SLOT) != 0;
        if (stack.isEmpty() && !armed) return;
        this.items.set(GEAR_SLOT, ItemStack.EMPTY);
        this.items.set(BOW_SLOT, ItemStack.EMPTY);
        GolemGear gear = GolemCare.gear(stack);
        if (GolemCare.piece(stack) == BOW_SLOT) {
            this.items.set(BOW_SLOT, stack);
            pieces |= 1 << BOW_SLOT;
            if (pieces == ReworkedGolem.ALL_PIECES) gear = GolemGear.SKELETON;
        } else {
            for (int i = 0; i < BOW_SLOT; i++) spare.accept(this.items.set(i, ItemStack.EMPTY));
            pieces = 0;
            if (gear != GolemGear.NONE) this.items.set(GEAR_SLOT, stack);
        }
        this.state.mutantrework$setBits(3, 5, pieces);
        if (gear != old) GolemCare.dress(this.mob, this.state, gear);
    }

    /** Le pone un equipo entero, para el comando. Suelta lo que llevara. */
    void outfit(GolemGear gear) {
        for (int i = 0; i <= GEAR_SLOT; i++) this.drop(this.items.set(i, ItemStack.EMPTY));
        this.state.mutantrework$setBits(3, 5, 0);
        GolemCare.dress(this.mob, this.state, gear);
        this.sort();
    }

    private void drop(ItemStack stack) {
        if (!stack.isEmpty()) this.mob.spawnAtLocation(stack);
    }

    /** Que lo que lleva y lo que se ve coincidan. Antes podia acumular varios equipos: se queda el activo y suelta el resto. */
    private void sort() {
        GolemGear gear = this.state.mutantrework$gear();
        int pieces = 0;
        if (gear == GolemGear.SKELETON || gear == GolemGear.NONE) {
            this.drop(this.items.set(GEAR_SLOT, ItemStack.EMPTY));
            for (int i = 0; i <= BOW_SLOT; i++) {
                if (gear == GolemGear.SKELETON && this.items.get(i).isEmpty()) this.items.set(i, new ItemStack(GolemCare.pieces().get(i)));
                if (!this.items.get(i).isEmpty()) pieces |= 1 << i;
            }
        } else {
            for (int i = 0; i <= BOW_SLOT; i++) this.drop(this.items.set(i, ItemStack.EMPTY));
            if (this.items.get(GEAR_SLOT).isEmpty()) this.items.set(GEAR_SLOT, GolemCare.item(gear));
        }
        this.state.mutantrework$setBits(3, 5, pieces);
    }

    // --- Ordenes ---

    @Nullable
    public BlockPos anchor() {
        return this.anchor;
    }

    void order(GolemOrder order) {
        this.state.mutantrework$setBits(12, 2, order.ordinal());
        this.anchor = order == GolemOrder.FOLLOW ? null : this.mob.blockPosition();
        this.mob.getNavigation().stop();
        if (order == GolemOrder.WANDER) this.mob.restrictTo(this.mob.blockPosition(), 10);
        else this.mob.clearRestriction();
    }

    // --- Derribado ---

    void fall() {
        this.downTicks = ReworkConfig.GOLEM_DOWN_SECONDS.get() * 20;
        this.sipTicks = 0;
        this.state.mutantrework$setBits(14, 2, 0);
        this.state.mutantrework$setDowned(this.downTicks / 20);
        this.state.mutantrework$setAction(GolemAction.NONE);
        this.mob.setHealth(1.0F);
        this.mob.clearFire();
        this.mob.setTarget(null);
        this.mob.getNavigation().stop();
        this.mob.ejectPassengers();
        for (Mob hunter : this.mob.level().getEntitiesOfClass(Mob.class, this.mob.getBoundingBox().inflate(32.0), other -> other.getTarget() == this.mob)) hunter.setTarget(null);
        if (this.mob.level() instanceof ServerLevel level) Vfx.slam(level, this.mob.position(), 0.0, 0.0, 2.5F, Vfx.ICE);
        this.mob.playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.6F);
        if (this.revivesAlone()) GolemCare.tell(this.mob, "downed_potion");
        else GolemCare.tell(this.mob, "downed", this.downTicks / 20);
    }

    /** Lleva la pocion encima. */
    boolean revivesAlone() {
        return !this.items.get(POTION_SLOT).isEmpty() && ReworkConfig.GOLEM_INVENTORY.get();
    }

    /** @param shift 14 hielo, 15 pocion */
    void give(int shift) {
        this.state.mutantrework$setBits(shift, 1, 1);
        if (this.state.mutantrework$bits(14, 2) != 3) return;
        this.downTicks = 0;
        this.state.mutantrework$setDowned(0);
        this.state.mutantrework$setBits(14, 2, 0);
        this.mob.setHealth(this.mob.getMaxHealth() * 0.5F);
        this.mob.playSound(SoundEvents.TOTEM_USE, 0.8F, 1.3F);
        if (this.mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.SPIRAL, this.mob.position(), Vec3.ZERO, 1.8F, Vfx.ICE, 40, this.mob);
            Vfx.send(level, VfxType.SHELL, this.mob.getBoundingBox().getCenter(), 2.4F, Vfx.ICE, 14);
        }
        GolemCare.tell(this.mob, "revived");
    }

    private void tickDown() {
        this.mob.getNavigation().stop();
        this.downTicks--;
        if (this.revivesAlone() && ++this.sipTicks >= SELF_REVIVE) {
            this.items.set(POTION_SLOT, ItemStack.EMPTY);
            this.mob.playSound(SoundEvents.GENERIC_DRINK, 1.4F, 0.7F);
            GolemCare.cure(this.mob, 14);
            GolemCare.cure(this.mob, 15);
            return;
        }
        int seconds = Mth.positiveCeilDiv(this.downTicks, 20);
        if (seconds != this.state.mutantrework$downed()) {
            if (seconds > 0) this.state.mutantrework$setDowned(seconds);
            if (seconds <= 10 && seconds > 0) this.mob.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F, 0.8F);
        }
        if (this.downTicks > 0) return;
        // El equipo se va con el
        this.items.clear();
        this.state.mutantrework$setDowned(0);
        this.mob.setHealth(0.0F);
        this.dying = true;
        this.mob.die(this.mob.damageSources().generic());
    }

    private boolean dying;

    /** Ya no se le puede derribar: muere de verdad. */
    boolean isDying() {
        return this.dying;
    }

    // --- Cada tick ---

    public void think() {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        if (this.fresh) {
            this.fresh = false;
            this.sort();
            this.refresh();
            if (this.state.mutantrework$order() == GolemOrder.WANDER && this.anchor != null) this.mob.restrictTo(this.anchor, 10);
        }
        if (this.downTicks > 0) {
            this.tickDown();
            return;
        }
        this.heal(level);
        if (this.mob.isNoAi()) return;
        if (this.state.mutantrework$level() >= 10 && ReworkConfig.GOLEM_AURA.enabled().get()) this.aura(level);
        GolemAction action = this.state.mutantrework$action();
        if (action != GolemAction.NONE) {
            this.act(level, action, this.state.mutantrework$actionTick());
            return;
        }
        if (this.mob.tickCount % 5 == 0) this.choose();
    }

    private void heal(ServerLevel level) {
        if (this.mob.getHealth() >= this.mob.getMaxHealth()) return;
        int slow = ReworkConfig.GOLEM_REGEN.get();
        if (slow > 0 && this.mob.tickCount % slow == 0) this.mob.heal(1.0F);
        double snow = ReworkConfig.GOLEM_SNOW_HEAL.get();
        if (snow <= 0.0 || this.mob.tickCount % 20 != 0 || !this.state.mutantrework$snowedOn()) return;
        this.mob.heal((float) snow);
        if (this.mob.tickCount % 60 == 0) Vfx.send(level, VfxType.SPIRAL, this.mob.position(), Vec3.ZERO, 1.2F, Vfx.ICE, 30, this.mob);
    }

    private void aura(ServerLevel level) {
        if (this.mob.tickCount % 10 != 0) return;
        boolean hurts = this.mob.tickCount % Math.max(10, ReworkConfig.GOLEM_AURA.cooldown().get() / 10 * 10) == 0;
        List<LivingEntity> near = GolemCombat.around(this.mob, this.mob.position(), 5.0, 3.0);
        for (LivingEntity entity : near) {
            GolemCombat.chill(entity, 30, 1);
            if (hurts) GolemCombat.hit(this.mob, null, entity, ReworkConfig.GOLEM_AURA.damage(1.0), Vec3.ZERO);
        }
        if (hurts && !near.isEmpty()) Vfx.send(level, VfxType.RIPPLE, this.mob.position().add(0.0, 0.2, 0.0), new Vec3(0.0, 1.0, 0.0), 5.0F, Vfx.ICE, 14, null);
    }

    // --- Eleccion del ataque ---

    private boolean ready(GolemAction action, ReworkConfig.Attack attack) {
        return attack.enabled().get() && this.mob.tickCount >= this.ready[action.ordinal()];
    }

    private void choose() {
        LivingEntity target = this.mob.getTarget();
        if (target == null || !GolemCombat.canHarm(this.mob, target)) return;
        double distance = this.mob.distanceTo(target) - target.getBbWidth() * 0.5;
        boolean sees = this.mob.getSensing().hasLineOfSight(target);
        if (!sees || distance > 32.0) return;
        GolemGear gear = this.state.mutantrework$gear();
        boolean near = distance < MELEE;
        switch (gear) {
            case AXE -> {
                if (distance < 6.5 && this.start(GolemAction.BREATH, ReworkConfig.GOLEM_BREATH, target)) return;
                if (near && this.start(GolemAction.CLEAVE, ReworkConfig.GOLEM_CLEAVE, target)) return;
            }
            case SKELETON -> {
                if (distance > 3.0 && distance < 18.0 && !FrostHold.isHeld(target) && this.start(GolemAction.NET, ReworkConfig.GOLEM_NET, target)) return;
                if (distance < 24.0 && this.start(GolemAction.RAIN, ReworkConfig.GOLEM_RAIN, target)) return;
            }
            case CREEPER -> {
                if (this.start(GolemAction.MINI, ReworkConfig.GOLEM_MINI, target)) return;
                if (this.start(GolemAction.PLANT, ReworkConfig.GOLEM_ROCKETS, target)) return;
            }
            case ENDER -> {
                if (distance < 18.0 && this.start(GolemAction.KINESIS, ReworkConfig.GOLEM_KINESIS, target)) return;
                if (distance < 18.0 && this.start(GolemAction.CHAINS, ReworkConfig.GOLEM_CHAINS, target)) return;
            }
            default -> {
            }
        }
        if (near && this.start(GolemAction.SPIKES, ReworkConfig.GOLEM_SPIKES, target)) return;
        if (distance > 24.0) return;
        if (gear == GolemGear.SKELETON) this.start(GolemAction.VOLLEY, ReworkConfig.GOLEM_STAKES, target);
        else if (gear == GolemGear.AXE && !near) this.start(GolemAction.THROW_LEFT, ReworkConfig.GOLEM_ICE, target);
        else if (gear == GolemGear.NONE || gear == GolemGear.ENDER) this.start(GolemAction.THROW, ReworkConfig.GOLEM_ICE, target);
    }

    private boolean start(GolemAction action, ReworkConfig.Attack attack, LivingEntity target) {
        if (!this.ready(action, attack)) return false;
        this.begin(action, target);
        this.ready[action.ordinal()] = this.mob.tickCount + action.ticks + attack.cooldown().get();
        return true;
    }

    /** Tambien lo usa el comando de prueba. */
    public void begin(GolemAction action, LivingEntity target) {
        this.prey = target;
        this.aim = target.position();
        this.state.mutantrework$setAction(action);
        // El original ya tiene la animacion de lanzar con las dos manos
        if (action == GolemAction.THROW) this.mob.performRangedAttack(target, 1.0F);
        if (action == GolemAction.BREATH) this.frost.clear();
    }

    // --- Ataques ---

    private void act(ServerLevel level, GolemAction action, int tick) {
        if (tick >= action.ticks) {
            this.state.mutantrework$setAction(GolemAction.NONE);
            return;
        }
        this.mob.getNavigation().stop();
        if (this.prey != null && this.prey.isAlive() && this.prey.level() == level) this.aim = this.prey.position();
        this.turn();
        switch (action) {
            case THROW -> {
                if (tick == 7) this.throwIce(this.state.mutantrework$level() >= 6 ? 3 : 2, false);
            }
            case THROW_LEFT -> {
                if (tick == 8) this.throwIce(this.state.mutantrework$level() >= 6 ? 2 : 1, true);
            }
            case SPIKES -> {
                if (tick == 10) this.spikes(level);
            }
            case CLEAVE -> {
                if (tick == 7 || tick == 17) this.cleave(level, tick == 17);
            }
            case BREATH -> {
                if (tick >= 10 && tick <= 50 && tick % 5 == 0) this.breathe(level, tick);
            }
            case VOLLEY -> {
                if (tick == 8 || tick == 12 || tick == 16) this.stake(level);
            }
            case RAIN -> {
                if (tick == 8) Vfx.send(level, VfxType.MARK, this.aim, Vec3.ZERO, 4.0F, Vfx.ICE, 14, null);
                if (tick >= 14 && tick <= 46 && tick % 2 == 0) this.rain(level);
            }
            case NET -> {
                if (tick == 8) {
                    Vec3 from = this.muzzle();
                    this.shoot(GolemShot.Kind.NET, from, lob(from, this.aimCenter(), 1.3, GolemShot.Kind.NET.gravity), 0.0F);
                    this.mob.playSound(SoundEvents.CROSSBOW_SHOOT, 1.4F, 0.6F);
                }
            }
            case PLANT -> {
                if (tick == 10) {
                    Vfx.slam(level, this.mob.position(), 0.0, 0.0, 1.6F, Vfx.ICE);
                    this.mob.playSound(SoundEvents.ANVIL_LAND, 0.7F, 0.7F);
                }
                if (tick == 16 || tick == 22 || tick == 28 || tick == 34) this.rocket(level, tick == 16 || tick == 28);
            }
            case MINI -> {
                if (tick == 9) this.plantMini(level);
            }
            case KINESIS -> {
                if (tick == 11) this.hold(level, FrostHold.Kind.KINESIS, ReworkConfig.GOLEM_KINESIS, 14.0, 3, 60);
            }
            case CHAINS -> {
                if (tick == 11) this.hold(level, FrostHold.Kind.CHAINS, ReworkConfig.GOLEM_CHAINS, 6.0, 5, 90);
            }
            default -> {
            }
        }
    }

    private void turn() {
        Vec3 dir = ZombieCombat.flat(this.mob.position(), this.aim, this.mob);
        float wanted = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        float yaw = Mth.approachDegrees(this.mob.getYRot(), wanted, 20.0F);
        this.mob.setYRot(yaw);
        this.mob.setYBodyRot(yaw);
        this.mob.getLookControl().setLookAt(this.aim.x, this.aim.y + 1.2, this.aim.z);
    }

    private Vec3 aimCenter() {
        return this.prey != null && this.prey.isAlive() ? this.prey.getBoundingBox().getCenter() : this.aim.add(0.0, 0.9, 0.0);
    }

    private Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, this.mob.getYRot());
    }

    /** Punta de la ballesta, en el brazo derecho. */
    private Vec3 muzzle() {
        Vec3 forward = this.forward();
        return this.mob.position().add(forward.scale(1.5)).add(-forward.z * 0.7, 1.7, forward.x * 0.7);
    }

    private void shoot(GolemShot.Kind kind, Vec3 from, Vec3 motion, float damage) {
        this.mob.level().addFreshEntity(new GolemShot(this.mob, kind, from, motion, damage, this.prey));
    }

    /** Velocidad inicial de una parabola que pasa por {@code to}. */
    private static Vec3 lob(Vec3 from, Vec3 to, double speed, double gravity) {
        Vec3 way = to.subtract(from);
        double ticks = Math.max(2.0, way.horizontalDistance() / speed);
        return new Vec3(way.x / ticks, way.y / ticks + 0.5 * gravity * ticks, way.z / ticks);
    }

    private void throwIce(int count, boolean left) {
        Vec3 forward = this.forward();
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
        // Cada bloque a uno distinto; si sobran, a los lados del primero
        List<LivingEntity> near = GolemCombat.around(this.mob, this.aim, 7.0, 4.0, entity -> entity != this.prey);
        for (int i = 0; i < count; i++) {
            double offset = left ? -0.9 : count == 1 ? 0.0 : (i - (count - 1) * 0.5) * 1.6;
            Vec3 from = this.mob.position().add(0.0, 2.4, 0.0).add(forward.scale(0.6)).add(side.scale(offset));
            Vec3 to = i == 0 ? this.aimCenter() : i <= near.size() ? near.get(i - 1).getBoundingBox().getCenter()
                    : this.aimCenter().add(side.scale(i % 2 == 0 ? -1.8 : 1.8));
            this.shoot(GolemShot.Kind.ICE, from, lob(from, to, 1.0, GolemShot.Kind.ICE.gravity), ReworkConfig.GOLEM_ICE.damage(1.0));
        }
        this.mob.playSound(SoundEvents.SNOW_GOLEM_SHOOT, 1.4F, 0.6F);
    }

    private void spikes(ServerLevel level) {
        Vec3 at = this.mob.position();
        boolean ring = this.state.mutantrework$level() >= 3;
        float damage = ReworkConfig.GOLEM_SPIKES.damage(1.0);
        Vec3 forward = this.forward();
        double radius = 5.0;
        for (LivingEntity entity : GolemCombat.around(this.mob, at, ring ? radius : radius + 1.0, 2.5)) {
            Vec3 dir = ZombieCombat.flat(at, entity.position(), this.mob);
            // Sin anillo, solo un abanico delante; lo que tiene pegado cuenta siempre
            if (!ring && dir.dot(forward) < 0.5 && this.mob.distanceTo(entity) > 2.0) continue;
            GolemCombat.hit(this.mob, null, entity, damage, dir.scale(0.3).add(0.0, 0.5, 0.0));
            GolemCombat.chill(entity, 60, 1);
        }
        Vfx.send(level, VfxType.ICE_SPIKES, at, ring ? Vec3.ZERO : forward, (float) radius, Vfx.ICE, 34, null);
        this.mob.playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.6F, 0.6F);
    }

    private void cleave(ServerLevel level, boolean back) {
        Vec3 forward = this.forward();
        double reach = 5.0;
        for (LivingEntity entity : GolemCombat.around(this.mob, this.mob.position(), reach, 3.0)) {
            Vec3 dir = ZombieCombat.flat(this.mob.position(), entity.position(), this.mob);
            if (dir.dot(forward) < 0.0 && this.mob.distanceTo(entity) > 2.0) continue;
            GolemCombat.hit(this.mob, null, entity, ReworkConfig.GOLEM_CLEAVE.damage(1.0), dir.scale(back ? 0.9 : 0.3).add(0.0, 0.2, 0.0));
            GolemCombat.chill(entity, 40, 0);
        }
        Vfx.send(level, VfxType.SLASH, this.mob.position().add(0.0, 1.5, 0.0), forward, back ? -4.6F : 4.6F, Vfx.ICE, 9, null);
        this.mob.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.6F);
    }

    private void breathe(ServerLevel level, int tick) {
        Vec3 forward = this.forward();
        Vec3 mouth = this.mob.position().add(forward.scale(0.9)).add(0.0, 2.1, 0.0);
        for (LivingEntity entity : GolemCombat.around(this.mob, this.mob.position(), 8.0, 3.0)) {
            Vec3 dir = ZombieCombat.flat(this.mob.position(), entity.position(), this.mob);
            if (dir.dot(forward) < 0.75 && this.mob.distanceTo(entity) > 1.8) continue;
            GolemCombat.hit(this.mob, null, entity, ReworkConfig.GOLEM_BREATH.damage(1.0), Vec3.ZERO);
            // Cada soplo lo frena mas; al sexto se congela entero
            int stacks = this.frost.merge(entity.getId(), 1, Integer::sum);
            GolemCombat.chill(entity, 50, Math.min(4, stacks));
            if (stacks == 6) FrostHold.grab(this.mob, entity, FrostHold.Kind.FROZEN, ReworkConfig.GOLEM_BREATH.damage(3.0), 70);
        }
        Vfx.send(level, VfxType.FROST_BREATH, mouth, forward.add(0.0, -0.18, 0.0).normalize(), 8.0F, Vfx.ICE, 6, null);
        if (tick % 10 == 0) this.mob.playSound(SoundEvents.POWDER_SNOW_BREAK, 2.0F, 0.5F);
    }

    private void stake(ServerLevel level) {
        Vec3 from = this.muzzle();
        Vec3 way = this.aimCenter().subtract(from);
        if (way.lengthSqr() < 1.0E-2) way = this.forward();
        Vec3 dir = way.normalize();
        this.shoot(GolemShot.Kind.STAKE, from, dir.scale(2.0), ReworkConfig.GOLEM_STAKES.damage(1.0));
        Vfx.send(level, VfxType.PIERCE, from, dir, 0.4F, Vfx.HUNTER, 6, null);
        this.mob.playSound(SoundEvents.CROSSBOW_SHOOT, 1.3F, 1.2F);
    }

    private void rain(ServerLevel level) {
        RandomSource random = this.mob.getRandom();
        double angle = random.nextDouble() * Mth.TWO_PI;
        double far = Math.sqrt(random.nextDouble()) * 3.8;
        Vec3 ground = this.aim.add(Math.cos(angle) * far, 0.3, Math.sin(angle) * far);
        // Bajo techo caen desde el
        Vec3 top = level.clip(new ClipContext(ground, ground.add(0.0, 11.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob)).getLocation();
        if (top.y - ground.y < 1.5) return;
        this.shoot(GolemShot.Kind.STAKE, top.subtract(0.0, 0.4, 0.0), new Vec3(0.0, -1.5, 0.0), ReworkConfig.GOLEM_RAIN.damage(1.0));
        if (this.state.mutantrework$actionTick() % 4 == 0) this.mob.playSound(SoundEvents.CROSSBOW_SHOOT, 1.0F, 1.5F);
    }

    private void rocket(ServerLevel level, boolean right) {
        Vec3 forward = this.forward();
        double side = right ? 0.95 : -0.95;
        Vec3 from = this.mob.position().add(forward.scale(1.3)).add(-forward.z * side, 1.8, forward.x * side);
        this.shoot(GolemShot.Kind.ROCKET, from, forward.scale(0.6).add(0.0, 0.45, 0.0), ReworkConfig.GOLEM_ROCKETS.damage(1.0));
        Vfx.send(level, VfxType.MUZZLE, from, forward, 1.0F, Vfx.LAVA, 5, null);
        this.mob.playSound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4F, 0.7F);
    }

    private void plantMini(ServerLevel level) {
        Vec3 forward = this.forward();
        Vec3 at = this.mob.position().add(-forward.z * 1.8, 0.0, forward.x * 1.8);
        double ground = ZombieCombat.ground(level, at.x, at.y, at.z, 2, 3);
        at = Double.isNaN(ground) ? this.mob.position() : new Vec3(at.x, ground, at.z);
        level.addFreshEntity(new MiniGolem(this.mob, at));
        Vfx.send(level, VfxType.ICE_SHATTER, at.add(0.0, 0.3, 0.0), 0.8F, Vfx.ICE, 10);
        this.mob.playSound(SoundEvents.SNOW_PLACE, 1.6F, 0.7F);
    }

    private void hold(ServerLevel level, FrostHold.Kind kind, ReworkConfig.Attack attack, double radius, int max, int ticks) {
        Vec3 center = kind == FrostHold.Kind.KINESIS ? this.mob.position() : this.aim;
        int count = 0;
        for (LivingEntity entity : GolemCombat.around(this.mob, center, radius, 4.0)) {
            if (count >= max) break;
            if (FrostHold.grab(this.mob, entity, kind, attack.damage(1.0), ticks)) count++;
        }
        Vfx.send(level, kind == FrostHold.Kind.KINESIS ? VfxType.SHELL : VfxType.CRACK, kind == FrostHold.Kind.KINESIS
                ? this.mob.position().add(0.0, 2.0, 0.0) : center, 2.6F, Vfx.ICE, 14);
        this.mob.playSound(kind == FrostHold.Kind.KINESIS ? SoundEvents.BEACON_ACTIVATE : SoundEvents.CHAIN_PLACE, 2.0F, 0.7F);
    }
}
