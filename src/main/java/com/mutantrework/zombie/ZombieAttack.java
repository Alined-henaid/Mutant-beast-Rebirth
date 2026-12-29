package com.mutantrework.zombie;

import com.mutantrework.MutantsConfig;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import fuzs.mutantmonsters.world.entity.AnimatedEntity;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Un ataque del zombie mutante. {@link ZombieAttackGoal} elige cual usar y le pasa los ticks. */
abstract class ZombieAttack {
    protected final MutantZombie mob;
    protected final ZombieBrain brain;
    protected final ReworkConfig.Attack config;
    private final EntityAnimation first;
    private EntityAnimation current;
    private int readyAt;
    /** Fijo durante todo el ataque: puede morir o irse a la mitad. */
    protected LivingEntity target;
    /** Direccion horizontal del golpe, de longitud 1. */
    protected Vec3 dir = Vec3.ZERO;

    protected ZombieAttack(MutantZombie mob, ZombieBrain brain, ReworkConfig.Attack config, EntityAnimation animation) {
        this.mob = mob;
        this.brain = brain;
        this.config = config;
        this.first = animation;
        this.current = animation;
    }

    /** Etapas en las que lo usa. */
    boolean allowed(Stage stage) {
        return stage != Stage.START;
    }

    boolean isReady() {
        return this.config.enabled().get() && this.mob.tickCount >= this.readyAt;
    }

    /** Probabilidad relativa de usarlo ahora. 0 si no procede. */
    abstract int weight(LivingEntity target, double distance);

    /** Si no puede usarlo con el objetivo tras una pared. */
    boolean needsSight() {
        return true;
    }

    final void begin(LivingEntity target) {
        this.target = target;
        this.current = this.opening();
        this.dir = ZombieCombat.flat(this.mob.position(), target.position(), this.mob);
    }

    protected EntityAnimation opening() {
        return this.first;
    }

    /** Animacion en curso. Los ataques por fases la cambian con {@link #play}. */
    final EntityAnimation animation() {
        return this.current;
    }

    protected final void play(EntityAnimation animation) {
        this.current = animation;
        AnimatedEntity.sendAnimationPacket(this.mob, animation);
    }

    void start(ServerLevel level) {
    }

    /** @param tick tick de la animacion en curso */
    abstract void tick(ServerLevel level, int tick);

    /** Siempre se llama, tambien si el zombie muere a mitad. */
    void stop() {
    }

    final void end() {
        this.stop();
        this.readyAt = this.mob.tickCount + MutantsConfig.cooldown(this.mob, this.config.cooldown().get());
        this.brain.pause = this.pause();
        this.target = null;
    }

    protected int pause() {
        return 8 + this.mob.getRandom().nextInt(13);
    }

    /** Sigue al objetivo hasta el tick {@code lock}; desde ahi el golpe queda fijado y se puede esquivar. */
    protected final void aim(int tick, int lock) {
        if (tick <= lock) {
            this.mob.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
            this.dir = ZombieCombat.facing(this.mob);
        } else {
            Vec3 pos = this.mob.position().add(this.dir.scale(8.0));
            this.mob.getLookControl().setLookAt(pos.x, this.mob.getY() + 1.0, pos.z, 30.0F, 30.0F);
        }
    }

    protected final boolean sameHeight(LivingEntity target) {
        return Math.abs(target.getY() - this.mob.getY()) < 2.5;
    }

    protected final void sound(Holder<SoundEvent> sound, float volume, float pitch) {
        this.mob.playSound(sound.value(), volume, pitch + this.mob.getRandom().nextFloat() * 0.15F);
    }

    protected final void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.playSound(sound, volume, pitch + this.mob.getRandom().nextFloat() * 0.15F);
    }
}
