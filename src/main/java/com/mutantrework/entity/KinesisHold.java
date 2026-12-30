package com.mutantrework.entity;

import com.mutantrework.zombie.ZombieCombat;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Enderquinesis: sujeta a la victima en el aire con anillos que se agrietan a cada pulsacion. */
public class KinesisHold extends EndermanGadget implements Struggle {
    private static final double LIFT = 0.35;
    private static final int MOB_TICKS = 40;
    private static final ResourceLocation MODIFIER = MutantRework.id("kinesis");
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(KinesisHold.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PRESSES = SynchedEntityData.defineId(KinesisHold.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED = SynchedEntityData.defineId(KinesisHold.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(KinesisHold.class, EntityDataSerializers.INT);

    @Nullable
    private LivingEntity held;
    private Vec3 pin = Vec3.ZERO;
    private int lastKey = -1;
    private int lastPress;
    /** Con la esfera del creeper: da descargas. */
    private boolean electric;

    public KinesisHold(EntityType<? extends KinesisHold> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public KinesisHold(MutantEnderman owner, LivingEntity victim) {
        this(ModEntities.KINESIS_HOLD.get(), owner.level());
        victim.stopRiding();
        this.held = victim;
        this.pin = victim.position().add(0.0, LIFT, 0.0);
        if (!victim.level().noCollision(victim, victim.getBoundingBox().move(0.0, LIFT, 0.0))) this.pin = victim.position();
        this.entityData.set(VICTIM, victim.getId());
        this.entityData.set(NEEDED, ReworkConfig.ENDERMAN_KINESIS_PRESSES.get());
        this.entityData.set(DURATION, victim instanceof Player ? ReworkConfig.ENDERMAN_KINESIS_TICKS.get() : MOB_TICKS);
        this.setup(owner, this.pin);
        Grip.set(victim, MODIFIER, true);
        ReworkedEnderman state = ReworkedEnderman.of(owner);
        this.electric = state.mutantrework$has(ReworkedEnderman.CHARGED);
        state.mutantrework$set(ReworkedEnderman.CHARGED, false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VICTIM, -1);
        builder.define(PRESSES, 0);
        builder.define(NEEDED, 12);
        builder.define(DURATION, 80);
    }

    @Nullable
    public Entity victim() {
        return this.level().getEntity(this.entityData.get(VICTIM));
    }

    @Override
    public boolean holds(Entity entity) {
        return this.entityData.get(VICTIM) == entity.getId();
    }

    @Override
    public float progress() {
        return (float) this.entityData.get(PRESSES) / this.entityData.get(NEEDED);
    }

    @Override
    public float timeLeft(float partialTick) {
        return Math.max(0.0F, 1.0F - (this.tickCount + partialTick) / this.entityData.get(DURATION));
    }

    @Override
    public int color() {
        return Vfx.ENDERMAN;
    }

    @Override
    public void struggle(int key) {
        if (key == this.lastKey || this.tickCount == this.lastPress) return;
        this.lastKey = key;
        this.lastPress = this.tickCount;
        int presses = this.entityData.get(PRESSES) + 1;
        this.entityData.set(PRESSES, presses);
        this.playSound(SoundEvents.AMETHYST_CLUSTER_HIT, 1.5F, 0.6F + 0.8F * this.progress());
        if (presses >= this.entityData.get(NEEDED)) this.discard();
    }

    @Override
    protected void serverTick(ServerLevel level, MutantEnderman mob) {
        LivingEntity held = this.held;
        if (held == null || held.isRemoved() || held.level() != level || !EndermanCombat.canHarm(mob, held)
                || this.tickCount > this.entityData.get(DURATION) || held.distanceToSqr(this.pin) > 16.0) {
            this.discard();
            return;
        }
        Grip.pin(held, this.pin);
        if (this.electric && this.tickCount % 12 == 6) this.shock(level, mob, held);
        if (this.tickCount % 12 == 1) this.playSound(SoundEvents.BEACON_AMBIENT, 1.0F, 1.6F);
    }

    private void shock(ServerLevel level, MutantEnderman mob, LivingEntity held) {
        Vec3 hand = mob.position().add(ZombieCombat.flat(mob.position(), held.position(), mob).scale(1.6)).add(0.0, 2.6, 0.0);
        Vfx.send(level, VfxType.ARC, hand, held.getBoundingBox().getCenter().subtract(hand), 0.35F, Vfx.CREEPER_CHARGED, 7, null);
        Vfx.send(level, VfxType.ELECTRIC, held.position(), Vec3.ZERO, 1.0F, Vfx.CREEPER_CHARGED, 10, held);
        EndermanCombat.hit(mob, held, ReworkConfig.ELECTRIC_KINESIS.damage(1.0), Vec3.ZERO);
        this.playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 1.9F);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.held != null && !this.isRemoved()) {
            Grip.set(this.held, MODIFIER, false);
            if (this.level() instanceof ServerLevel level) {
                Vfx.send(level, VfxType.KINESIS_FREE, this.held.getBoundingBox().getCenter(), 1.0F, Vfx.VOID, 12);
                this.playSound(SoundEvents.GLASS_BREAK, 1.5F, 1.2F);
            }
        }
        super.remove(reason);
    }
}
