package com.mutantrework.golem;

import com.mutantrework.ReworkConfig;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import org.jetbrains.annotations.Nullable;

/** Inventario del golem de nieve: su arma, una Chemical X para levantarse solo y las ordenes. */
public final class GolemMenu extends AbstractContainerMenu {
    public static final int WEAPON = 0, POTION = 1;
    public static final int BUTTON_FOLLOW = 0, BUTTON_STAY = 1;
    public static final int WEAPON_X = 66, WEAPON_Y = 20, POTION_X = 66, POTION_Y = 46;
    private static final int OWN = 2;
    private static final int INVENTORY_Y = 84;
    private static final double REACH = 8.0;

    /** Nulo en el cliente si aun no conoce al golem. */
    @Nullable
    public final MutantSnowGolem golem;
    /** Tanto por ciento del nivel. */
    private final ContainerData data;

    GolemMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, inventory.player.level().getEntity(buffer.readVarInt()) instanceof MutantSnowGolem mob ? mob : null,
                new SimpleContainer(OWN), new SimpleContainerData(1));
    }

    private GolemMenu(int id, Inventory inventory, @Nullable MutantSnowGolem golem, Container items, ContainerData data) {
        super(GolemItems.MENU.get(), id);
        this.golem = golem;
        this.data = data;
        this.addSlot(new Single(items, WEAPON, WEAPON_X, WEAPON_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ReworkConfig.GOLEM_GEAR.get() && GolemCare.isWeapon(stack);
            }
        });
        this.addSlot(new Single(items, POTION, POTION_X, POTION_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PotionItem && GolemCare.isChemicalX(stack);
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 9; i++) this.addSlot(new Slot(inventory, 9 + row * 9 + i, 8 + i * 18, INVENTORY_Y + row * 18));
        }
        for (int i = 0; i < 9; i++) this.addSlot(new Slot(inventory, i, 8 + i * 18, INVENTORY_Y + 58));
        this.addDataSlots(data);
    }

    /** En ambos lados; solo hace algo en el servidor. */
    static void open(MutantSnowGolem mob, Player player) {
        if (!(player instanceof ServerPlayer server)) return;
        GolemBrain brain = ReworkedGolem.of(mob).mutantrework$brain();
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return brain.progress();
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 1;
            }
        };
        server.openMenu(new SimpleMenuProvider((id, inventory, user) -> new GolemMenu(id, inventory, mob, new Pack(mob, brain, user), data),
                mob.getDisplayName()), buffer -> buffer.writeVarInt(mob.getId()));
    }

    public int progress() {
        return this.data.get(0);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (this.golem == null || !ReworkConfig.GOLEM_ORDERS.get() || button != BUTTON_FOLLOW && button != BUTTON_STAY) return false;
        if (player.level().isClientSide()) return true;
        if (!this.stillValid(player)) return false;
        GolemOrder order = button == BUTTON_STAY ? GolemOrder.STAY
                : ReworkedGolem.of(this.golem).mutantrework$order() == GolemOrder.FOLLOW ? GolemOrder.WANDER : GolemOrder.FOLLOW;
        GolemCare.order(this.golem, player, order);
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.golem != null && this.golem.isAlive() && !this.golem.isRemoved() && this.golem.level() == player.level()
                && GolemCare.isOwner(this.golem, player) && player.canInteractWithEntity(this.golem, REACH);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (!(index < OWN ? this.moveItemStackTo(stack, OWN, this.slots.size(), true) : this.moveItemStackTo(stack, 0, OWN, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    private abstract static class Single extends Slot {
        private Single(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** Los dos huecos sobre lo que lleva puesto el golem. Solo servidor. */
    private record Pack(MutantSnowGolem mob, GolemBrain brain, Player player) implements Container {
        @Override
        public int getContainerSize() {
            return OWN;
        }

        @Override
        public boolean isEmpty() {
            return this.getItem(WEAPON).isEmpty() && this.getItem(POTION).isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return slot == WEAPON ? this.brain.weapon() : this.brain.items.get(GolemBrain.POTION_SLOT);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return amount > 0 ? this.removeItemNoUpdate(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack stack = this.getItem(slot);
            this.setItem(slot, ItemStack.EMPTY);
            return stack;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot == WEAPON) this.brain.setWeapon(stack, spare -> GolemCare.giveBack(this.mob, this.player, spare));
            else this.brain.items.set(GolemBrain.POTION_SLOT, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
        }

        @Override
        public boolean stillValid(Player player) {
            return this.mob.isAlive();
        }

        @Override
        public void clearContent() {
            this.setItem(WEAPON, ItemStack.EMPTY);
            this.setItem(POTION, ItemStack.EMPTY);
        }
    }
}
