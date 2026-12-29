package com.mutantrework.mixin;

import com.mutantrework.coop.FetchArmGoal;
import com.mutantrework.stage.Staged;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.OldGoals;
import com.mutantrework.ReworkConfig;
import com.mutantrework.zombie.Gear;
import com.mutantrework.zombie.ReworkedZombie;
import com.mutantrework.zombie.ZombieAnimations;
import com.mutantrework.zombie.ZombieAttackGoal;
import com.mutantrework.zombie.ZombieBrain;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import fuzs.mutantmonsters.world.level.ZombieResurrection;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Equipo, animaciones y ataques nuevos del zombie mutante. La logica esta en el paquete zombie. */
@Mixin(MutantZombie.class)
public abstract class MutantZombieMixin extends Monster implements ReworkedZombie, Staged {
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$TRAITS =
            SynchedEntityData.defineId(MutantZombie.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Byte> mutantrework$GEAR =
            SynchedEntityData.defineId(MutantZombie.class, EntityDataSerializers.BYTE);
    /** Piezas que se le cayeron al ser derribado. */
    @Unique
    private static final EntityDataAccessor<Byte> mutantrework$LOST =
            SynchedEntityData.defineId(MutantZombie.class, EntityDataSerializers.BYTE);
    @Unique
    private static final EntityDataAccessor<Byte> mutantrework$SHIELD =
            SynchedEntityData.defineId(MutantZombie.class, EntityDataSerializers.BYTE);
    @Unique
    private static final EntityDataAccessor<BlockState> mutantrework$ROCK_TOP =
            SynchedEntityData.defineId(MutantZombie.class, EntityDataSerializers.BLOCK_STATE);
    @Unique
    private static final EntityDataAccessor<BlockState> mutantrework$ROCK_BASE =
            SynchedEntityData.defineId(MutantZombie.class, EntityDataSerializers.BLOCK_STATE);

    @Shadow
    @Final
    private List<ZombieResurrection> resurrectionList;
    @Shadow
    private EntityAnimation animation;

    // Sin inicializador: se asigna en registerGoals, que corre antes que los inicializadores de MutantZombie
    @Unique
    @Nullable
    private ZombieBrain mutantrework$brain;
    @Unique
    @Nullable
    private OldGoals mutantrework$old;

    private MutantZombieMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void mutantrework$replaceAttacks(CallbackInfo ci) {
        if (!ReworkConfig.ZOMBIE_REWORK.get()) return;
        MutantZombie self = (MutantZombie) (Object) this;
        this.mutantrework$brain = new ZombieBrain(self);
        this.mutantrework$old = new OldGoals(this.goalSelector, goal -> goal instanceof AnimationGoal<?>);
        this.goalSelector.addGoal(0, new ZombieAttackGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(0, new FetchArmGoal(self));
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void mutantrework$defineData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(mutantrework$TRAITS, Stage.NETHER.ordinal());
        builder.define(mutantrework$GEAR, (byte) 0);
        builder.define(mutantrework$LOST, (byte) 0);
        builder.define(mutantrework$SHIELD, (byte) 0);
        builder.define(mutantrework$ROCK_TOP, Blocks.AIR.defaultBlockState());
        builder.define(mutantrework$ROCK_BASE, Blocks.AIR.defaultBlockState());
    }

    @ModifyReturnValue(method = "getAnimations", at = @At("RETURN"))
    private EntityAnimation[] mutantrework$addAnimations(EntityAnimation[] original) {
        return ZombieAnimations.extend(original);
    }

    /** El original empieza aqui sus golpes. Con el rework los elige ZombieAttackGoal. */
    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void mutantrework$noOldAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (this.mutantrework$brain != null && !this.mutantrework$brain.usesOldAttack()) cir.setReturnValue(true);
    }

    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void mutantrework$think(CallbackInfo ci) {
        if (this.mutantrework$brain == null) return;
        this.mutantrework$brain.think();
        if (!this.mutantrework$brain.usesOldAttack()) ci.cancel();
    }

    @Inject(method = "tickDeath", at = @At("HEAD"))
    private void mutantrework$fall(CallbackInfo ci) {
        if (this.mutantrework$brain != null && this.deathTime == 0) this.mutantrework$brain.loseArmor();
    }

    /** El cuerpo gira mas rapido durante los ataques nuevos, para golpear hacia donde mira. */
    @ModifyExpressionValue(method = "fixRotation", at = @At(value = "CONSTANT", args = "floatValue=0.1F"))
    private float mutantrework$turnFaster(float original) {
        return ZombieAnimations.isNew(this.animation) ? 0.35F : original;
    }

    /** El hacha y la armadura sobresalen de la caja del original. */
    @ModifyReturnValue(method = "getBoundingBoxForCulling", at = @At("RETURN"))
    private AABB mutantrework$growCulling(AABB original) {
        return original.inflate(2.5);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$save(CompoundTag tag, CallbackInfo ci) {
        tag.putByte("MutantReworkGear", (byte) this.mutantrework$gear());
        tag.putByte("MutantReworkLostGear", this.entityData.get(mutantrework$LOST));
        if (this.mutantrework$brain != null) this.mutantrework$brain.save(tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$load(CompoundTag tag, CallbackInfo ci) {
        this.mutantrework$setGear(tag.getByte("MutantReworkGear") & Gear.ALL);
        this.entityData.set(mutantrework$LOST, tag.getByte("MutantReworkLostGear"));
        if (this.mutantrework$brain != null) this.mutantrework$brain.load(tag);
    }

    @Override
    public int mutantrework$gear() {
        return this.entityData.get(mutantrework$GEAR);
    }

    @Override
    public void mutantrework$setGear(int worn) {
        this.entityData.set(mutantrework$GEAR, (byte) worn);
        ZombieBrain.applyArmor((MutantZombie) (Object) this, worn);
    }

    @Override
    public int mutantrework$shownGear() {
        return this.mutantrework$gear() & ~this.entityData.get(mutantrework$LOST);
    }

    @Override
    public void mutantrework$loseGear(Gear gear) {
        this.entityData.set(mutantrework$LOST, (byte) (this.entityData.get(mutantrework$LOST) | gear.mask()));
    }

    @Override
    public void mutantrework$restoreGear() {
        this.entityData.set(mutantrework$LOST, (byte) 0);
    }

    @Override
    public float mutantrework$shield() {
        return this.entityData.get(mutantrework$SHIELD) / 100.0F;
    }

    @Override
    public void mutantrework$setShield(float part) {
        this.entityData.set(mutantrework$SHIELD, (byte) (part <= 0.0F ? 0 : Math.max(1, Math.min(100, Math.round(part * 100.0F)))));
    }

    @Override
    public BlockState mutantrework$rockTop() {
        return this.entityData.get(mutantrework$ROCK_TOP);
    }

    @Override
    public BlockState mutantrework$rockBase() {
        return this.entityData.get(mutantrework$ROCK_BASE);
    }

    @Override
    public void mutantrework$setRock(BlockState top, BlockState base) {
        this.entityData.set(mutantrework$ROCK_TOP, top);
        this.entityData.set(mutantrework$ROCK_BASE, base);
    }

    @Override
    @Nullable
    public ZombieBrain mutantrework$brain() {
        return this.mutantrework$brain;
    }

    @Override
    public void mutantrework$raise(BlockPos ground, int delay) {
        this.resurrectionList.add(new ZombieResurrection(ground, delay));
    }

    @Override
    public int mutantrework$traits() {
        return this.entityData.get(mutantrework$TRAITS);
    }

    @Override
    public void mutantrework$syncTraits(int traits) {
        this.entityData.set(mutantrework$TRAITS, traits);
    }

    @Override
    public void mutantrework$applyStage() {
        if (this.mutantrework$brain == null) return;
        if (Stage.isStart(this) && this.mutantrework$old != null) this.mutantrework$old.restore();
        ZombieBrain.applyArmor((MutantZombie) (Object) this, this.mutantrework$gear());
    }
}
