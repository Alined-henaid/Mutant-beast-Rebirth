package com.mutantrework.zombie;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.ThrownAxe;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Lanza el hacha como un bumeran que, en vez de volver, acaba en manos de un esqueleto mutante. */
final class AxePass extends ZombieAttack {
    private static final int WARN = 10;
    private static final int THROW = 28;

    @Nullable
    private MutantSkeleton partner;

    AxePass(MutantZombie mob, ZombieBrain brain) {
        super(mob, brain, ReworkConfig.AXE_PASS, ZombieAnimations.AXE_THROW);
    }

    @Override
    boolean allowed(Stage stage) {
        return stage == Stage.END;
    }

    @Override
    int weight(LivingEntity target, double distance) {
        this.partner = this.brain.allies.skeleton();
        return this.partner != null && distance > 5.0 && distance < 34.0 && this.brain.hasAxe() && SkeletonBrain.canCatch(this.partner) ? 45 : 0;
    }

    @Override
    void start(ServerLevel level) {
        this.sound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ROAR_SOUND_EVENT, 2.5F, 1.0F);
    }

    @Override
    void tick(ServerLevel level, int tick) {
        this.aim(tick, THROW - 5);
        if (tick == WARN) {
            Vfx.send(level, VfxType.WARNING_LANE, this.mob.position(), Vec3.ZERO, (float) Math.min(this.mob.distanceTo(this.target) + 4.0, 38.0),
                    Vfx.DANGER, THROW - WARN, this.mob);
        }
        if (tick != THROW || this.partner == null || !this.partner.isAlive()) return;
        Vec3 from = this.mob.position().add(this.dir.x * 1.5, 2.4, this.dir.z * 1.5);
        ThrownAxe axe = new ThrownAxe(this.mob, from, this.dir, null).boomerang(this.target, this.partner);
        ZombieBrain.setGear(this.mob, Gear.AXE, false);
        level.addFreshEntity(axe);
        this.brain.lend(this.partner, axe);
        SkeletonBrain.awaitAxe(this.partner);
        this.sound(SoundEvents.TRIDENT_THROW, 3.0F, 0.5F);
    }

    @Override
    void stop() {
        this.partner = null;
    }
}
