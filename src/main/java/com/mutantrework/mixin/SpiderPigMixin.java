package com.mutantrework.mixin;

import com.mutantrework.MutantsConfig;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.pig.PigAction;
import com.mutantrework.pig.PigBrain;
import com.mutantrework.pig.PigCrawler;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.pig.RiderRole;
import com.mutantrework.pig.StayGoal;
import com.mutantrework.pig.SurfacePayload;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Cazador con jinete, paredes y techos, y sitio para dos. La logica esta en el paquete pig. */
@Mixin(SpiderPig.class)
abstract class SpiderPigMixin extends TamableAnimal implements ReworkedPig {
    /** Numero de orden y accion: repetir la misma accion tambien se nota. */
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$ACTION =
            SynchedEntityData.defineId(SpiderPig.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$FLAGS =
            SynchedEntityData.defineId(SpiderPig.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Byte> mutantrework$ROLE =
            SynchedEntityData.defineId(SpiderPig.class, EntityDataSerializers.BYTE);
    @Unique
    private static final EntityDataAccessor<Direction> mutantrework$SURFACE =
            SynchedEntityData.defineId(SpiderPig.class, EntityDataSerializers.DIRECTION);

    @Shadow
    private float chargePower;

    @Unique
    private int mutantrework$actionTick;
    @Unique
    private int mutantrework$actionSeen;
    /** Hora del mundo en que empezo la accion. Solo en el cliente. */
    @Unique
    private long mutantrework$actionStart;
    @Unique
    private Vec3 mutantrework$wish = Vec3.ZERO;
    @Unique
    @Nullable
    private Vec3 mutantrework$held;
    @Unique
    private int mutantrework$heldKeys;
    @Unique
    @Nullable
    private Vec3 mutantrework$viewUp;
    @Unique
    @Nullable
    private UUID mutantrework$pack;
    @Unique
    @Nullable
    private PigBrain mutantrework$brain;

    private SpiderPigMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Shadow
    public abstract boolean isSaddled();

    @Shadow
    private void setSaddled(boolean saddled) {
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void mutantrework$defineData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(mutantrework$ACTION, 0);
        builder.define(mutantrework$FLAGS, 0);
        builder.define(mutantrework$ROLE, (byte) 0);
        builder.define(mutantrework$SURFACE, Direction.DOWN);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void mutantrework$addGoals(CallbackInfo ci) {
        this.goalSelector.addGoal(0, new StayGoal((SpiderPig) (Object) this));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$save(CompoundTag tag, CallbackInfo ci) {
        if (this.mutantrework$pack != null) tag.putUUID("mutantrework:pack", this.mutantrework$pack);
        tag.putByte("mutantrework:surface", (byte) this.mutantrework$surface().get3DDataValue());
        if (this.mutantrework$role() == RiderRole.NONE) return;
        tag.putByte("mutantrework:role", (byte) this.mutantrework$role().ordinal());
        tag.putInt("mutantrework:flags", this.entityData.get(mutantrework$FLAGS));
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$load(CompoundTag tag, CallbackInfo ci) {
        if (tag.hasUUID("mutantrework:pack")) this.mutantrework$pack = tag.getUUID("mutantrework:pack");
        this.entityData.set(mutantrework$SURFACE, Direction.from3DDataValue(tag.getByte("mutantrework:surface")));
        if (!tag.contains("mutantrework:role")) return;
        this.entityData.set(mutantrework$ROLE, tag.getByte("mutantrework:role"));
        this.entityData.set(mutantrework$FLAGS, tag.getInt("mutantrework:flags"));
        if (!this.mutantrework$has(ReworkedPig.WEAK)) this.mutantrework$hunterGoals();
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
        if (this.level().isClientSide() || !this.isAlive() || this.isNoAi()) return;
        PigBrain brain = this.mutantrework$brain();
        if (brain != null) brain.think();
    }

    // El original no sobrescribe onSyncedDataUpdated: se anade entero
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (mutantrework$ACTION.equals(key) && this.level().isClientSide()) this.mutantrework$actionStart = this.level().getGameTime();
    }

    // --- Movimiento ---

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void mutantrework$crawl(Vec3 travelVector, CallbackInfo ci) {
        SpiderPig self = (SpiderPig) (Object) this;
        if (!this.mutantrework$canClimb() || !this.isAlive()) {
            if (!this.level().isClientSide()) PigCrawler.drop(self);
            return;
        }
        boolean onWall = this.mutantrework$surface() != Direction.DOWN;
        if (!this.isControlledByLocalInstance()) {
            if (!onWall) return;
            this.calculateEntityAnimation(true);
            this.setDeltaMovement(Vec3.ZERO);
            ci.cancel();
            return;
        }
        Vec3 wish;
        if (PigCrawler.isDriven(self) && this.getControllingPassenger() instanceof Player rider) {
            // El salto cargado lo suelta de la pared
            if (onWall && this.chargePower > 0.0F) {
                Direction wall = this.mutantrework$surface();
                PigCrawler.drop(self);
                Vec3 away = ReworkConfig.PIG_JUMP.get() > 0.0 ? PigCrawler.up(wall).scale(0.6) : Vec3.ZERO;
                this.setDeltaMovement((this.mutantrework$viewUp != null ? rider.getLookAngle() : PigCrawler.leap(rider, wall)).scale(1.2).add(away).scale(this.chargePower));
                this.chargePower = 0.0F;
                return;
            }
            wish = PigCrawler.wish(self, rider);
        } else {
            wish = this.mutantrework$wish;
        }
        if (PigCrawler.crawl(self, wish)) ci.cancel();
    }

    /** Recien llegado de una pared, sigue el rumbo que traia. */
    @ModifyExpressionValue(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"))
    private float mutantrework$landingYaw(float original) {
        return this.getControllingPassenger() instanceof Player rider ? PigCrawler.groundYaw((SpiderPig) (Object) this, rider, original) : original;
    }

    // El original no sobrescribe maxUpStep: se anade entero. Algo mas de un bloque, por si sale de tierra arada o de un camino
    @Override
    public float maxUpStep() {
        return this.mutantrework$canClimb() && PigCrawler.isDriven((SpiderPig) (Object) this) ? Math.max(super.maxUpStep(), PigCrawler.STEP) : super.maxUpStep();
    }

    /** El original sube siempre lo mismo, menos de un bloque. */
    @ModifyExpressionValue(method = "travel", at = @At(value = "CONSTANT", args = "doubleValue=0.3"))
    private double mutantrework$jumpHigher(double original) {
        double height = ReworkConfig.PIG_JUMP.get() * this.chargePower;
        return height <= 0.0 ? original : Math.max(original, PigCrawler.jumpSpeed((SpiderPig) (Object) this, height));
    }

    // El original no sobrescribe causeFallDamage: se anade entero. Su propio salto no le hace dano, ni a quien lleva
    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        float free = this.isTame() && this.isVehicle() ? ReworkConfig.PIG_JUMP.get().floatValue() : 0.0F;
        return super.causeFallDamage(Math.max(0.0F, fallDistance - free), multiplier, source);
    }

    // El original no sobrescribe isNoGravity: se anade entero
    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || this.mutantrework$has(ReworkedPig.HANGING) || this.mutantrework$surface() != Direction.DOWN;
    }

    // --- Pasajeros ---

    @ModifyReturnValue(method = "getControllingPassenger", at = @At("RETURN"))
    @Nullable
    private LivingEntity mutantrework$hunterDoesNotDrive(@Nullable LivingEntity original) {
        return original instanceof PigHunter ? null : original;
    }

    @ModifyReturnValue(method = "isImmobile", at = @At("RETURN"))
    private boolean mutantrework$moveWithHunter(boolean original) {
        // Seguir a sus padres no lo frena StayGoal. En el agua si se mueve, para flotar
        if (this.isBaby() && this.isInSittingPose() && !this.isInWater()) return true;
        return this.mutantrework$hunter() != null ? this.isDeadOrDying() : original;
    }

    /** Deja subir al segundo jugador. */
    @ModifyExpressionValue(method = "mobInteract",
            at = @At(value = "INVOKE", target = "Lfuzs/mutantmonsters/world/entity/mutant/SpiderPig;isVehicle()Z"))
    private boolean mutantrework$roomForTwo(boolean original) {
        return original && !this.canAddPassenger(this);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        if (this.getPassengers().isEmpty()) return true;
        return this.isTame() && this.isSaddled() && this.getPassengers().size() < 2 && this.getFirstPassenger() instanceof Player;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        if (!this.mutantrework$canClimb()) return super.getPassengerAttachmentPoint(passenger, dimensions, scale);
        SpiderPig self = (SpiderPig) (Object) this;
        Vec3 seat = PigCrawler.seat(self, PigCrawler.front(self, passenger));
        Direction surface = this.mutantrework$surface();
        if (surface == Direction.DOWN) return seat;
        // Su caja no gira: se centra donde queda el cuerpo inclinado
        double half = passenger.getBbHeight() * 0.5;
        return seat.add(PigCrawler.up(surface).scale(half - 0.6)).add(passenger.getVehicleAttachmentPoint(this)).subtract(0.0, half, 0.0);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void mutantrework$onDie(DamageSource source, CallbackInfo ci) {
        if (this.level().isClientSide()) return;
        PigCrawler.drop((SpiderPig) (Object) this);
        PigHunter hunter = this.mutantrework$hunter();
        if (hunter != null) hunter.dieWithPig(source);
        if (this.mutantrework$brain() != null) this.mutantrework$brain().died();
    }

    // --- Estado ---

    @Override
    public RiderRole mutantrework$role() {
        return RiderRole.byId(this.entityData.get(mutantrework$ROLE));
    }

    @Override
    public void mutantrework$setRole(RiderRole role) {
        this.entityData.set(mutantrework$ROLE, (byte) role.ordinal());
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health == null || role == RiderRole.NONE) return;
        health.setBaseValue(Math.min(1024.0, ReworkConfig.PIG_HEALTH.get() * MutantsConfig.HUNTERS.healthShare()));
        this.setHealth(this.getMaxHealth());
        if (!this.level().isClientSide()) this.mutantrework$hunterGoals();
    }

    /** Sus ataques van en PigBrain: de los originales solo queda flotar. */
    @Unique
    private void mutantrework$hunterGoals() {
        this.goalSelector.removeAllGoals(goal -> true);
        this.targetSelector.removeAllGoals(goal -> true);
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    public void mutantrework$release() {
        this.goalSelector.removeAllGoals(goal -> true);
        this.targetSelector.removeAllGoals(goal -> true);
        this.registerGoals();
        this.setTarget(null);
        this.setSaddled(false);
        this.setPersistenceRequired();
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
    public Direction mutantrework$surface() {
        return this.entityData.get(mutantrework$SURFACE);
    }

    @Override
    public void mutantrework$setSurface(Direction surface) {
        if (surface == this.mutantrework$surface()) return;
        this.entityData.set(mutantrework$SURFACE, surface);
        // Solo llega aqui en el cliente quien lo conduce
        if (this.level().isClientSide()) PacketDistributor.sendToServer(new SurfacePayload(surface));
    }

    @Override
    public boolean mutantrework$canClimb() {
        return ReworkConfig.PIG_REWORK.get() && ReworkConfig.PIG_CLIMB.get() && !this.isBaby()
                && (this.isTame() || this.mutantrework$role() != RiderRole.NONE);
    }

    @Override
    public PigAction mutantrework$action() {
        return PigAction.byId(this.entityData.get(mutantrework$ACTION) & 255);
    }

    @Override
    public void mutantrework$setAction(PigAction action) {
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
    public void mutantrework$setWish(Vec3 wish) {
        this.mutantrework$wish = wish;
    }

    @Override
    @Nullable
    public PigHunter mutantrework$hunter() {
        return this.getFirstPassenger() instanceof PigHunter hunter ? hunter : null;
    }

    @Override
    @Nullable
    public Vec3 mutantrework$held() {
        return this.mutantrework$held;
    }

    @Override
    public void mutantrework$setHeld(@Nullable Vec3 way, int keys) {
        this.mutantrework$held = way;
        this.mutantrework$heldKeys = keys;
    }

    @Override
    public int mutantrework$heldKeys() {
        return this.mutantrework$heldKeys;
    }

    @Override
    @Nullable
    public Vec3 mutantrework$viewUp() {
        return this.mutantrework$viewUp;
    }

    @Override
    public void mutantrework$setViewUp(@Nullable Vec3 up) {
        this.mutantrework$viewUp = up;
    }

    @Override
    @Nullable
    public UUID mutantrework$pack() {
        return this.mutantrework$pack;
    }

    @Override
    public void mutantrework$setPack(@Nullable UUID pack) {
        this.mutantrework$pack = pack;
    }

    @Override
    @Nullable
    public PigBrain mutantrework$brain() {
        if (this.mutantrework$brain == null && !this.level().isClientSide() && ReworkConfig.PIG_REWORK.get()
                && (this.mutantrework$pack != null || this.mutantrework$role() != RiderRole.NONE)) {
            this.mutantrework$brain = new PigBrain((SpiderPig) (Object) this);
        }
        return this.mutantrework$brain;
    }
}
