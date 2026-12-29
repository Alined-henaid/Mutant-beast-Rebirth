package com.mutantrework;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sonidos propios. Los archivos van en mono: en estereo no se atenuan con la distancia. */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> REGISTRY = DeferredRegister.create(Registries.SOUND_EVENT, MutantRework.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> BUSTER_SHOT = REGISTRY.register("buster_shot", SoundEvent::createVariableRangeEvent);

    /** Rafaga en bucle: la pone el cliente mientras el creeper dispara. */
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_SHOOTING = REGISTRY.register("minigun_shooting", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_FINISH = REGISTRY.register("minigun_finish", SoundEvent::createVariableRangeEvent);

    private ModSounds() {
    }

    static void register(IEventBus modBus) {
        REGISTRY.register(modBus);
    }
}
