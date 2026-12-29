package com.mutantrework.vfx;

import com.mutantrework.MutantRework;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> REGISTRY =
            DeferredRegister.create(Registries.PARTICLE_TYPE, MutantRework.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, ParticleType<VfxParticleOptions>> SMOKE = register("smoke");
    public static final DeferredHolder<ParticleType<?>, ParticleType<VfxParticleOptions>> GLOW = register("glow");
    public static final DeferredHolder<ParticleType<?>, ParticleType<VfxParticleOptions>> SPARK = register("spark");
    public static final DeferredHolder<ParticleType<?>, ParticleType<VfxParticleOptions>> DEBRIS = register("debris");

    private ModParticles() {
    }

    private static DeferredHolder<ParticleType<?>, ParticleType<VfxParticleOptions>> register(String name) {
        return REGISTRY.register(name, () -> new ParticleType<VfxParticleOptions>(false) {
            private final MapCodec<VfxParticleOptions> codec = VfxParticleOptions.codec(this);
            private final StreamCodec<RegistryFriendlyByteBuf, VfxParticleOptions> streamCodec =
                    VfxParticleOptions.streamCodec(this);

            @Override
            public MapCodec<VfxParticleOptions> codec() {
                return this.codec;
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, VfxParticleOptions> streamCodec() {
                return this.streamCodec;
            }
        });
    }
}
