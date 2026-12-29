package com.mutantrework;

import com.mutantrework.stage.MutantEgg;
import com.mutantrework.pig.SurfacePayload;
import com.mutantrework.client.vfx.VfxManager;
import com.mutantrework.entity.ModEntities;
import com.mutantrework.golem.GolemItems;
import com.mutantrework.pig.PigRegistry;
import com.mutantrework.pig.TugPayload;
import com.mutantrework.skeleton.StrugglePayload;
import com.mutantrework.vfx.ModParticles;
import com.mutantrework.vfx.VfxPayload;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

@Mod(MutantRework.MOD_ID)
public class MutantRework {
    public static final String MOD_ID = "mutantrework";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MutantRework(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ReworkConfig.SPEC);
        container.registerConfig(ModConfig.Type.COMMON, MutantsConfig.SPEC, MutantsConfig.FILE);
        ModParticles.REGISTRY.register(modBus);
        ModSounds.register(modBus);
        ModEntities.register(modBus);
        PigRegistry.register(modBus);
        GolemItems.register(modBus);
        MutantEgg.register(modBus);
        modBus.addListener(MutantRework::registerPayloads);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // VfxManager es de cliente: solo se carga al recibir el paquete, nunca en el servidor dedicado
        event.registrar("1").playToClient(VfxPayload.TYPE, VfxPayload.STREAM_CODEC,
                        (payload, context) -> VfxManager.accept(payload))
                .playToServer(StrugglePayload.TYPE, StrugglePayload.STREAM_CODEC, StrugglePayload::handle)
                .playToServer(SurfacePayload.TYPE, SurfacePayload.CODEC, SurfacePayload::handle)
                .playToServer(TugPayload.TYPE, TugPayload.CODEC, TugPayload::handle);
    }
}
