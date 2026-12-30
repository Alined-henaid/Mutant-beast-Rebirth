package com.mutantrework.coop;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.HunterBolt;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** El brazo del esqueleto en la espalda del zombie: dispara solo mientras el pelea. */
public final class BackTurret {
    private static final int RELOAD = 48;
    private static final double RANGE = 30.0;

    private final MutantZombie mob;
    private int reload = RELOAD;

    public BackTurret(MutantZombie mob) {
        this.mob = mob;
    }

    public void tick(ServerLevel level) {
        LivingEntity target = this.mob.getTarget();
        if (this.reload > 0) this.reload--;
        if (this.reload > 0 || this.mob.tickCount % 4 != 0 || target == null || !ZombieCombat.canHarm(this.mob, target)
                || this.mob.distanceToSqr(target) > RANGE * RANGE) return;
        Vec3 from = this.mob.position().add(ZombieCombat.facing(this.mob).scale(-0.4)).add(0.0, 3.7, 0.0);
        Vec3 aim = target.getBoundingBox().getCenter();
        if (!SkeletonCombat.isOpen(level, from, aim, this.mob)) return;
        this.reload = RELOAD;
        Vec3 way = SkeletonCombat.aim(from, aim, this.mob);
        Vec3 tip = from.add(way.scale(1.2));
        level.addFreshEntity(new HunterBolt(this.mob, HunterBolt.Kind.HEAVY, tip, way.scale(4.0), ReworkConfig.ARM_THROW.damage(0.5)));
        this.mob.playSound(SoundEvents.CROSSBOW_SHOOT, 1.6F, 0.8F);
        Vfx.send(level, VfxType.MUZZLE, tip, way, 0.9F, Vfx.HUNTER, 1, null);
    }
}
