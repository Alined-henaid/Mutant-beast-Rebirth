package com.mutantrework.creeper;

import net.neoforged.bus.api.EventPriority;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.server.level.ServerLevel;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class CreeperEvents {
    private CreeperEvents() {
    }

    /** Tarde: los golpes que ya anulo otro no gastan los escudos. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof MutantCreeper mob && mob.isAlive() && event.getAmount() > 0.0F) {
            CreeperBrain brain = ReworkedCreeper.of(mob).mutantrework$brain();
            if (brain != null && mob.level() instanceof ServerLevel level && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                float left = brain.orbit.absorb(level, event.getAmount());
                if (left <= 0.0F) {
                    event.setCanceled(true);
                    return;
                }
                event.setAmount(left);
            }
            event.setAmount(CreeperCombat.armor(mob, event.getSource(), event.getAmount()));
        }
    }
}
