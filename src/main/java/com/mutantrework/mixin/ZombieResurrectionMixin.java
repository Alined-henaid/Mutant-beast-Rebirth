package com.mutantrework.mixin;

import org.spongepowered.asm.mixin.injection.ModifyArg;
import net.minecraft.world.entity.SpawnGroupData;
import com.mutantrework.ReworkConfig;
import com.mutantrework.stage.Stage;
import com.mutantrework.zombie.HordeEquipment;
import com.mutantrework.zombie.ReworkedZombie;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mutantrework.coop.Truce;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import fuzs.mutantmonsters.world.level.ZombieResurrection;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Los zombies que salen del suelo son de cualquier tipo y vienen armados. */
@Mixin(ZombieResurrection.class)
public abstract class ZombieResurrectionMixin {
    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE",
            target = "Lfuzs/mutantmonsters/world/level/ZombieResurrection;getZombieByLocation(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/entity/EntityType;"))
    private EntityType<? extends Zombie> mutantrework$anyType(EntityType<? extends Zombie> original,
                                                              @Local(argsOnly = true) MutantZombie summoner) {
        return ReworkedZombie.of(summoner).mutantrework$brain() == null ? original
                : HordeEquipment.randomType(summoner.getRandom());
    }

    /** Sin bebes ni gallinas con jinete. */
    @ModifyArg(method = "update", index = 3, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/Zombie;finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;"))
    private SpawnGroupData mutantrework$onlyAdults(SpawnGroupData original) {
        SpawnGroupData adults = HordeEquipment.adults();
        return adults == null ? original : adults;
    }

    @Inject(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private void mutantrework$equip(MutantZombie summoner, CallbackInfoReturnable<Boolean> cir, @Local Zombie zombie) {
        Truce.markSummoned(zombie);
        if (ReworkConfig.ZOMBIE_NO_BABIES.get()) zombie.setBaby(false);
        if (ReworkedZombie.of(summoner).mutantrework$brain() != null) HordeEquipment.equip(zombie, Stage.of(summoner));
    }
}
