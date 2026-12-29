package com.mutantrework.zombie;

import com.mutantrework.MutantRework;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class ZombieEvents {
    private ZombieEvents() {
    }

    /** Escudo de energia: va despues de la tregua entre mutantes, que cancela sus golpes. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof MutantZombie mob) || !(mob.level() instanceof ServerLevel level) || !mob.isAlive()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ZombieBrain brain = ReworkedZombie.of(mob).mutantrework$brain();
        if (brain == null) return;
        float left = brain.absorb(level, event.getSource(), event.getAmount());
        if (left <= 0.0F) event.setCanceled(true);
        else event.setAmount(left);
    }
}
