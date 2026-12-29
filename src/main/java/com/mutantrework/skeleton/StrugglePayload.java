package com.mutantrework.skeleton;

import com.mutantrework.MutantRework;
import com.mutantrework.entity.Struggle;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** El jugador atrapado en la red o la enderquinesis pulsa una tecla de movimiento (0 a 3). */
public record StrugglePayload(byte key) implements CustomPacketPayload {
    public static final Type<StrugglePayload> TYPE = new Type<>(MutantRework.id("struggle"));
    public static final StreamCodec<ByteBuf, StrugglePayload> STREAM_CODEC =
            ByteBufCodecs.BYTE.map(StrugglePayload::new, StrugglePayload::key);

    @Override
    public Type<StrugglePayload> type() {
        return TYPE;
    }

    void handleOn(Player player) {
        for (Entity held : player.level().getEntities(player, player.getBoundingBox().inflate(2.0), Struggle.holding(player))) {
            ((Struggle) held).struggle(this.key & 3);
        }
    }

    public static void handle(StrugglePayload payload, IPayloadContext context) {
        payload.handleOn(context.player());
    }
}
