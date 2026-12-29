package com.mutantrework.mixin;

import com.mutantrework.ReworkConfig;
import com.mutantrework.golem.GolemAction;
import com.mutantrework.golem.GolemBrain;
import com.mutantrework.golem.GolemCare;
import com.mutantrework.golem.GolemGoals;
import com.mutantrework.golem.GolemOrder;
import com.mutantrework.golem.ReworkedGolem;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MutantSnowGolem.class)
abstract class MutantSnowGolemMixin extends AbstractGolem implements ReworkedGolem {
    /** Numero de orden y accion: repetir la misma accion tambien se nota. */
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$ACTION =
            SynchedEntityData.defineId(MutantSnowGolem.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$STATE =
            SynchedEntityData.defineId(MutantSnowGolem.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$DOWNED =
            SynchedEntityData.defineId(MutantSnowGolem.class, EntityDataSerializers.INT);

    @Unique
    private int mutantrework$actionTick;
    @Unique
    private int mutantrework$actionSeen;
    /** Hora del mundo en que empezo la accion. Solo en el cliente. */
    @Unique
    private long mutantrework$actionStart;
    @Unique
    @Nullable
    private GolemBrain mutantrework$brain;

    private MutantSnowGolemMixin(EntityType<? extends AbstractGolem> type, Level level) {
        super(type, level);
    }

    @Shadow
    private boolean isSnowingAt(BlockPos position) {
        return false;
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void mutantrework$defineData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(mutantrework$ACTION, 0);
        builder.define(mutantrework$STATE, 0);
        builder.define(mutantrework$DOWNED, 0);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$save(CompoundTag tag, CallbackInfo ci) {
        if (!this.level().isClientSide()) this.mutantrework$brain().save(tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$load(CompoundTag tag, CallbackInfo ci) {
        if (!this.level().isClientSide()) this.mutantrework$brain().load(tag);
    }

    // --- IA ---

    /** Fuera huir de la lluvia, los dos de lanzar y huir del dano, que son las prioridades 1 a 4 del original. */
    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void mutantrework$goals(CallbackInfo ci) {
        if (!ReworkedGolem.enabled()) return;
        MutantSnowGolem self = (MutantSnowGolem) (Object) this;
        this.goalSelector.getAvailableGoals().removeIf(goal -> goal.getPriority() >= 1 && goal.getPriority() <= 4);
        this.goalSelector.addGoal(1, new GolemGoals.Fight(self));
        this.goalSelector.addGoal(2, new GolemGoals.Stay(self));
        this.goalSelector.addGoal(3, new GolemGoals.Follow(self));
    }

    /** El original lo ata al dueno: solo si tiene que seguirle. */
    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void mutantrework$loose(CallbackInfo ci) {
        if (ReworkedGolem.enabled() && this.mutantrework$order() != GolemOrder.FOLLOW) ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mutantrework$tick(CallbackInfo ci) {
        this.mutantrework$actionTick++;
        int action = this.entityData.get(mutantrework$ACTION);
        if (action != this.mutantrework$actionSeen) {
            this.mutantrework$actionSeen = action;
            this.mutantrework$actionTick = 0;
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void mutantrework$think(CallbackInfo ci) {
        if (!this.level().isClientSide() && this.isAlive() && ReworkedGolem.enabled()) this.mutantrework$brain().think();
    }

    // El original no sobrescribe onSyncedDataUpdated ni isImmobile: se anaden enteros
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (mutantrework$ACTION.equals(key) && this.level().isClientSide()) this.mutantrework$actionStart = this.level().getGameTime();
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.mutantrework$downed() > 0;
    }

    // --- Calor, lluvia y nieve ---

    /** El primero es el del dano por calor; el segundo impide poner hielo en el Nether y se queda. */
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/DimensionType;ultraWarm()Z", ordinal = 0))
    private boolean mutantrework$heatproof(boolean original) {
        return original && !ReworkedGolem.enabled();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Holder;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean mutantrework$warmBiome(boolean original) {
        return original && !ReworkedGolem.enabled();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;canSurvive(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean mutantrework$noSnowTrail(boolean original) {
        return original && !ReworkedGolem.enabled();
    }

    @ModifyReturnValue(method = "isSensitiveToWater", at = @At("RETURN"))
    private boolean mutantrework$rainproof(boolean original) {
        return original && !ReworkedGolem.enabled();
    }

    @Override
    public boolean mutantrework$snowedOn() {
        return this.isSnowingAt(this.blockPosition());
    }

    // --- Jugador y muerte ---

    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void mutantrework$interact(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        // Tambien al dejarlo pasar: con el original cualquier objeto le quitaria el dueno
        if (ReworkedGolem.enabled()) cir.setReturnValue(GolemCare.interact((MutantSnowGolem) (Object) this, player, hand));
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void mutantrework$fall(DamageSource source, CallbackInfo ci) {
        if (GolemCare.fall((MutantSnowGolem) (Object) this, source)) ci.cancel();
    }

    // --- Estado ---

    @Override
    public int mutantrework$state() {
        return this.entityData.get(mutantrework$STATE);
    }

    @Override
    public void mutantrework$setState(int state) {
        this.entityData.set(mutantrework$STATE, state);
    }

    @Override
    public int mutantrework$downed() {
        return this.entityData.get(mutantrework$DOWNED);
    }

    @Override
    public void mutantrework$setDowned(int seconds) {
        this.entityData.set(mutantrework$DOWNED, seconds);
    }

    @Override
    public GolemAction mutantrework$action() {
        return GolemAction.byId(this.entityData.get(mutantrework$ACTION) & 255);
    }

    @Override
    public void mutantrework$setAction(GolemAction action) {
        int serial = (this.entityData.get(mutantrework$ACTION) >> 8) + 1 & 0xFFFF;
        this.mutantrework$actionSeen = serial << 8 | action.ordinal();
        this.mutantrework$actionTick = 0;
        this.entityData.set(mutantrework$ACTION, this.mutantrework$actionSeen);
    }

    /** EntityCulling no actualiza en el cliente lo que no se ve: si se desfasa manda la hora del mundo. */
    @Override
    public int mutantrework$actionTick() {
        if (!this.level().isClientSide()) return this.mutantrework$actionTick;
        int real = Mth.clamp((int) (this.level().getGameTime() - this.mutantrework$actionStart), 0, 1000000);
        if (Math.abs(real - this.mutantrework$actionTick) > 3) this.mutantrework$actionTick = real;
        return this.mutantrework$actionTick;
    }

    @Override
    public GolemBrain mutantrework$brain() {
        if (this.mutantrework$brain == null) this.mutantrework$brain = new GolemBrain((MutantSnowGolem) (Object) this);
        return this.mutantrework$brain;
    }
}
