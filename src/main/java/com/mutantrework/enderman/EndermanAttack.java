package com.mutantrework.enderman;

import com.mutantrework.MutantsConfig;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Un ataque del Enderman mutante. {@link EndermanAttackGoal} elige cual usar y le pasa los ticks. */
abstract class EndermanAttack {
    /** Peso de lo que debe pasar antes que cualquier otro ataque. */
    protected static final int URGENT = 100000;

    protected final MutantEnderman mob;
    protected final EndermanBrain brain;
    protected final ReworkedEnderman state;
    /** Nulo si no es un ataque configurable. */
    @Nullable
    protected final ReworkConfig.Attack config;
    private final EndermanAction action;
    private int readyAt;
    /** Fijo durante todo el ataque. Nulo solo al salir del agujero negro. */
    @Nullable
    protected LivingEntity target;

    protected EndermanAttack(MutantEnderman mob, EndermanBrain brain, @Nullable ReworkConfig.Attack config, EndermanAction action) {
        this.mob = mob;
        this.brain = brain;
        this.state = ReworkedEnderman.of(mob);
        this.config = config;
        this.action = action;
    }

    boolean isReady() {
        return this.config == null || this.config.enabled().get() && this.mob.tickCount >= this.readyAt;
    }

    /** Probabilidad relativa de usarlo ahora. 0 si no procede. */
    abstract int weight(@Nullable LivingEntity target, double distance, boolean sight);

    final void begin(ServerLevel level, @Nullable LivingEntity target) {
        this.target = target;
        this.state.mutantrework$setAction(this.action);
        this.start(level);
    }

    protected final void finish() {
        this.state.mutantrework$setAction(EndermanAction.NONE);
    }

    void start(ServerLevel level) {
    }

    /** @param tick tick de la accion en curso */
    abstract void tick(ServerLevel level, int tick);

    /** Siempre se llama, tambien si muere a mitad. */
    void stop() {
    }

    final void end() {
        this.stop();
        if (this.config != null) this.readyAt = this.mob.tickCount + MutantsConfig.cooldown(this.mob, this.config.cooldown().get() * (Stage.isEnd(this.mob) ? 0.7 : 1.0));
        this.brain.pause = 10 + this.mob.getRandom().nextInt(16);
        if (Stage.isEnd(this.mob)) this.brain.pause /= 2;
        this.finish();
        this.target = null;
    }

    protected final void face(double turn) {
        if (this.target != null) this.mob.getLookControl().setLookAt(this.target, (float) turn, 40.0F);
        this.mob.yBodyRot = Mth.approachDegrees(this.mob.yBodyRot, this.mob.getYHeadRot(), (float) turn);
        this.mob.setYRot(this.mob.yBodyRot);
    }

    /** Punto de su cuerpo: {@code front} hacia delante, {@code left} a su izquierda y {@code up} desde los pies. */
    protected final Vec3 at(double front, double left, double up) {
        Vec3 way = Vec3.directionFromRotation(0.0F, this.mob.yBodyRot);
        return this.mob.position().add(way.x * front + way.z * left, up, way.z * front - way.x * left);
    }

    protected final Vec3 toTarget() {
        return this.target == null ? ZombieCombat.facing(this.mob) : ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
    }

    protected final boolean gone() {
        return !EndermanCombat.canHarm(this.mob, this.target) || this.target.level() != this.mob.level();
    }

    protected final void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.playSound(sound, volume, pitch + this.mob.getRandom().nextFloat() * 0.1F);
    }
}
