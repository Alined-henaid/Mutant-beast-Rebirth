package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperBrain;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** TNT con slime que se pega al escudo de un jugador. Sigue al escudo aunque lo tire, lo guarde o cambie de manos. */
public class StickyBomb extends CreeperGadget implements Trailed {
    public static final int FLYING = 0;
    public static final int STUCK = 1;
    public static final int FUSE = 72;
    private static final double RADIUS = 3.2;
    private static final String KEY = "MutantReworkSticky";

    /** Jugador o escudo tirado que la lleva. */
    private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(StickyBomb.class, EntityDataSerializers.INT);

    @Nullable
    private Player target;
    /** Ultimo sitio donde se vio el escudo dentro de un contenedor. */
    @Nullable
    private Container box;
    private int boxSlot;

    public StickyBomb(EntityType<? extends StickyBomb> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public StickyBomb(MutantCreeper owner, Player target, Vec3 from) {
        this(ModEntities.STICKY_BOMB.get(), owner.level());
        this.setup(owner, from);
        this.target = target;
        this.setDeltaMovement(SkeletonCombat.aim(from, target.getEyePosition(), owner).add(0.0, 0.25, 0.0).scale(0.8));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CARRIER, -1);
    }

    @Nullable
    public Entity carrier() {
        return this.level().getEntity(this.entityData.get(CARRIER));
    }

    @Override
    protected boolean breakable() {
        return false;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (this.target == null || this.target.isRemoved() || !this.target.isAlive()) {
            this.release();
            this.fizzle(level);
        } else if (this.state() == FLYING) {
            this.fly(level, mob, this.target);
        } else {
            this.burn(level, mob);
        }
    }

    private void fly(ServerLevel level, MutantCreeper mob, Player player) {
        Vec3 goal = player.position().add(0.0, player.getBbHeight() * 0.6, 0.0);
        Vec3 now = SkeletonCombat.aim(Vec3.ZERO, this.getDeltaMovement(), this);
        this.setDeltaMovement(SiloCreeper.turn(now, SkeletonCombat.aim(this.position(), goal, this), 0.3).scale(0.95));
        HitResult wall = level.clip(new ClipContext(this.position(), this.position().add(this.getDeltaMovement()),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        this.setPos(this.position().add(this.getDeltaMovement()));
        if (this.position().distanceTo(goal) < 1.3) {
            ItemStack shield = CreeperBrain.isShield(player.getUseItem()) ? player.getUseItem()
                    : CreeperBrain.isShield(player.getOffhandItem()) ? player.getOffhandItem() : player.getMainHandItem();
            if (CreeperBrain.isShield(shield)) {
                CustomData.update(DataComponents.CUSTOM_DATA, shield, tag -> tag.putUUID(KEY, this.getUUID()));
                this.entityData.set(CARRIER, player.getId());
                this.setDeltaMovement(Vec3.ZERO);
                this.setState(STUCK);
                Vfx.send(level, VfxType.SPLAT, this.position(), 1.0F, Vfx.SLIME, 1);
                this.playSound(SoundEvents.SLIME_ATTACK, 2.0F, 0.7F);
            } else {
                this.explode(level, mob, RADIUS, ReworkConfig.STICKY.damage(0.3), false);
            }
        } else if (wall.getType() != HitResult.Type.MISS || this.stateTicks > 50) {
            this.explode(level, mob, RADIUS, ReworkConfig.STICKY.damage(0.3), false);
        }
    }

    private void burn(ServerLevel level, MutantCreeper mob) {
        Entity carrier = this.find(level);
        this.entityData.set(CARRIER, carrier.getId());
        this.setPos(carrier.position().add(0.0, carrier instanceof Player ? 0.9 : 0.1, 0.0));
        int left = FUSE - this.stateTicks;
        if (left % (left > 40 ? 12 : left > 18 ? 6 : 3) == 0) {
            this.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.4F, 1.2F + (float) this.stateTicks / FUSE * 0.8F);
        }
        if (left > 0) return;
        ItemStack shield = this.takeShield(carrier);
        this.discard();
        if (carrier instanceof Player player) {
            player.stopUsingItem();
            Vec3 pos = player.getBoundingBox().getCenter();
            // Pegada al cuerpo: dano completo, sin que otro escudo lo pare
            CreeperCombat.hit(mob, level.damageSources().explosion(this, mob), player, ReworkConfig.STICKY.damage(1.0), new Vec3(0.0, 0.5, 0.0));
            Vfx.send(level, VfxType.SHAKE, pos, 3.0F, Vfx.REDSTONE, 8);
            Vfx.send(level, VfxType.FORGE, pos, 1.5F, 0xC9A26B, 1);
        }
        CreeperCombat.blast(level, mob, this, this.position(), RADIUS, ReworkConfig.STICKY.damage(0.3), false);
        Vfx.send(level, VfxType.SPLAT, this.position(), 2.5F, Vfx.SLIME, 2);
        if (!shield.isEmpty()) level.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BREAK, this.getSoundSource(), 1.5F, 0.8F);
    }

    /** Quien lleva el escudo ahora. Guardado en otro sitio, la bomba se queda con el jugador. */
    private Entity find(ServerLevel level) {
        Player last = this.target;
        if (this.holds(last)) return last;
        for (Player player : level.players()) {
            if (player != last && player.isAlive() && player.distanceToSqr(last) < 32.0 * 32.0 && this.holds(player)) {
                this.target = player;
                return player;
            }
        }
        if (this.carrier() instanceof ItemEntity item && item.isAlive() && this.marked(item.getItem())) return item;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, last.getBoundingBox().inflate(12.0), item -> this.marked(item.getItem()))) {
            return item;
        }
        return last;
    }

    private boolean holds(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (this.marked(inventory.getItem(i))) return true;
        }
        if (this.marked(player.containerMenu.getCarried())) return true;
        for (Slot slot : player.containerMenu.slots) {
            if (!this.marked(slot.getItem())) continue;
            this.box = slot.container;
            this.boxSlot = slot.getContainerSlot();
            return true;
        }
        return false;
    }

    private boolean marked(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return false;
        UUID id = data.copyTag().getUUID(KEY);
        return id.equals(this.getUUID());
    }

    /** Quita el escudo de donde este, o solo la marca si la configuracion lo perdona. */
    private ItemStack takeShield(Entity carrier) {
        if (!ReworkConfig.CREEPER_DESTROY_SHIELD.get()) {
            this.release();
            return ItemStack.EMPTY;
        }
        if (carrier instanceof ItemEntity item && this.marked(item.getItem())) {
            ItemStack stack = item.getItem();
            item.discard();
            return stack;
        }
        if (this.target == null) return ItemStack.EMPTY;
        Inventory inventory = this.target.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (this.marked(inventory.getItem(i))) return inventory.removeItemNoUpdate(i);
        }
        if (this.marked(this.target.containerMenu.getCarried())) {
            ItemStack stack = this.target.containerMenu.getCarried();
            this.target.containerMenu.setCarried(ItemStack.EMPTY);
            return stack;
        }
        if (this.box != null && this.boxSlot < this.box.getContainerSize() && this.marked(this.box.getItem(this.boxSlot))) {
            ItemStack stack = this.box.removeItemNoUpdate(this.boxSlot);
            this.box.setChanged();
            return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Suelta el escudo sin romperlo. */
    private void release() {
        if (this.state() != STUCK || this.target == null) return;
        if (this.carrier() instanceof ItemEntity item) this.clean(item.getItem());
        Inventory inventory = this.target.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) this.clean(inventory.getItem(i));
        this.clean(this.target.containerMenu.getCarried());
        if (this.box != null && this.boxSlot < this.box.getContainerSize()) this.clean(this.box.getItem(this.boxSlot));
    }

    private void clean(ItemStack stack) {
        if (this.marked(stack)) CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
    }

    @Override
    protected void fizzle(ServerLevel level) {
        this.release();
        super.fizzle(level);
    }

    @Override
    public float trailWidth() {
        return this.state() == FLYING ? 0.35F : 0.0F;
    }

    @Override
    public int trailColor() {
        return Vfx.SLIME;
    }
}
