package com.mutantrework.mixin;

import com.mutantrework.stage.MutantTuning;
import fuzs.mutantmonsters.handler.BiomeModificationsHandler;
import fuzs.puzzleslib.api.biome.v1.MobSpawnSettingsContext;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Aparicion natural por encima del 100 %. El original redondea el peso a un entero y nunca baja de 1. */
@Mixin(BiomeModificationsHandler.class)
abstract class BiomeModificationsHandlerMixin {
    @ModifyVariable(method = "addMutantSpawn", at = @At("HEAD"), argsOnly = true)
    private static double mutantrework$spawnWeight(double weight, MobSpawnSettingsContext settings, double same, EntityType<?> vanilla, EntityType<?> mutant) {
        int times = MutantTuning.weight(mutant);
        if (times == 1 || weight <= 0.0) return weight;
        for (MobSpawnSettings.SpawnerData data : settings.getSpawnerData(MobCategory.MONSTER)) {
            int common = data.getWeight().asInt();
            if (data.type == vanilla && common > 0) return (Math.max(1, (int) (common * weight)) * times + 0.5) / common;
        }
        return weight;
    }
}
