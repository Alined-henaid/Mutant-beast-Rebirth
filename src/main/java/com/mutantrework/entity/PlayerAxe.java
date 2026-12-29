package com.mutantrework.entity;

import com.mutantrework.golem.GolemItems;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Hacha del zombie lanzada por un jugador. Se clava hasta que la recojan; con Lealtad vuelve sola. */
public class PlayerAxe extends AbstractArrow implements Trailed {
    private static final EntityDataAccessor<Byte> LOYALTY = SynchedEntityData.defineId(PlayerAxe.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> FOIL = SynchedEntityData.defineId(PlayerAxe.class, EntityDataSerializers.BOOLEAN);
    private static final float DAMAGE = 12.0F;

    private boolean spent;
    private int returnTicks;

    public PlayerAxe(EntityType<? extends PlayerAxe> type, Level level) {
        super(type, level);
    }

    public PlayerAxe(LivingEntity owner, ItemStack stack) {
        super(ModEntities.PLAYER_AXE.get(), owner, owner.level(), stack, null);
        this.entityData.set(LOYALTY, this.loyalty(stack));
        this.entityData.set(FOIL, stack.hasFoil());
    }

    private byte loyalty(ItemStack stack) {
        return this.level() instanceof ServerLevel level
                ? (byte) Mth.clamp(EnchantmentHelper.getTridentReturnToOwnerAcceleration(level, stack, this), 0, 127) : 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOYALTY, (byte) 0);
        builder.define(FOIL, false);
    }

    public boolean isFoil() {
        return this.entityData.get(FOIL);
    }

    /** Clavada: deja de girar. */
    public boolean isStuck() {
        return this.inGround;
    }

    @Override
    public void tick() {
        if (this.inGroundTime > 4) this.spent = true;
        int loyalty = this.entityData.get(LOYALTY);
        Entity owner = this.getOwner();
        if (loyalty > 0 && (this.spent || this.isNoPhysics()) && owner != null) {
            if (!owner.isAlive() || owner.isSpectator()) {
                if (!this.level().isClientSide()) {
                    if (this.pickup == Pickup.ALLOWED) this.spawnAtLocation(this.getPickupItem(), 0.1F);
                    this.discard();
                    return;
                }
            } else {
                this.setNoPhysics(true);
                Vec3 way = owner.getEyePosition().subtract(this.position());
                double distance = way.length();
                if (distance > 1.0E-2) {
                    double speed = Math.min(distance, 0.5 + 0.35 * loyalty);
                    this.setDeltaMovement(this.getDeltaMovement().scale(0.6).add(way.scale(speed / distance * 0.4)));
                }
                if (this.returnTicks++ == 0) this.playSound(SoundEvents.TRIDENT_RETURN, 4.0F, 0.7F);
            }
        }
        super.tick();
    }

    @Nullable
    @Override
    protected EntityHitResult findHitEntity(Vec3 start, Vec3 end) {
        return this.spent ? null : super.findHitEntity(start, end);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        DamageSource source = this.damageSources().trident(this, owner == null ? this : owner);
        float damage = DAMAGE;
        if (this.level() instanceof ServerLevel level) damage = EnchantmentHelper.modifyDamage(level, this.getWeaponItem(), target, source, damage);
        this.spent = true;
        if (target.hurt(source, damage) && target.getType() != EntityType.ENDERMAN && this.level() instanceof ServerLevel level) {
            EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, this.getWeaponItem());
            if (target instanceof LivingEntity living) {
                this.doKnockback(living, source);
                this.doPostHurtEffects(living);
            }
            Vfx.send(level, VfxType.FORGE, target.getBoundingBox().getCenter(), 1.2F, Vfx.LAVA, 1);
        }
        this.setDeltaMovement(this.getDeltaMovement().multiply(-0.01, -0.1, -0.01));
        this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.5F, 0.7F);
    }

    @Override
    public ItemStack getWeaponItem() {
        return this.getPickupItemStackOrigin();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(GolemItems.ZOMBIE_AXE.get());
    }

    @Override
    protected boolean tryPickup(Player player) {
        return super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem());
    }

    @Override
    public void playerTouch(Player player) {
        if (this.ownedBy(player) || this.getOwner() == null) super.playerTouch(player);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Spent", this.spent);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.spent = tag.getBoolean("Spent");
        this.entityData.set(LOYALTY, this.loyalty(this.getPickupItemStackOrigin()));
        this.entityData.set(FOIL, this.getPickupItemStackOrigin().hasFoil());
    }

    /** Es un objeto valioso: no desaparece como una flecha. */
    @Override
    public void tickDespawn() {
        if (this.pickup != Pickup.ALLOWED) super.tickDespawn();
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public float trailWidth() {
        return this.isStuck() ? 0.0F : 0.6F;
    }

    @Override
    public int trailColor() {
        return Vfx.LAVA;
    }
}
