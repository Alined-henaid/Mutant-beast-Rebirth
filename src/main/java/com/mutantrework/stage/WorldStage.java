package com.mutantrework.stage;

import com.mutantrework.ReworkConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Etapa del mundo, guardada con el mundo principal. */
public final class WorldStage extends SavedData {
    private static final String NAME = "mutantrework_stage";
    private static final Factory<WorldStage> FACTORY = new Factory<>(WorldStage::new, WorldStage::load, null);

    private Stage stage = Stage.START;

    private static WorldStage load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldStage data = new WorldStage();
        data.stage = Stage.byId(tag.getInt("Stage"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Stage", this.stage.ordinal());
        return tag;
    }

    private static WorldStage data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Con las etapas apagadas todos nacen como en la segunda. */
    public static Stage get(MinecraftServer server) {
        return ReworkConfig.STAGES.get() ? data(server).stage : Stage.NETHER;
    }

    public static void set(MinecraftServer server, Stage stage) {
        WorldStage data = data(server);
        data.stage = stage;
        data.setDirty();
    }

    /** Solo sube. Avisa a todos. */
    static void reach(MinecraftServer server, Stage stage) {
        if (!ReworkConfig.STAGES.get() || data(server).stage.compareTo(stage) >= 0) return;
        set(server, stage);
        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("mutantrework.stage." + stage.name().toLowerCase(java.util.Locale.ROOT)).withStyle(net.minecraft.ChatFormatting.DARK_RED), false);
    }
}
