package com.mutantrework.mixin;

import com.mutantrework.client.enderman.EndermanSenses;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Apaga el entorno cerca del agujero negro y lo ahoga con cada onda del rugido. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @ModifyReturnValue(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"))
    private float mutantrework$muffle(float volume, float multiplier, SoundSource source) {
        return volume * EndermanSenses.hearing(source);
    }
}
