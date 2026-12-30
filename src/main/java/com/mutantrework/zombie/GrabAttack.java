package com.mutantrework.zombie;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.ZombieGrip;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModRegistry;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Atrapa a un jugador con la mano izquierda y lo estruja. Si no se suelta a tiempo, lo estampa contra el suelo y lo
 * remata con el hacha; si se suelta, el zombie queda un momento aturdido.
 */
final class GrabAttack extends ZombieAttack {
    private static final int CATCH = 13;
    private static final double REACH = 4.2;
    private static final int SQUEEZE = 10;
    /** Fase SMASH: choque contra el suelo y hachazo. */
    private static final int GROUND = 9;
    private static final int BLOW = 28;

    @Nullable
    private ZombieGrip grip;

    GrabAttack(MutantZombie mob, ZombieBrain brain) {
        super(mob, brain, ReworkConfig.GRAB, ZombieAnimations.SNATCH);
    }

    @Override
    int weight(LivingEntity target, double distance) {
        return target instanceof Player && distance < 4.5 && this.sameHeight(target) && this.brain.hasAxe()
                && this.mob.onGround() && !target.isPassenger() ? 35 : 0;
    }

    @Override
    void start(ServerLevel level) {
        this.grip = null;
        this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_GRUNT_SOUND_EVENT, 1.6F, 0.9F);
        Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, (float) REACH + 0.5F, Vfx.DANGER, CATCH, this.mob);
    }

    @Override
    void tick(ServerLevel level, int tick) {
        EntityAnimation phase = this.animation();
        if (phase == ZombieAnimations.SNATCH) {
            this.aim(tick, CATCH - 4);
            if (tick == CATCH - 4) this.mob.setDeltaMovement(this.dir.scale(0.5));
            if (tick == CATCH) this.snatch(level);
            return;
        }
        this.aim(tick, 0);
        if (this.grip == null || phase == ZombieAnimations.STAGGER) return;
        if (!this.grip.isHolding()) {
            if (this.grip.hasEscaped()) this.stagger(level);
            this.release();
            return;
        }
        if (phase == ZombieAnimations.HOLD) this.hold(level, tick);
        else this.smash(level, tick);
    }

    private void snatch(ServerLevel level) {
        this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F);
        Vec3 way = ZombieCombat.flat(this.mob.position(), this.target.position(), this.mob);
        if (!ZombieCombat.canHarm(this.mob, this.target) || this.mob.distanceTo(this.target) > REACH || way.dot(this.dir) < 0.6
                || !this.sameHeight(this.target) || !this.mob.hasLineOfSight(this.target)) return;
        // El escudo lo evita
        if (!ZombieCombat.hit(this.mob, null, this.target, this.config.damage(0.15), Vec3.ZERO) || !this.target.isAlive()) return;
        this.grip = new ZombieGrip(this.mob, this.target);
        this.grip.carry(this.hand(1.2));
        level.addFreshEntity(this.grip);
        this.play(ZombieAnimations.HOLD);
        Vfx.send(level, VfxType.SHAKE, this.target.position(), 3.0F, Vfx.ZOMBIE, 8);
        this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ROAR_SOUND_EVENT, 1.5F, 1.1F);
    }

    /** Donde quedan los pies de la victima, delante de la mano izquierda. */
    private Vec3 hand(double height) {
        return this.mob.position().add(this.dir.scale(2.3)).add(this.dir.z * 0.6, height, -this.dir.x * 0.6);
    }

    private void hold(ServerLevel level, int tick) {
        this.grip.carry(this.hand(1.2));
        if (tick % SQUEEZE == SQUEEZE - 1) {
            this.target.hurt(level.damageSources().source(ModRegistry.PIERCING_MOB_ATTACK_DAMAGE_TYPE, this.mob), this.config.damage(0.1));
            Vfx.send(level, VfxType.SHAKE, this.target.position(), 1.2F, Vfx.ZOMBIE, 5);
            this.sound(SoundEvents.PLAYER_ATTACK_WEAK, 1.0F, 0.5F);
        }
        if (!this.grip.isOver()) return;
        this.grip.seal();
        this.play(ZombieAnimations.SMASH);
        this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ATTACK_SOUND_EVENT, 1.6F, 0.6F);
    }

    private void smash(ServerLevel level, int tick) {
        // Arriba y de golpe al suelo, donde queda sujeto hasta el hachazo
        double height = tick < 6 ? 1.2 + tick * 0.25 : tick < GROUND ? 2.6 - (tick - 5) * 0.65 : 0.0;
        Vec3 floor = GroundCrack.startAt(this.mob, this.dir, 2.3);
        Vec3 at = this.hand(height);
        this.grip.carry(tick < GROUND ? at : new Vec3(at.x, floor.y, at.z));
        if (tick == GROUND) {
            this.target.invulnerableTime = 0;
            ZombieCombat.hit(this.mob, null, this.target, this.config.damage(0.4), Vec3.ZERO);
            Vfx.slam(level, floor, 0.0, 0.0, 3.0F, Vfx.ZOMBIE);
            Vfx.warning(level, floor, 3.2F, BLOW - GROUND, this.mob);
            this.sound(SoundEvents.GENERIC_EXPLODE, 1.4F, 0.8F);
        } else if (tick == BLOW - 3) {
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.5F);
        } else if (tick == BLOW) {
            this.release();
            this.target.invulnerableTime = 0;
            ZombieCombat.area(this.mob, null, floor, 3.2, this.config.damage(1.0), 0.7, 0.8, 0.45, null);
            Vfx.slam(level, floor, 0.0, 0.0, 4.5F, ZombieCombat.fire(this.mob));
            Vfx.send(level, VfxType.FORGE, floor.add(0.0, 0.3, 0.0), 2.5F, ZombieCombat.fire(this.mob), 1);
            this.sound(SoundEvents.GENERIC_EXPLODE, 1.8F, 0.6F);
            this.sound(SoundEvents.ANVIL_LAND, 1.2F, 0.5F);
        }
    }

    private void stagger(ServerLevel level) {
        this.play(ZombieAnimations.STAGGER);
        Vec3 push = this.dir.scale(0.9).add(0.0, 0.35, 0.0);
        this.release();
        this.target.setDeltaMovement(push);
        this.target.hurtMarked = true;
        Vfx.send(level, VfxType.SHOCKWAVE, this.target.position(), 2.0F, Vfx.ZOMBIE, 8);
        this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_HURT_SOUND_EVENT, 1.5F, 0.8F);
    }

    private void release() {
        if (this.grip != null) this.grip.discard();
        this.grip = null;
    }

    @Override
    void stop() {
        this.release();
    }
}
