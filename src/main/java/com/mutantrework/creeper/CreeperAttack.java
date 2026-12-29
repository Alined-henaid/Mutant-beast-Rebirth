package com.mutantrework.creeper;

import com.mutantrework.MutantsConfig;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Un ataque del creeper mutante. {@link CreeperAttackGoal} elige cual usar y le pasa los ticks. */
abstract class CreeperAttack {
    /** Peso de lo que debe pasar antes que cualquier otro ataque. */
    protected static final int URGENT = 100000;

    protected final MutantCreeper mob;
    protected final CreeperBrain brain;
    private final ReworkedCreeper state;
    /** Nulo si no es un ataque configurable. */
    @Nullable
    protected final ReworkConfig.Attack config;
    private final CreeperAction first;
    private int readyAt;
    /** Fijo durante todo el ataque. Nulo solo en los cambios de fase. */
    @Nullable
    protected LivingEntity target;

    protected CreeperAttack(MutantCreeper mob, CreeperBrain brain, @Nullable ReworkConfig.Attack config, CreeperAction first) {
        this.mob = mob;
        this.brain = brain;
        this.state = ReworkedCreeper.of(mob);
        this.config = config;
        this.first = first;
    }

    /** Etapas en las que lo usa. */
    boolean allowed(Stage stage) {
        return stage != Stage.START;
    }

    boolean isReady() {
        return this.config == null || this.config.enabled().get() && this.mob.tickCount >= this.readyAt;
    }

    /** Probabilidad relativa de usarlo ahora. 0 si no procede. */
    abstract int weight(@Nullable LivingEntity target, double distance, boolean sight);

    final void begin(ServerLevel level, @Nullable LivingEntity target) {
        this.target = target;
        this.play(this.first);
        this.start(level);
    }

    protected final void play(CreeperAction action) {
        this.state.mutantrework$setAction(action);
    }

    protected final CreeperAction action() {
        return this.state.mutantrework$action();
    }

    protected final void finish() {
        this.play(CreeperAction.NONE);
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
        boolean overload = this.brain.phase() == 3;
        if (this.config != null) this.readyAt = this.mob.tickCount + MutantsConfig.cooldown(this.mob, this.config.cooldown().get() * (overload ? 0.7 : 1.0));
        this.brain.pause = (overload ? 6 : 14) + this.mob.getRandom().nextInt(overload ? 8 : 16);
        if (Stage.isEnd(this.mob)) this.brain.pause /= 2;
        this.finish();
        this.target = null;
    }

    protected final void face(double turn) {
        if (this.target != null) this.mob.getLookControl().setLookAt(this.target, (float) turn, 40.0F);
        // El cuerpo entero acompana: aqui la cabeza no gira sola
        this.mob.yBodyRot = net.minecraft.util.Mth.approachDegrees(this.mob.yBodyRot, this.mob.getYHeadRot(), (float) turn);
        this.mob.setYRot(this.mob.yBodyRot);
    }

    /** Punto de su cuerpo: {@code front} hacia delante y {@code up} desde los pies. */
    protected final Vec3 at(double front, double up) {
        return this.mob.position().add(Vec3.directionFromRotation(0.0F, this.mob.yBodyRot).scale(front)).add(0.0, up, 0.0);
    }

    protected final Vec3 toTarget() {
        return this.target == null ? ZombieCombat.facing(this.mob) : ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
    }

    protected final void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.playSound(sound, volume, pitch + this.mob.getRandom().nextFloat() * 0.1F);
    }
}
