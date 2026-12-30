package com.mutantrework.mixin;

import com.mutantrework.client.pig.PigTilt;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Con la camara girada, el raton gira respecto a la superficie. LocalPlayer hereda este metodo sin tocarlo. */
@Mixin(Entity.class)
abstract class EntityTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void mutantrework$turnOnWall(double yaw, double pitch, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && PigTilt.turn(player, yaw, pitch)) ci.cancel();
    }
}
