package com.mutantrework.client.golem;

import com.mutantrework.ReworkConfig;
import com.mutantrework.golem.GolemItems;
import com.mutantrework.golem.GolemMenu;
import com.mutantrework.golem.GolemOrder;
import com.mutantrework.golem.ReworkedGolem;
import fuzs.mutantmonsters.init.ModRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/** Inventario del golem de nieve. El fondo se dibuja por codigo, con los tonos del hielo. */
public final class GolemScreen extends AbstractContainerScreen<GolemMenu> {
    private static final int PANEL = 0xFFC9D6E2, LIGHT = 0xFFF4FAFF, DARK = 0xFF55687C, EDGE = 0xFF14202C;
    private static final int SLOT = 0xFF8296A9, SLOT_DARK = 0xFF34475A, TEXT = 0x2A3A4A;
    /** Tapa a medias el icono de lo que va en cada hueco vacio. */
    private static final int GHOST = 0xB08296A9;
    private static final int BUTTONS_X = 90, BUTTONS_W = 78;

    private final ItemStack axe = new ItemStack(GolemItems.ZOMBIE_AXE.get());
    private final ItemStack potion = PotionContents.createItemStack(Items.POTION, ModRegistry.CHEMICAL_X_POTION);
    private Button follow;
    private Button stay;

    public GolemScreen(GolemMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        this.follow = this.addRenderableWidget(this.order(GolemMenu.BUTTON_FOLLOW, 19));
        this.stay = this.addRenderableWidget(this.order(GolemMenu.BUTTON_STAY, 39));
        this.stay.setMessage(Component.translatable("mutantrework.golem.button.stay"));
        this.refresh();
    }

    private Button order(int id, int y) {
        return Button.builder(Component.empty(), button -> {
            if (this.minecraft != null && this.minecraft.gameMode != null) this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }).bounds(this.leftPos + BUTTONS_X, this.topPos + y, BUTTONS_W, 18).build();
    }

    @Override
    protected void containerTick() {
        this.refresh();
    }

    private void refresh() {
        this.follow.visible = this.stay.visible = this.menu.golem != null && ReworkConfig.GOLEM_ORDERS.get();
        if (this.menu.golem == null) return;
        GolemOrder order = ReworkedGolem.of(this.menu.golem).mutantrework$order();
        this.follow.setMessage(Component.translatable(order == GolemOrder.FOLLOW ? "mutantrework.golem.button.unfollow" : "mutantrework.golem.button.follow"));
        this.stay.active = order != GolemOrder.STAY;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        if (this.hoveredSlot == null || this.hoveredSlot.hasItem() || !this.menu.getCarried().isEmpty() || this.hoveredSlot.index > GolemMenu.POTION) return;
        graphics.renderTooltip(this.font, this.font.split(Component.translatable(this.hoveredSlot.index == GolemMenu.WEAPON
                ? "mutantrework.golem.slot.weapon" : "mutantrework.golem.slot.potion"), 170), mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        frame(graphics, x, y, this.imageWidth, this.imageHeight, PANEL, LIGHT, DARK);
        graphics.fill(x + 7, y + 17, x + 61, y + 71, SLOT_DARK);
        graphics.fillGradient(x + 8, y + 18, x + 60, y + 70, 0xFF1B2A3C, 0xFF47627E);
        this.menu.slots.forEach(slot -> {
            int left = x + slot.x;
            int top = y + slot.y;
            graphics.fill(left - 1, top - 1, left + 17, top + 17, LIGHT);
            graphics.fill(left - 1, top - 1, left + 16, top + 16, SLOT_DARK);
            graphics.fill(left, top, left + 16, top + 16, SLOT);
        });
        this.ghost(graphics, GolemMenu.WEAPON, this.axe);
        this.ghost(graphics, GolemMenu.POTION, this.potion);
        if (this.menu.golem != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + 8, y + 18, x + 60, y + 70, 17, 0.0625F, mouseX, mouseY, this.menu.golem);
        }
    }

    private static void frame(GuiGraphics graphics, int x, int y, int w, int h, int fill, int light, int dark) {
        graphics.fill(x + 1, y, x + w - 1, y + h, EDGE);
        graphics.fill(x, y + 1, x + w, y + h - 1, EDGE);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, dark);
        graphics.fill(x + 1, y + 1, x + w - 3, y + h - 3, light);
        graphics.fill(x + 3, y + 3, x + w - 3, y + h - 3, fill);
    }

    private void ghost(GuiGraphics graphics, int index, ItemStack stack) {
        if (this.menu.getSlot(index).hasItem()) return;
        int x = this.leftPos + this.menu.getSlot(index).x;
        int y = this.topPos + this.menu.getSlot(index).y;
        graphics.renderFakeItem(stack, x, y);
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        graphics.fill(x, y, x + 16, y + 16, GHOST);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, TEXT, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, TEXT, false);
        if (this.menu.golem == null) return;
        graphics.drawString(this.font, Component.translatable("mutantrework.golem.progress",
                ReworkedGolem.of(this.menu.golem).mutantrework$level(), this.menu.progress()), BUTTONS_X, 61, TEXT, false);
    }
}
