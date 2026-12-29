package com.mutantrework.vfx;

import com.mutantrework.MutantRework;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Paquete unico servidor > cliente. {@code entityId} es -1 si el efecto no depende de una entidad. */
public record VfxPayload(VfxType vfx, Vec3 pos, Vec3 dir, float size, int color, int duration,
                         int entityId) implements CustomPacketPayload {
    public static final Type<VfxPayload> TYPE = new Type<>(MutantRework.id("vfx"));
    public static final StreamCodec<FriendlyByteBuf, VfxPayload> STREAM_CODEC =
            StreamCodec.ofMember(VfxPayload::write, VfxPayload::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeEnum(this.vfx);
        buf.writeVec3(this.pos);
        buf.writeVec3(this.dir);
        buf.writeFloat(this.size);
        buf.writeInt(this.color);
        buf.writeVarInt(this.duration);
        buf.writeVarInt(this.entityId);
    }

    private static VfxPayload read(FriendlyByteBuf buf) {
        return new VfxPayload(buf.readEnum(VfxType.class), buf.readVec3(), buf.readVec3(), buf.readFloat(),
                buf.readInt(), buf.readVarInt(), buf.readVarInt());
    }

    @Override
    public Type<VfxPayload> type() {
        return TYPE;
    }
}
