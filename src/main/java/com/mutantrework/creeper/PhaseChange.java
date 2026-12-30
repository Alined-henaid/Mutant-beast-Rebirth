package com.mutantrework.creeper;

import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Pierde piel y se revela como robot. Pasa antes que cualquier ataque. */
final class PhaseChange extends CreeperAttack {
    /** Piezas sueltas de client.vfx.PartEffect que salen volando al perder el disfraz. */
    private static final int[] GEAR = {4, 5, 6, 6, 6, 6};

    private int next;

    PhaseChange(MutantCreeper mob, CreeperBrain brain) {
        super(mob, brain, null, CreeperAction.REVEAL);
    }

    @Override
    int weight(@Nullable LivingEntity target, double distance, boolean sight) {
        return this.brain.wantedPhase() > this.brain.phase() ? URGENT : 0;
    }

    @Override
    void start(ServerLevel level) {
        this.next = this.brain.wantedPhase();
        if (this.next == 3) this.play(CreeperAction.OVERLOAD);
        this.sound(SoundEvents.REDSTONE_TORCH_BURNOUT, 2.0F, 0.6F);
        this.sound(SoundEvents.BEACON_DEACTIVATE, 2.0F, 0.6F);
    }

    @Override
    void tick(ServerLevel level, int tick) {
        this.face(4.0);
        int tear = CreeperAction.TEAR_START;
        if (tick == tear) {
            boolean jumped = this.brain.phase() == 1;
            this.brain.state().mutantrework$setPhase(this.next);
            if (jumped) this.brain.raisePlates();
            this.sound(SoundEvents.FIRECHARGE_USE, 2.0F, 0.7F);
            if (this.next == 3) this.shed(level);
        }
        if (tick > tear && tick < tear + CreeperAction.TEAR_TICKS && tick % 6 == 0) this.sound(SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.8F);
        if (tick == 26) this.sound(SoundEvents.BEACON_ACTIVATE, 2.0F, 0.6F);
        if (this.next == 2 && tick >= 24 && tick < 40 && tick % 4 == 0) {
            this.sound(SoundEvents.ANVIL_PLACE, 0.9F, 0.8F + tick * 0.01F);
            Vfx.send(level, VfxType.FORGE, this.at(tick % 8 == 0 ? 1.0 : -0.9, 1.6), 0.8F, Vfx.REDSTONE, 1);
        }
    }

    /** Onda roja: salen volando el casco, la mochila y las botas, y aparta a quien este encima. */
    private void shed(ServerLevel level) {
        Vfx.slam(level, this.mob.position(), 0.0, 0.0, 6.0F, Vfx.REDSTONE);
        Vfx.send(level, VfxType.SHELL, this.mob.position().add(0.0, 1.4, 0.0), 4.5F, Vfx.REDSTONE, 9);
        this.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 1.3F);
        for (int i = 0; i < GEAR.length; i++) {
            Vec3 way = Vec3.directionFromRotation(0.0F, i * 60.0F + this.mob.getRandom().nextInt(40));
            Vec3 from = this.mob.position().add(way.scale(0.6)).add(0.0, GEAR[i] == 4 ? 3.0 : GEAR[i] == 5 ? 2.0 : 0.6, 0.0);
            Vfx.send(level, VfxType.PART, from, way.scale(0.3).add(0.0, 0.4, 0.0), GEAR[i] + (Stage.isEnd(this.mob) ? Vfx.END_PART : 0), 0xFFFFFF, 100, null);
        }
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(4.0), other -> CreeperCombat.canHarm(this.mob, other))) {
            Vec3 push = com.mutantrework.zombie.ZombieCombat.flat(this.mob.position(), near.position(), this.mob).scale(1.0).add(0.0, 0.4, 0.0);
            CreeperCombat.hit(this.mob, this.mob.damageSources().mobAttack(this.mob), near, 3.0F, push);
        }
    }

    @Override
    void stop() {
        // Si algo lo corto antes de rasgarse, la fase cambia igual
        if (this.brain.phase() >= this.next) return;
        boolean first = this.brain.phase() == 1;
        this.brain.state().mutantrework$setPhase(this.next);
        if (first) this.brain.raisePlates();
    }
}
