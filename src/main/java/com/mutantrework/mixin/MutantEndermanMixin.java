package com.mutantrework.mixin;

import com.mutantrework.coop.Hunt;
import com.mutantrework.stage.Staged;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.OldGoals;
import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.EndermanAttackGoal;
import com.mutantrework.enderman.EndermanBrain;
import com.mutantrework.enderman.EndermanChaseGoal;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.enderman.EndermanDeath;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fuzs.mutantmonsters.init.ModRegistry;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.MutantMeleeAttackGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ataques, senuelos y muerte nuevos del Enderman mutante. La logica esta en el paquete enderman. */
@Mixin(MutantEnderman.class)
abstract class MutantEndermanMixin extends Monster implements ReworkedEnderman, Staged {
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$TRAITS =
            SynchedEntityData.defineId(MutantEnderman.class, EntityDataSerializers.INT);
    /** Numero de orden y accion: repetir la misma accion tambien se nota. */
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$ACTION =
            SynchedEntityData.defineId(MutantEnderman.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$FLAGS =
            SynchedEntityData.defineId(MutantEnderman.class, EntityDataSerializers.INT);

    @Shadow
    private EntityAnimation animation;
    @Shadow
    private DamageSource deathCause;
    @Shadow
    @Nullable
    private ResourceKey<LootTable> lootTableOverride;

    // Sin inicializador: se asigna en registerGoals, que corre antes que los inicializadores
    @Unique
    @Nullable
    private EndermanBrain mutantrework$brain;
    @Unique
    @Nullable
    private Hunt mutantrework$hunt;
    @Unique
    @Nullable
    private OldGoals mutantrework$old;
    @Unique
    private int mutantrework$actionTick;
    @Unique
    private int mutantrework$actionSeen;
    /** Hora del mundo en que empezo la accion. Solo en el cliente. */
    @Unique
    private long mutantrework$actionStart;

    private MutantEndermanMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void mutantrework$replaceAttacks(CallbackInfo ci) {
        if (!ReworkConfig.ENDERMAN_REWORK.get()) return;
        MutantEnderman self = (MutantEnderman) (Object) this;
        this.mutantrework$brain = new EndermanBrain(self);
        this.mutantrework$set(ACTIVE, true);
        this.mutantrework$old = new OldGoals(this.goalSelector, MutantEndermanMixin::mutantrework$isOldAttack);
        this.goalSelector.addGoal(1, new EndermanAttackGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(2, new EndermanChaseGoal(self));
    }

    /** Sus ataques son clases internas. El teletransporte se conserva. */
    @Unique
    private static boolean mutantrework$isOldAttack(Goal goal) {
        return goal instanceof MutantMeleeAttackGoal
                || goal.getClass().getEnclosingClass() == MutantEnderman.class && !goal.getClass().getSimpleName().equals("TeleportGoal");
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void mutantrework$defineData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(mutantrework$TRAITS, Stage.NETHER.ordinal());
        builder.define(mutantrework$ACTION, 0);
        builder.define(mutantrework$FLAGS, 0);
    }

    // El original no sobrescribe tick: se anade entero
    @Override
    public void tick() {
        this.mutantrework$actionTick++;
        int action = this.entityData.get(mutantrework$ACTION);
        if (action != this.mutantrework$actionSeen) {
            this.mutantrework$actionSeen = action;
            this.mutantrework$actionTick = 0;
        }
        // La mirada original solo lo paraliza: la aparicion ya hace ese papel
        if (this.animation == MutantEnderman.STARE_ANIMATION && this.mutantrework$has(ACTIVE)) this.animation = EntityAnimation.NONE;
        super.tick();
        // Tambien en la primera etapa, donde no tiene cerebro
        if (ReworkConfig.ENDERMAN_REWORK.get() && this.tickCount % 10 == 0 && this.isAlive() && !this.level().isClientSide()) {
            if (this.mutantrework$hunt == null) this.mutantrework$hunt = new Hunt(this, 96.0);
            this.mutantrework$hunt.update();
        }
        if (this.mutantrework$brain != null && this.isAlive() && !this.level().isClientSide()) this.mutantrework$brain.think();
    }

    @Inject(method = "onSyncedDataUpdated", at = @At("TAIL"))
    private void mutantrework$onSynced(EntityDataAccessor<?> key, CallbackInfo ci) {
        if (mutantrework$ACTION.equals(key) && this.level().isClientSide()) this.mutantrework$actionStart = this.level().getGameTime();
    }

    @Inject(method = "updateBlockFrenzy", at = @At("HEAD"), cancellable = true)
    private void mutantrework$noBlockFrenzy(CallbackInfo ci) {
        if (this.mutantrework$brain != null) ci.cancel();
    }

    /** Parado junto a su objetivo no cuenta como atascado. */
    @ModifyExpressionValue(method = "updateTeleport",
            at = @At(value = "INVOKE", target = "Lfuzs/mutantmonsters/world/entity/mutant/MutantEnderman;isPathFinding()Z"))
    private boolean mutantrework$notStuck(boolean original) {
        LivingEntity target = this.getTarget();
        return original || this.mutantrework$brain != null && target != null && this.distanceToSqr(target) < 144.0;
    }

    @Inject(method = "teleportToPosition", at = @At("HEAD"), cancellable = true)
    private void mutantrework$stay(double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (this.mutantrework$brain != null && this.mutantrework$action() != EndermanAction.NONE) cir.setReturnValue(false);
    }

    @Inject(method = "teleportToPosition", at = @At("RETURN"))
    private void mutantrework$cut(double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (this.mutantrework$brain == null || !cir.getReturnValueZ() || !(this.level() instanceof ServerLevel level)) return;
        Vfx.send(level, VfxType.CUT, this.position(), this.getBbHeight(), Vfx.ENDERMAN, 6);
        BlockPos goal = ((MutantEnderman) (Object) this).getTeleportPosition().orElse(null);
        if (goal != null) Vfx.send(level, VfxType.CUT, goal.getBottomCenter(), this.getBbHeight(), Vfx.ENDERMAN, 6);
    }

    @Inject(method = "teleportAttack", at = @At("HEAD"), cancellable = true)
    private static void mutantrework$teleportBurst(LivingEntity attacker, CallbackInfo ci) {
        if (!(attacker instanceof MutantEnderman mob) || ReworkedEnderman.of(mob).mutantrework$brain() == null) return;
        EndermanCombat.teleportBurst(mob);
        ci.cancel();
    }

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void mutantrework$noOldAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (this.mutantrework$brain != null) cir.setReturnValue(true);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void mutantrework$onDie(DamageSource source, CallbackInfo ci) {
        if (this.mutantrework$brain == null || this.level().isClientSide()) return;
        this.mutantrework$setAction(EndermanAction.NONE);
        this.entityData.set(mutantrework$FLAGS, ACTIVE);
    }

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void mutantrework$death(CallbackInfo ci) {
        if (!this.mutantrework$has(ACTIVE)) return;
        ci.cancel();
        this.setDeltaMovement(0.0, Math.min(this.getDeltaMovement().y, 0.0), 0.0);
        if (!(this.level() instanceof ServerLevel level)) return;
        EndermanDeath.tick(level, (MutantEnderman) (Object) this);
        DamageSource cause = this.deathCause != null ? this.deathCause : level.damageSources().generic();
        // El botin es el del original, repartido igual
        if (this.deathTime >= EndermanDeath.BREAK && this.deathTime < 150 && this.deathTime % 6 == 0
                && level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            this.lootTableOverride = ModRegistry.MUTANT_ENDERMAN_CONTINUOUS_LOOT_TABLE;
            this.dropFromLootTable(cause, this.lastHurtByPlayerTime > 0);
        }
        if (this.deathTime >= EndermanDeath.TICKS) {
            super.dropAllDeathLoot(level, cause);
            this.discard();
        }
    }

    @Override
    public boolean mutantrework$has(int flag) {
        return (this.entityData.get(mutantrework$FLAGS) & flag) != 0;
    }

    @Override
    public void mutantrework$set(int flag, boolean on) {
        int flags = this.entityData.get(mutantrework$FLAGS);
        this.entityData.set(mutantrework$FLAGS, on ? flags | flag : flags & ~flag);
    }

    @Override
    public EndermanAction mutantrework$action() {
        return EndermanAction.byId(this.entityData.get(mutantrework$ACTION) & 255);
    }

    @Override
    public void mutantrework$setAction(EndermanAction action) {
        int serial = (this.entityData.get(mutantrework$ACTION) >> 8) + 1 & 0xFFFF;
        this.mutantrework$actionSeen = serial << 8 | action.ordinal();
        this.mutantrework$actionTick = 0;
        this.entityData.set(mutantrework$ACTION, this.mutantrework$actionSeen);
    }

    /** EntityCulling no actualiza en el cliente lo que no se ve: si se desfasa manda la hora del mundo. */
    @Override
    public int mutantrework$actionTick() {
        if (!this.level().isClientSide()) return this.mutantrework$actionTick;
        int real = (int) Math.max(0L, Math.min(this.level().getGameTime() - this.mutantrework$actionStart, 1000000L));
        if (Math.abs(real - this.mutantrework$actionTick) > 3) this.mutantrework$actionTick = real;
        return this.mutantrework$actionTick;
    }

    @Override
    public int mutantrework$arm() {
        return this.entityData.get(mutantrework$ACTION) >> 8 & 1;
    }

    @Override
    @Nullable
    public EndermanBrain mutantrework$brain() {
        return this.mutantrework$brain;
    }

    @Override
    public int mutantrework$traits() {
        return this.entityData.get(mutantrework$TRAITS);
    }

    @Override
    public void mutantrework$syncTraits(int traits) {
        this.entityData.set(mutantrework$TRAITS, traits);
    }

    /** Al principio es exactamente el del original. */
    @Override
    public void mutantrework$applyStage() {
        if (this.mutantrework$brain == null || !Stage.isStart(this) || this.mutantrework$old == null) return;
        this.mutantrework$brain = null;
        this.mutantrework$set(ACTIVE, false);
        this.goalSelector.removeAllGoals(goal -> goal instanceof EndermanAttackGoal || goal instanceof EndermanChaseGoal);
        this.mutantrework$old.restore();
    }
}
