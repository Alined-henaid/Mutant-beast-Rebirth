package com.mutantrework.enderman;

import net.minecraft.util.Mth;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import com.mutantrework.zombie.ZombieCombat;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mutantrework.creeper.CreeperBrain;
import com.mutantrework.creeper.CreeperAction;
import com.mutantrework.coop.Allies;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.EnderDecoy;
import com.mutantrework.entity.Impostor;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Memoria de combate de un Enderman mutante. Solo en el servidor. No se guarda nada: es una pelea. */
public final class EndermanBrain {
    private static final double FAR = 16.0;
    private static final int MIRAGE_TICKS = 100;
    private static final int MIRAGE_COOLDOWN = 500;

    private final MutantEnderman mob;
    private final ReworkedEnderman state;
    private final List<EnderDecoy> decoys = new ArrayList<>();
    public final Allies allies;
    /** Tick en que volvera a mover al creeper. */
    private int shuffleAt = 240;
    /** Ticks hasta poder atacar otra vez. */
    int pause = 20;
    /** Acaba de salir del agujero negro. */
    private boolean emerging;
    private int fleeTicks;
    private int hiddenTicks;
    private double lastDistance;
    private int mirageAt = 200;
    @Nullable
    private Impostor impostor;

    public EndermanBrain(MutantEnderman mob) {
        this.mob = mob;
        this.state = ReworkedEnderman.of(mob);
        this.allies = new Allies(mob);
    }

    /** Cada tick con vida, despues de los goals. */
    public void think() {
        this.allies.tick();
        if (this.pause > 0) this.pause--;
        if (this.mob.tickCount % 10 == 0) this.watch();
        if (this.mob.tickCount % 5 == 0 && this.state.mutantrework$has(ReworkedEnderman.SHIELDED)) this.checkDecoys();
        this.mirage();
        if (this.mob.tickCount % 30 == 0 && this.state.mutantrework$has(ReworkedEnderman.CHARGED) && this.mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.ELECTRIC, this.mob.position(), Vec3.ZERO, 0.6F, Vfx.CREEPER_CHARGED, 14, this.mob);
        }
    }

    private void watch() {
        LivingEntity target = this.mob.getTarget();
        if (!EndermanCombat.canHarm(this.mob, target)) {
            this.fleeTicks = this.hiddenTicks = 0;
            return;
        }
        double distance = this.mob.distanceTo(target);
        boolean fleeing = distance > FAR || distance > 7.0 && distance > this.lastDistance + 1.2;
        this.fleeTicks = fleeing ? this.fleeTicks + 10 : Math.max(0, this.fleeTicks - 20);
        this.lastDistance = distance;
        boolean hidden = target.isInWater() || target.isInWall() || !this.mob.hasLineOfSight(target);
        this.hiddenTicks = hidden && distance < 40.0 ? this.hiddenTicks + 10 : 0;
        if (this.mob.tickCount >= this.shuffleAt && this.mob.level() instanceof ServerLevel level) this.shuffle(level, target);
    }

    /** Pone al creeper a la espalda del jugador. */
    private void shuffle(ServerLevel level, LivingEntity target) {
        this.shuffleAt = this.mob.tickCount + 40;
        MutantCreeper creeper = this.allies.creeper();
        if (creeper == null || !ReworkConfig.CREEPER_TELEPORT.get() || !creeper.onGround()
                || ReworkedCreeper.of(creeper).mutantrework$action() != CreeperAction.NONE) return;
        CreeperBrain other = ReworkedCreeper.of(creeper).mutantrework$brain();
        Vec3 spot = EndermanCombat.room(level, creeper, target.position(), 6.0, 10.0, target.getYRot() + 180.0F);
        if (other == null || spot == null) return;
        this.shuffleAt = this.mob.tickCount + 360 + this.mob.getRandom().nextInt(240);
        Vec3 hand = this.mob.position().add(0.0, 2.6, 0.0);
        Vec3 center = creeper.getBoundingBox().getCenter();
        Vec3 way = ZombieCombat.flat(spot, target.position(), creeper);
        Vfx.send(level, VfxType.KINESIS_BEAM, hand, center.subtract(hand), 0.4F, Vfx.ENDERMAN, 12, null);
        Vfx.send(level, VfxType.PORTAL, center, way, 2.0F, Vfx.ENDERMAN, 20, null);
        Vfx.send(level, VfxType.PORTAL, spot.add(way.scale(-0.8)).add(0.0, 1.4, 0.0), way, 2.0F, Vfx.ENDERMAN, 26, null);
        creeper.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.7F);
        creeper.getNavigation().stop();
        creeper.setDeltaMovement(Vec3.ZERO);
        creeper.teleportTo(spot.x, spot.y, spot.z);
        float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        creeper.setYRot(yaw);
        creeper.setYBodyRot(yaw);
        creeper.setYHeadRot(yaw);
        creeper.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.9F);
        other.hurry();
    }

    boolean isFleeing() {
        return this.fleeTicks >= ReworkConfig.ENDERMAN_FLEE_TICKS.get();
    }

    void forgiveFlight() {
        this.fleeTicks = 0;
    }

    boolean isHiding() {
        return this.hiddenTicks >= ReworkConfig.ENDERMAN_HIDE_TICKS.get();
    }

    void forgiveHiding() {
        this.hiddenTicks = 0;
    }

    // --- Agujero negro ---

    /** Lo llama el agujero negro al soltarlo. */
    public void emerge() {
        this.emerging = true;
        this.state.mutantrework$setAction(EndermanAction.EMERGE);
    }

    boolean isEmerging() {
        return this.emerging;
    }

    void emerged() {
        this.emerging = false;
    }

    // --- Imagenes ---

    private void mirage() {
        int age = this.mob.tickCount - this.mirageAt;
        if (age == 0) {
            if (ReworkConfig.ENDERMAN_MIRAGE.get() && this.mob.getTarget() != null) this.state.mutantrework$set(ReworkedEnderman.MIRAGE, true);
            else this.mirageAt += 40;
        } else if (age >= MIRAGE_TICKS) {
            this.state.mutantrework$set(ReworkedEnderman.MIRAGE, false);
            this.mirageAt = this.mob.tickCount + MIRAGE_COOLDOWN;
        }
    }

    // --- Senuelos ---

    void addDecoy(EnderDecoy decoy) {
        this.decoys.add(decoy);
        this.state.mutantrework$set(ReworkedEnderman.SHIELDED, true);
    }

    private void checkDecoys() {
        this.decoys.removeIf(EnderDecoy::isRemoved);
        if (!this.decoys.isEmpty()) return;
        this.state.mutantrework$set(ReworkedEnderman.SHIELDED, false);
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        Vfx.send(level, VfxType.SHATTER, this.mob.position().add(0.0, 2.2, 0.0), 1.8F, Vfx.ENDERMAN, 1);
        this.mob.playSound(SoundEvents.GLASS_BREAK, 3.0F, 0.6F);
        this.mob.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 3.0F, 0.6F);
    }

    // --- Copia del jugador ---

    boolean hasImpostor() {
        return this.impostor != null && !this.impostor.isRemoved();
    }

    void setImpostor(Impostor impostor) {
        this.impostor = impostor;
    }

    /** Lo que ve quien le pega mientras es invulnerable. */
    void showShield(ServerLevel level, @Nullable Vec3 from) {
        Vec3 center = this.mob.position().add(0.0, 2.0, 0.0);
        Vec3 way = from == null || from.distanceToSqr(center) < 1.0E-3 ? new Vec3(0.0, 1.0, 0.0) : from.subtract(center).normalize();
        Vfx.send(level, VfxType.RIPPLE, center.add(way), way, 1.1F, 0xB8B8C0, 9, null);
        this.mob.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 0.5F);
    }
}
