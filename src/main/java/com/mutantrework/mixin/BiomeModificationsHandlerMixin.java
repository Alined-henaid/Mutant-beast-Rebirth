package com.mutantrework.mixin;

import com.mutantrework.ReworkConfig;
import com.mutantrework.stage.MutantTuning;
import fuzs.mutantmonsters.handler.BiomeModificationsHandler;
import fuzs.puzzleslib.api.biome.v1.MobSpawnSettingsContext;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Aparicion natural segun mutantrework-mutantes.toml, sin contar los pesos de mutantmonsters-common.toml. El original redondea el peso a un entero y nunca baja de 1. */
@Mixin(BiomeModificationsHandler.class)
abstract class BiomeModificationsHandlerMixin {
    /** El peso de fabrica de los cuatro mutantes. */
    @Unique
    private static final double mutantrework$DEFAULT = 0.05;

    @ModifyVariable(method = "addMutantSpawn", at = @At("HEAD"), argsOnly = true)
    private static double mutantrework$spawnWeight(double original, MobSpawnSettingsContext settings, double same, EntityType<?> vanilla, EntityType<?> mutant) {
        double weight = ReworkConfig.OWN_SPAWNS.get() ? mutantrework$DEFAULT : original;
        int times = MutantTuning.weight(mutant);
        if (times == 1 || weight <= 0.0) return weight;
        for (MobSpawnSettings.SpawnerData data : settings.getSpawnerData(MobCategory.MONSTER)) {
            int common = data.getWeight().asInt();
            if (data.type == vanilla && common > 0) return (Math.max(1, (int) (common * weight)) * times + 0.5) / common;
        }
        return weight;
    }
}
