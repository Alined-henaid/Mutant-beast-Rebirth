package com.mutantrework.coop;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.Courier;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Los zombies que un zombie mutante manda, de uno en uno, con mejoras para sus aliados. */
public final class Convoy {
    private static final int ROUND = 3;
    private static final int FIRST_WAIT = 240;
    private static final int NEXT_WAIT = 50;
    private static final int ROUND_WAIT = 900;

    private final MutantZombie mob;
    private int wait = FIRST_WAIT;
    private int sent;
    @Nullable
    private Courier walking;

    public Convoy(MutantZombie mob) {
        this.mob = mob;
    }

    /** Cada 10 ticks. */
    public void tick(ServerLevel level, Allies allies) {
        if (this.mob.getTarget() == null) return;
        if (this.walking != null) {
            if (!this.walking.isRemoved() && this.walking.isAlive()) return;
            this.walking = null;
            this.wait = this.sent >= ROUND ? ROUND_WAIT : NEXT_WAIT;
            if (this.sent >= ROUND) this.sent = 0;
        }
        if ((this.wait -= 10) > 0) return;
        this.wait = 100;
        MutantSkeleton skeleton = ReworkConfig.COURIERS.get() ? allies.skeleton() : null;
        MutantCreeper creeper = ReworkConfig.CREEPER_COURIERS.get() ? allies.creeper() : null;
        if (!this.send(level, skeleton, Boon.PAULDRONS, Boon.KNEES, Boon.ARROWS)) this.send(level, creeper, Boon.GREAVES, Boon.HELMET);
    }

    private boolean send(ServerLevel level, @Nullable Mob receiver, Boon... boons) {
        if (receiver == null) return false;
        for (Boon boon : boons) {
            if (boon.in(receiver)) continue;
            Vec3 pos = this.spot(level, receiver);
            if (pos == null) return false;
            this.walking = new Courier(this.mob, receiver, boon, pos);
            level.addFreshEntity(this.walking);
            this.sent++;
            this.mob.playSound(ModSoundEvents.ENTITY_MUTANT_ZOMBIE_ROAR_SOUND_EVENT.value(), 2.0F, 1.1F);
            Vfx.send(level, VfxType.SMOKE_BURST, pos, 1.6F, Vfx.DUST, 1);
            return true;
        }
        return false;
    }

    /** Suelo libre al lado del zombie, a algunos pasos de quien lo recibe: asi da tiempo a pararlo. */
    @Nullable
    private Vec3 spot(ServerLevel level, Mob receiver) {
        for (int i = 0; i < 12; i++) {
            Vec3 pos = this.mob.position().add(Vec3.directionFromRotation(0.0F, this.mob.getRandom().nextInt(360))
                    .scale(3.0 + this.mob.getRandom().nextDouble() * 5.0));
            double y = ZombieCombat.ground(level, pos.x, pos.y, pos.z, 3, 5);
            if (Double.isNaN(y) || !level.getBlockState(BlockPos.containing(pos.x, y + 1.1, pos.z)).isAir()) continue;
            pos = new Vec3(pos.x, y, pos.z);
            if (receiver.distanceToSqr(pos) > 64.0 || i > 7) return pos;
        }
        return null;
    }
}
