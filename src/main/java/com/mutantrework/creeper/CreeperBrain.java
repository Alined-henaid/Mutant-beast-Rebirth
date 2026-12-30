package com.mutantrework.creeper;

import com.mutantrework.coop.Hunt;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import com.mutantrework.zombie.ZombieCombat;
import com.mutantrework.coop.Boon;
import com.mutantrework.entity.CreeperHead;
import com.mutantrework.coop.Allies;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.StageArmor;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jetbrains.annotations.Nullable;

/** Memoria de combate de un creeper mutante. Solo en el servidor. Guarda la fase y las placas. */
public final class CreeperBrain {
    /** Ticks sin bloquear hasta olvidar las explosiones bloqueadas. */
    private static final int BLOCK_MEMORY = 300;
    private static final int HIDDEN_TICKS = 60;

    private final MutantCreeper mob;
    private final ReworkedCreeper state;
    private final float[] plates = new float[4];
    public final Allies allies;
    private final Hunt hunt;
    final Orbit orbit;
    /** Ticks hasta poder atacar otra vez. */
    int pause = 20;
    @Nullable
    private Player blocker;
    private int blocks;
    private int blockTicks;
    /** Ticks que lleva el jugador fuera de la vista. */
    private int hiddenTicks;
    private boolean reachable = true;
    /** Metido en un agujero, casi siempre suyo. */
    private boolean sunk;
    private static final int HEAD_REBUILD = 100;
    @Nullable
    private CreeperHead head;
    private int headWait;
    /** Ticks que le quedan a cubierto. */
    private int shelter;

    public CreeperBrain(MutantCreeper mob) {
        this.mob = mob;
        this.state = ReworkedCreeper.of(mob);
        this.allies = new Allies(mob);
        this.hunt = new Hunt(mob, 56.0);
        this.orbit = new Orbit(mob);
    }

    /** Cada tick con vida, despues de los goals. */
    public void think() {
        this.allies.tick();
        if (this.pause > 0) this.pause--;
        if (this.shelter > 0) this.shelter--;
        if (this.isHeadless()) this.watchHead();
        if (this.blockTicks > 0 && --this.blockTicks == 0) this.forgetBlocks();
        if (this.mob.tickCount % 10 == 0) this.watch();
        // Calculado de cerca: el sonido de sus piezas al andar
        if (this.mob.tickCount % 12 == 0 && this.mob.onGround() && this.mob.getDeltaMovement().horizontalDistanceSqr() > 1.0E-3) {
            boolean robot = this.phase() >= 2;
            this.mob.playSound(SoundEvents.PISTON_CONTRACT, robot ? 0.5F : 0.15F, robot ? 0.6F : 1.3F);
        }
        if (this.phase() == 3 && this.mob.tickCount % 70 == 0 && this.mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.ELECTRIC, this.mob.position(), Vec3.ZERO, 0.6F, Vfx.REDSTONE, 12, this.mob);
        }
    }

    private void watch() {
        this.hunt.update();
        LivingEntity target = this.mob.getTarget();
        this.armor();
        this.sunk = target != null && this.mob.onGround() && Hop.isSunk(this.mob.level(), this.mob.position());
        boolean hidden = target != null && !this.mob.hasLineOfSight(target);
        this.hiddenTicks = hidden ? this.hiddenTicks + 10 : 0;
        if (!hidden) this.reachable = true;
        else if (this.hiddenTicks % 40 == 0 && !Hunt.isFar(this.mob, target)) {
            Path path = this.mob.getNavigation().createPath(target, 1);
            this.reachable = path != null && path.canReach();
        }
    }

    /** Escondido donde no puede llegar, o mucho rato a secas. */
    boolean isHiding() {
        return this.hiddenTicks >= HIDDEN_TICKS && !this.reachable || this.hiddenTicks >= HIDDEN_TICKS * 3;
    }

    boolean isSunk() {
        return this.sunk;
    }

    public int phase() {
        return this.state.mutantrework$phase();
    }

    /** Lo acaban de poner en buen sitio: que ataque ya. */
    public void hurry() {
        this.pause = Math.min(this.pause, 4);
        this.hiddenTicks = 0;
        this.reachable = true;
    }

    ReworkedCreeper state() {
        return this.state;
    }

    // --- Tras el zombie ---

    void shelter(int ticks) {
        this.shelter = ticks;
    }

    /** Punto a la espalda del zombie, visto desde su presa. */
    static Vec3 behind(MutantZombie guard, LivingEntity prey) {
        return guard.position().add(ZombieCombat.flat(prey.position(), guard.position(), guard).scale(3.0));
    }

    /** El zombie ya esta entre los dos. */
    boolean isSheltered(LivingEntity prey) {
        MutantZombie guard = this.allies.zombie();
        return guard != null && this.mob.position().distanceToSqr(behind(guard, prey)) < 9.0;
    }

    /** A donde ir mientras se cubre, o nulo. */
    @Nullable
    Vec3 refuge(LivingEntity prey) {
        MutantZombie guard = this.shelter > 0 ? this.allies.zombie() : null;
        return guard == null ? null : behind(guard, prey);
    }

    // --- Cabeza suelta ---

    boolean isHeadless() {
        return this.state.mutantrework$isHeadless();
    }

    void throwHead(CreeperHead head) {
        this.head = head;
        this.state.mutantrework$setHeadless(true);
    }

    /** Vuelve sola; si la destruyen, tarda en montarse otra. */
    private void watchHead() {
        if (this.head != null && !this.head.isRemoved()) return;
        if (this.head != null) {
            this.headWait = this.head.isBack() ? 0 : HEAD_REBUILD;
            this.head = null;
        }
        if (this.headWait-- > 0) return;
        this.state.mutantrework$setHeadless(false);
        this.mob.playSound(SoundEvents.ANVIL_LAND, 0.7F, 1.6F);
    }

    /** Fase que le toca por su vida. Nunca retrocede. */
    int wantedPhase() {
        // Al principio todavia no es un robot
        if (Stage.isStart(this.mob)) return this.phase();
        float health = this.mob.getHealth() / this.mob.getMaxHealth();
        return Math.max(this.phase(), health <= 0.4F ? 3 : health <= 0.75F ? 2 : 1);
    }

    /** Como robot va blindado, y cada placa rota lo deja mas expuesto. */
    private void armor() {
        float left = 0.0F;
        for (float plate : this.plates) if (plate > 0.0F) left += 0.25F;
        double full = StageArmor.of(this.mob, 10.0, 16.0);
        double gifts = (Boon.GREAVES.in(this.mob) ? 2.0 : 0.0) + (Boon.HELMET.in(this.mob) ? 2.0 : 0.0);
        StageArmor.set(this.mob, (this.phase() < 2 ? 0.0 : full * (0.25 + 0.75 * left)) + gifts);
    }

    // --- Escudo ---

    void countBlock(Player player) {
        if (this.blocker != player) this.blocks = 0;
        this.blocker = player;
        this.blocks++;
        this.blockTicks = BLOCK_MEMORY;
    }

    void forgetBlocks() {
        this.blocks = 0;
        this.blocker = null;
        this.blockTicks = 0;
    }

    /** Si ese jugador abusa del escudo y todavia lo lleva en la mano. */
    boolean isFedUp(LivingEntity target) {
        return target == this.blocker && this.blocks > ReworkConfig.CREEPER_BLOCKED_BLASTS.get()
                && (isShield(target.getMainHandItem()) || isShield(target.getOffhandItem()));
    }

    public static boolean isShield(ItemStack stack) {
        return stack.canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    // --- Placas ---

    void raisePlates() {
        for (int i = 0; i < 4; i++) {
            this.plates[i] = this.fullPlate();
            this.showPlate(i);
        }
    }

    /** Las de netherite aguantan la mitad mas. */
    private float fullPlate() {
        return ReworkConfig.CREEPER_PLATE_HEALTH.get().floatValue() * (Stage.isEnd(this.mob) ? 1.5F : 1.0F);
    }

    private void showPlate(int side) {
        float full = Math.max(1.0F, this.fullPlate());
        this.state.mutantrework$setPlate(side, this.plates[side] <= 0.0F ? 0 : Mth.clamp(Mth.ceil(this.plates[side] / full * 3.0F), 1, 3));
    }

    void damagePlate(ServerLevel level, int side, float amount, Vec3 point, Vec3 way) {
        this.plates[side] -= amount;
        this.showPlate(side);
        this.mob.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.7F);
        if (this.plates[side] > 0.0F) return;
        this.plates[side] = 0.0F;
        Vfx.send(level, VfxType.PART, point, way.scale(0.28).add(0.0, 0.38, 0.0),
                side + (Stage.isEnd(this.mob) ? Vfx.END_PART : 0), 0xFFFFFF, 100, null);
        Vfx.send(level, VfxType.FORGE, point, 1.6F, Vfx.REDSTONE, 1);
        this.mob.playSound(SoundEvents.ITEM_BREAK, 1.8F, 0.6F);
        this.mob.playSound(SoundEvents.ANVIL_LAND, 0.8F, 0.6F);
    }

    // --- Guardado ---

    public void save(CompoundTag tag) {
        tag.putInt("MutantReworkPhase", this.phase());
        for (int i = 0; i < 4; i++) tag.putFloat("MutantReworkPlate" + i, this.plates[i]);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("MutantReworkPhase")) return;
        this.state.mutantrework$setPhase(Mth.clamp(tag.getInt("MutantReworkPhase"), 1, 3));
        for (int i = 0; i < 4; i++) {
            this.plates[i] = tag.getFloat("MutantReworkPlate" + i);
            this.showPlate(i);
        }
    }
}
