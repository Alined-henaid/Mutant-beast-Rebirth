package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/** Copia del jugador: su aspecto, su equipo vanilla y golpes normales. No suelta nada. */
public class Impostor extends PathfinderMob {
    /** Ticks que tarda en formarse de abajo arriba. */
    public static final int FORMING = 16;
    /** Ticks en T antes de deshacerse. */
    public static final int POSE = 12;
    private static final int LIFE = 400;
    private static final EntityDataAccessor<Optional<UUID>> COPIED = SynchedEntityData.defineId(Impostor.class, EntityDataSerializers.OPTIONAL_UUID);

    @Nullable
    private MutantEnderman owner;

    public Impostor(EntityType<? extends Impostor> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public Impostor(MutantEnderman owner, Player player, Vec3 spot) {
        this(ModEntities.IMPOSTOR.get(), owner.level());
        this.owner = owner;
        this.entityData.set(COPIED, Optional.of(player.getUUID()));
        this.moveTo(spot.x, spot.y, spot.z, owner.yBodyRot, 0.0F);
        this.yBodyRot = this.yHeadRot = owner.yBodyRot;
        AttributeInstance damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(ReworkConfig.IMPOSTOR.damage(1.0));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.BODY) continue;
            this.setItemSlot(slot, vanilla(player.getItemBySlot(slot), slot));
            this.setDropChance(slot, 0.0F);
        }
        this.setTarget(player);
    }

    /** Lo que no es de Minecraft se cambia por hierro. */
    private static ItemStack vanilla(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft")) return stack.copyWithCount(1);
        return switch (slot) {
            case MAINHAND -> new ItemStack(Items.IRON_SWORD);
            case HEAD -> new ItemStack(Items.IRON_HELMET);
            case CHEST -> new ItemStack(Items.IRON_CHESTPLATE);
            case LEGS -> new ItemStack(Items.IRON_LEGGINGS);
            case FEET -> new ItemStack(Items.IRON_BOOTS);
            default -> ItemStack.EMPTY;
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COPIED, Optional.empty());
    }

    @Nullable
    public UUID copied() {
        return this.entityData.get(COPIED).orElse(null);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !Impostor.this.isStunned() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !Impostor.this.isStunned() && super.canContinueToUse();
            }
        });
    }

    /** Se queda quieto al formarse y mientras el jefe ruge. */
    private boolean isStunned() {
        return this.tickCount < FORMING || this.owner != null && ReworkedEnderman.of(this.owner).mutantrework$action() == EndermanAction.ROAR;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        LivingEntity target = this.getTarget();
        if (this.owner == null || !this.owner.isAlive() || this.tickCount > LIFE || target == null || !target.isAlive() || target.level() != level) {
            this.dissolve(level);
        }
    }

    private void dissolve(ServerLevel level) {
        Vfx.send(level, VfxType.PIXELS, this.getBoundingBox().getCenter(), 0.9F, Vfx.ENDERMAN, 24);
        this.playSound(SoundEvents.ENDER_EYE_DEATH, 1.5F, 0.7F);
        this.discard();
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= POSE && this.level() instanceof ServerLevel level) this.dissolve(level);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected void dropEquipment() {
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }
}
