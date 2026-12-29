package com.mutantrework.mixin;

import com.mutantrework.vfx.Vfx;
import fuzs.mutantmonsters.world.item.HulkHammerItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Onda visible del Hulk Hammer. */
@Mixin(HulkHammerItem.class)
public abstract class HulkHammerVfxMixin {
    @Inject(method = "useOn", at = @At(value = "INVOKE",
            target = "Lfuzs/mutantmonsters/world/level/SeismicWave;createWaves(Lnet/minecraft/world/level/Level;Ljava/util/List;IIIII)V"))
    private void mutantrework$impact(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Player player = context.getPlayer();
        if (player != null && context.getLevel() instanceof ServerLevel level) {
            Vec3 dir = Vec3.directionFromRotation(0.0F, player.getYRot());
            Vfx.slam(level, player.position().add(dir.scale(1.5)), dir.x, dir.z, 2.5F, Vfx.ZOMBIE);
        }
    }
}
