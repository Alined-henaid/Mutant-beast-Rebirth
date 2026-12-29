package com.mutantrework.vfx;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Datos de una particula propia: color RGB, tamano en bloques y vida en ticks. */
public record VfxParticleOptions(ParticleType<VfxParticleOptions> type, int color, float size,
                                 int lifetime) implements ParticleOptions {
    public static MapCodec<VfxParticleOptions> codec(ParticleType<VfxParticleOptions> type) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.optionalFieldOf("color", 0xFFFFFF).forGetter(VfxParticleOptions::color),
                Codec.floatRange(0.01F, 16.0F).optionalFieldOf("size", 0.5F).forGetter(VfxParticleOptions::size),
                Codec.intRange(1, 200).optionalFieldOf("lifetime", 20).forGetter(VfxParticleOptions::lifetime)
        ).apply(instance, (color, size, lifetime) -> new VfxParticleOptions(type, color, size, lifetime)));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, VfxParticleOptions> streamCodec(
            ParticleType<VfxParticleOptions> type) {
        return StreamCodec.composite(
                ByteBufCodecs.INT, VfxParticleOptions::color,
                ByteBufCodecs.FLOAT, VfxParticleOptions::size,
                ByteBufCodecs.VAR_INT, VfxParticleOptions::lifetime,
                (color, size, lifetime) -> new VfxParticleOptions(type, color, size, lifetime));
    }

    @Override
    public ParticleType<?> getType() {
        return this.type;
    }
}
