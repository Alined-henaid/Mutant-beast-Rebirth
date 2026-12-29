package com.mutantrework.skeleton;

import com.mutantrework.MutantsConfig;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.AnimatedEntity;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Un ataque del esqueleto mutante. {@link SkeletonAttackGoal} elige cual usar y le pasa los ticks. */
abstract class SkeletonAttack {
    /** Peso de lo que debe pasar antes que cualquier otro ataque. */
    protected static final int URGENT = 100000;
    /** Altura de la ballesta al apuntar, igual que en el modelo. */
    protected static final double SHOULDER = 3.3;

    protected final MutantSkeleton mob;
    protected final SkeletonBrain brain;
    /** Nulo si no es un ataque configurable. */
    @Nullable
    protected final ReworkConfig.Attack config;
    private final EntityAnimation first;
    /** Version acelerada para la ultima etapa. Nula si no tiene. */
    @Nullable
    private final EntityAnimation fast;
    private EntityAnimation current;
    private int readyAt;
    private boolean finished;
    /** Fijo durante todo el ataque: puede morir o irse a la mitad. */
    protected LivingEntity target;
    /** Donde estaba el objetivo al fijar la punteria. */
    protected Vec3 aim = Vec3.ZERO;

    protected SkeletonAttack(MutantSkeleton mob, SkeletonBrain brain, @Nullable ReworkConfig.Attack config, EntityAnimation animation) {
        this(mob, brain, config, animation, null);
    }

    protected SkeletonAttack(MutantSkeleton mob, SkeletonBrain brain, @Nullable ReworkConfig.Attack config, EntityAnimation animation,
                             @Nullable EntityAnimation fast) {
        this.mob = mob;
        this.brain = brain;
        this.config = config;
        this.first = animation;
        this.fast = fast;
        this.current = animation;
    }

    /** Etapas en las que lo usa. */
    boolean allowed(Stage stage) {
        return stage != Stage.START;
    }

    boolean isReady() {
        return this.config == null || this.config.enabled().get() && this.mob.tickCount >= this.readyAt;
    }

    /** Probabilidad relativa de usarlo ahora. 0 si no procede. */
    abstract int weight(LivingEntity target, double distance);

    boolean needsSight() {
        return true;
    }

    /** Si puede seguir disparando a un jugador atrapado en la red. */
    boolean worksOnNet() {
        return false;
    }

    /** Si dispara la ballesta con la izquierda mientras la derecha sostiene el hacha del zombie. */
    boolean worksWithAxe() {
        return false;
    }

    /** Si toca al jugador o el suelo: no lo empieza desde lo mas alto. */
    boolean needsGround() {
        return false;
    }

    /** Si es un ataque con el hacha del zombie. */
    boolean usesAxe() {
        return false;
    }

    final void begin(LivingEntity target) {
        this.target = target;
        this.current = this.fast != null && Stage.isEnd(this.mob) ? this.fast : this.first;
        this.finished = false;
        this.aim = target.getBoundingBox().getCenter();
    }

    final EntityAnimation animation() {
        return this.current;
    }

    /** Tick de la animacion normal, llevado a la acelerada si es la que usa. */
    protected final int at(int tick) {
        return this.fast == null || this.current != this.fast ? tick
                : Math.round((float) tick * this.fast.duration() / this.first.duration());
    }

    protected final void play(EntityAnimation animation) {
        this.current = animation;
        AnimatedEntity.sendAnimationPacket(this.mob, animation);
    }

    /** Termina antes de que acabe la animacion. */
    protected final void finish() {
        this.finished = true;
    }

    final boolean isFinished() {
        return this.finished;
    }

    void start(ServerLevel level) {
    }

    /** @param tick tick de la animacion en curso */
    abstract void tick(ServerLevel level, int tick);

    /** Siempre se llama, tambien si muere a mitad. */
    void stop() {
    }

    final void end() {
        this.stop();
        if (this.config != null) this.readyAt = this.mob.tickCount + MutantsConfig.cooldown(this.mob, this.config.cooldown().get() * (Stage.isEnd(this.mob) ? 0.65 : 1.0));
        this.brain.pause = Stage.isEnd(this.mob) ? 3 + this.mob.getRandom().nextInt(6) : 8 + this.mob.getRandom().nextInt(13);
        this.target = null;
    }

    /** Apunta al objetivo hasta el tick {@code lock}, adelantandose {@code lead} ticks. Desde ahi la direccion queda fijada. */
    protected final void track(int tick, int lock, double lead) {
        if (tick <= lock) {
            Vec3 ahead = this.target.getDeltaMovement().multiply(lead, 0.0, lead);
            if (ahead.lengthSqr() > 9.0) ahead = ahead.scale(3.0 / ahead.length());
            this.aim = this.target.getBoundingBox().getCenter().add(ahead);
        }
        this.mob.getLookControl().setLookAt(this.aim.x, this.aim.y, this.aim.z, 30.0F, 40.0F);
    }

    /** Punta de la ballesta apuntando a {@code aim}. Si queda dentro de una pared usa el centro del cuerpo. */
    protected final Vec3 muzzle() {
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(this.mob);
        double height = skeleton.mutantrework$flag(ReworkedSkeleton.ON_CEILING) ? this.mob.getBbHeight() - SHOULDER : SHOULDER + Hover.lift(this.mob);
        Vec3 chest = this.mob.position().add(0.0, height, 0.0);
        Vec3 way = SkeletonCombat.aim(chest, this.aim, this.mob);
        Vec3 flat = ZombieCombat.flat(chest, this.aim, this.mob);
        double side = skeleton.mutantrework$flag(ReworkedSkeleton.ARM_LOST) || skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_AXE) ? -0.35 : 0.35;
        Vec3 tip = chest.add(way.scale(2.0)).add(-flat.z * side, 0.0, flat.x * side);
        return SkeletonCombat.isOpen(this.mob.level(), chest, tip, this.mob) ? tip : chest;
    }

    protected final void flash(ServerLevel level, Vec3 pos, float size, int color) {
        Vfx.send(level, VfxType.MUZZLE, pos, SkeletonCombat.aim(pos, this.aim, this.mob), size, color, 1, null);
    }

    /** Sonidos de cargar la ballesta, repartidos hasta el tick {@code ready}. */
    protected final void loadingSounds(int tick, int ready) {
        if (tick == 2) this.sound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.5F, 0.7F);
        else if (tick == ready / 2 + 1) this.sound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.5F, 0.7F);
        else if (tick == ready) this.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.5F, 0.8F);
    }

    protected final void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.playSound(sound, volume, pitch + this.mob.getRandom().nextFloat() * 0.1F);
    }
}
