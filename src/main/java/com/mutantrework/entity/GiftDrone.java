package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.coop.Boon;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.skeleton.Hover;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Dron del creeper que lleva una mejora a otro mutante. Si lo derriban antes de entregarla, se pierde. */
public class GiftDrone extends CreeperGadget {
    public static final int FLYING = 0;
    /** Da vueltas al receptor mientras lo escanea y le monta la pieza. */
    public static final int FITTING = 1;
    public static final int FIT_TICKS = 46;
    private static final double SPEED = 0.36;
    private static final int LIFE = 400;

    private static final EntityDataAccessor<Integer> FRIEND = SynchedEntityData.defineId(GiftDrone.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> GIFT = SynchedEntityData.defineId(GiftDrone.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> INDEX = SynchedEntityData.defineId(GiftDrone.class, EntityDataSerializers.BYTE);

    /** Que lleva. */
    public enum Gift {
        /** Esfera de energia: electrifica la proxima enderquinesis. */
        SPARK(null, null),
        CLOAK(Boon.CLOAK, Items.OBSERVER),
        BOOTS(Boon.BOOTS, Items.NETHERITE_BOOTS),
        CORE(Boon.CORE, Items.BEACON);

        private static final Gift[] ALL = values();

        @Nullable
        public final Boon boon;
        /** Objeto que se ve colgando del dron. */
        @Nullable
        public final Item item;

        Gift(@Nullable Boon boon, @Nullable Item item) {
            this.boon = boon;
            this.item = item;
        }

        public boolean isEnabled() {
            return switch (this) {
                case SPARK -> ReworkConfig.ELECTRIC_KINESIS.enabled().get();
                case CLOAK -> ReworkConfig.CLOAK_CHIP.get();
                case BOOTS -> ReworkConfig.THRUSTER_BOOTS.enabled().get();
                case CORE -> ReworkConfig.ENERGY_CORE.get();
            };
        }

        /** Si a ese mutante le sirve y todavia no lo tiene. */
        public boolean isWanted(@Nullable Entity entity) {
            if (this.boon != null) return this.boon.fits(entity) && !this.boon.in(entity);
            return entity instanceof MutantEnderman enderman && !ReworkedEnderman.of(enderman).mutantrework$has(ReworkedEnderman.CHARGED);
        }
    }

    public GiftDrone(EntityType<? extends GiftDrone> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** @param index el 0 lleva la pieza; los demas solo escanean */
    public GiftDrone(MutantCreeper owner, LivingEntity friend, Gift gift, Vec3 from, int index) {
        this(ModEntities.GIFT_DRONE.get(), owner.level());
        this.entityData.set(FRIEND, friend.getId());
        this.entityData.set(GIFT, (byte) gift.ordinal());
        this.entityData.set(INDEX, (byte) index);
        this.setup(owner, from);
        this.health = 8.0F;
        this.setDeltaMovement(0.0, 0.4, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FRIEND, -1);
        builder.define(GIFT, (byte) 0);
        builder.define(INDEX, (byte) 0);
    }

    @Nullable
    public LivingEntity friend() {
        return this.level().getEntity(this.entityData.get(FRIEND)) instanceof LivingEntity living ? living : null;
    }

    public Gift gift() {
        return Gift.ALL[Math.floorMod(this.entityData.get(GIFT), Gift.ALL.length)];
    }

    public boolean isCarrier() {
        return this.entityData.get(INDEX) == 0;
    }

    @Override
    protected boolean breakable() {
        return true;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        LivingEntity friend = this.friend();
        if (friend == null || !friend.isAlive() || this.tickCount > LIFE || !this.gift().isWanted(friend)) {
            this.fizzle(level);
            return;
        }
        double tall = friend.getBbHeight();
        double radius = friend.getBbWidth() * 0.5 + 1.5;
        double angle = this.tickCount * 0.14 + this.entityData.get(INDEX) * Mth.TWO_PI / 3.0;
        // Recorre al receptor de pies a cabeza y vuelve
        double height = this.state() == FITTING ? tall * (0.6 + 0.35 * Math.cos(this.stateTicks * 0.14)) : tall * 0.95;
        Vec3 goal = friend.position().add(Math.cos(angle) * radius, Hover.lift(friend) + height, Math.sin(angle) * radius);
        Vec3 way = goal.subtract(this.position());
        double distance = way.length();
        double speed = this.state() == FITTING ? SPEED * 2.0 : SPEED;
        Vec3 want = distance > 1.0E-4 ? way.scale(Math.min(speed, distance * 0.4) / distance) : Vec3.ZERO;
        this.setDeltaMovement(this.getDeltaMovement().lerp(want, 0.35));
        this.setPos(this.position().add(this.getDeltaMovement()));
        if (this.tickCount % 16 == 0) this.playSound(SoundEvents.BEE_LOOP, 0.6F, 1.7F);
        if (this.state() == FLYING) {
            if (distance < 1.6) {
                this.setState(FITTING);
                this.playSound(SoundEvents.BEACON_ACTIVATE, 1.2F, 1.8F);
            }
            return;
        }
        if (this.stateTicks % 9 == 0) this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 1.0F, 0.9F + this.stateTicks * 0.015F);
        if (this.stateTicks < FIT_TICKS) return;
        if (this.isCarrier()) this.deliver(level, friend);
        else this.fizzle(level);
    }

    private void deliver(ServerLevel level, LivingEntity friend) {
        Gift gift = this.gift();
        this.discard();
        if (gift.boon != null) gift.boon.give(friend);
        else if (friend instanceof MutantEnderman enderman) ReworkedEnderman.of(enderman).mutantrework$set(ReworkedEnderman.CHARGED, true);
        Vec3 center = friend.getBoundingBox().getCenter();
        Vfx.send(level, VfxType.SHELL, center, friend.getBbHeight() * 0.6F, Vfx.CREEPER_CHARGED, 10);
        Vfx.send(level, VfxType.ELECTRIC, friend.position(), Vec3.ZERO, 1.2F, Vfx.CREEPER_CHARGED, 16, friend);
        friend.playSound(SoundEvents.SMITHING_TABLE_USE, 2.5F, 0.7F);
        friend.playSound(SoundEvents.BEACON_POWER_SELECT, 2.5F, 1.3F);
    }

    @Override
    protected void broken(ServerLevel level) {
        Vfx.send(level, VfxType.FORGE, this.position(), 1.0F, Vfx.LAVA, 1);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.6F);
        this.fizzle(level);
    }
}
