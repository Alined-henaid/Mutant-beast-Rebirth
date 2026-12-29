package com.mutantrework.coop;

import com.mutantrework.MutantRework;
import com.mutantrework.skeleton.SkeletonBrain;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/** Lo que pasa con las ayudas cuando un mutante muere. */
@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class CoopEvents {
    private CoopEvents() {
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof MutantZombie zombie)) return;
        Entity.RemovalReason reason = zombie.getRemovalReason();
        if (reason != null && reason.shouldDestroy() && Boon.TURRET.in(zombie)) SkeletonBrain.zombieGone(level, zombie);
    }
}
