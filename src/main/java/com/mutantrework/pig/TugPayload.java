package com.mutantrework.pig;

import com.mutantrework.MutantRework;
import com.mutantrework.entity.HookShot;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Un clic del jugador mientras jala de un jinete. */
public record TugPayload(int hook) implements CustomPacketPayload {
    public static final Type<TugPayload> TYPE = new Type<>(MutantRework.id("tug"));
    public static final StreamCodec<ByteBuf, TugPayload> CODEC = ByteBufCodecs.VAR_INT.map(TugPayload::new, TugPayload::hook);

    public static void handle(TugPayload payload, IPayloadContext context) {
        if (context.player().level().getEntity(payload.hook()) instanceof HookShot hook) hook.press(context.player());
    }

    @Override
    public Type<TugPayload> type() {
        return TYPE;
    }
}
