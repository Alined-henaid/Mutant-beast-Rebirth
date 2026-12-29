package com.mutantrework.pig;

import com.mutantrework.MutantRework;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Quien conduce un cerdo cambia de superficie. */
public record SurfacePayload(Direction surface) implements CustomPacketPayload {
    public static final Type<SurfacePayload> TYPE = new Type<>(MutantRework.id("pig_surface"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SurfacePayload> CODEC =
            StreamCodec.composite(Direction.STREAM_CODEC, SurfacePayload::surface, SurfacePayload::new);

    public static void handle(SurfacePayload payload, IPayloadContext context) {
        if (!(context.player().getVehicle() instanceof SpiderPig pig) || pig.getControllingPassenger() != context.player()
                || !pig.isSaddled() || !ReworkedPig.of(pig).mutantrework$canClimb()) return;
        ReworkedPig.of(pig).mutantrework$setSurface(payload.surface);
    }

    @Override
    public Type<SurfacePayload> type() {
        return TYPE;
    }
}
