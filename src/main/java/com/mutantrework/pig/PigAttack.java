package com.mutantrework.pig;

import com.mutantrework.MutantsConfig;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Un ataque del cerdo cazador o de su jinete. {@link PigBrain} elige cual usar y le pasa los ticks. */
abstract class PigAttack {
    protected final SpiderPig mob;
    protected final PigBrain brain;
    protected final ReworkedPig state;
    protected final ReworkConfig.Attack config;
    final PigAction action;
    private int readyAt;
    protected LivingEntity target;

    protected PigAttack(PigBrain brain, ReworkConfig.Attack config, PigAction action) {
        this.mob = brain.mob;
        this.brain = brain;
        this.state = ReworkedPig.of(this.mob);
        this.config = config;
        this.action = action;
    }

    final boolean isReady() {
        return this.config.enabled().get() && this.mob.tickCount >= this.readyAt;
    }

    /** Probabilidad relativa de usarlo ahora. 0 si no procede. */
    abstract int weight(LivingEntity target, double distance, boolean sight);

    final void begin(ServerLevel level, LivingEntity target) {
        this.target = target;
        this.state.mutantrework$setAction(this.action);
        this.start(level);
    }

    void start(ServerLevel level) {
    }

    abstract void tick(ServerLevel level, int tick);

    /** Siempre se llama, tambien si muere a mitad. */
    void stop() {
    }

    final void end() {
        this.stop();
        this.readyAt = this.mob.tickCount + MutantsConfig.cooldown(this.mob, this.config.cooldown().get() * (this.state.mutantrework$has(ReworkedPig.STEEL) ? 0.6 : 1.0));
    }

    /** Termina ya. */
    protected final void finish() {
        this.state.mutantrework$setAction(PigAction.NONE);
    }

    protected final boolean onFloor() {
        return this.state.mutantrework$surface() == Direction.DOWN && this.mob.onGround();
    }

    protected final void face(double turn) {
        this.brain.face(this.target.position(), (float) turn);
    }

    /** De donde salen los disparos del jinete. */
    protected final Vec3 muzzle() {
        PigHunter rider = this.brain.rider();
        Vec3 from = rider == null ? this.mob.getEyePosition() : rider.getEyePosition().subtract(0.0, 0.3, 0.0);
        return from.add(this.aim(from).scale(0.7));
    }

    protected final Vec3 aim(Vec3 from) {
        return SkeletonCombat.aim(from, this.target.getBoundingBox().getCenter(), this.mob);
    }

    protected final Vec3 toTarget() {
        return ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
    }

    /** Donde estara dentro de esos ticks si sigue igual. */
    protected final Vec3 ahead(double ticks) {
        Vec3 moved = this.target.position().subtract(this.target.xo, this.target.yo, this.target.zo);
        double flat = moved.horizontalDistance();
        double limit = flat < 1.0E-4 ? 0.0 : Math.min(ticks, 4.0 / flat);
        return this.target.position().add(moved.x * limit, 0.0, moved.z * limit);
    }

    protected final void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.playSound(sound, volume, pitch + this.mob.getRandom().nextFloat() * 0.1F);
    }

    /** Paso para llegar a un punto en esos ticks siguiendo un arco. */
    protected static Vec3 arc(Vec3 from, Vec3 to, double height, float t) {
        float part = Mth.clamp(t, 0.0F, 1.0F);
        return from.lerp(to, part).add(0.0, height * 4.0 * part * (1.0F - part), 0.0);
    }
}
