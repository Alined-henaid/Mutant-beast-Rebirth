package com.mutantrework.mixin;

import com.mutantrework.ReworkConfig;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * El original escribe "Index" en la etiqueta equivocada y lee la lista con el tipo 9 (lista) en vez de 10
 * (compound), asi que los bloques que carga el Enderman desaparecen al recargar. Se guardan en una clave propia.
 */
@Mixin(MutantEnderman.class)
public abstract class MutantEndermanHeldBlocksMixin {
    @Unique
    private static final String MUTANTREWORK$KEY = "mutantrework:held_blocks";

    @Shadow
    private int[] heldBlock;
    @Shadow
    private int[] heldBlockTick;

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$save(CompoundTag tag, CallbackInfo ci) {
        if (!ReworkConfig.ENDERMAN_HELD_BLOCKS.get()) return;
        ListTag list = new ListTag();
        for (int i = 0; i < this.heldBlock.length; i++) {
            if (this.heldBlock[i] > 0) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Arm", (byte) i);
                entry.putInt("Tick", this.heldBlockTick[i]);
                entry.put("State", NbtUtils.writeBlockState(Block.stateById(this.heldBlock[i])));
                list.add(entry);
            }
        }
        if (!list.isEmpty()) tag.put(MUTANTREWORK$KEY, list);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$load(CompoundTag tag, CallbackInfo ci) {
        if (!ReworkConfig.ENDERMAN_HELD_BLOCKS.get()) return;
        ListTag list = tag.getList(MUTANTREWORK$KEY, Tag.TAG_COMPOUND);
        var blocks = ((MutantEnderman) (Object) this).level().holderLookup(Registries.BLOCK);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int arm = entry.getByte("Arm");
            if (arm < 0 || arm >= this.heldBlock.length) continue;
            this.heldBlock[arm] = Block.getId(NbtUtils.readBlockState(blocks, entry.getCompound("State")));
            this.heldBlockTick[arm] = entry.getInt("Tick");
        }
    }
}
