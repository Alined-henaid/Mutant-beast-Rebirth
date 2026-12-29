package com.mutantrework.client.pig;

import com.mutantrework.MutantRework;
import com.mutantrework.client.enderman.EndermanOverlay;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.entity.HookShot;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.PigRegistry;
import com.mutantrework.pig.TugPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Borde de la presa herida y forcejeo del arpon: cuenta clics y bloquea lo que soltaria la ballesta. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class PigOverlay {
    private static final Component TITLE = Component.translatable("mutantrework.tug");
    private static final int WIDTH = 130;

    @Nullable
    private static HookShot hook;
    private static int lastPress = -99;

    private PigOverlay() {
    }

    private static boolean isTugging() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && hook != null && hook.isTugOf(player);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            hook = null;
            return;
        }
        if (!isTugging()) {
            hook = null;
            if (player.tickCount % 3 != 0 || !player.getMainHandItem().is(PigRegistry.HARPOON_CROSSBOW.get())) return;
            for (HookShot near : player.level().getEntitiesOfClass(HookShot.class, player.getBoundingBox().inflate(40.0), found -> found.isTugOf(player))) hook = near;
            if (hook == null) return;
            if (minecraft.screen instanceof AbstractContainerScreen<?>) player.closeContainer();
        }
        // Antes de que Minecraft las lea
        while (minecraft.options.keyAttack.consumeClick()) {
            lastPress = player.tickCount;
            PacketDistributor.sendToServer(new TugPayload(hook.getId()));
        }
        for (KeyMapping key : new KeyMapping[]{minecraft.options.keyDrop, minecraft.options.keySwapOffhand, minecraft.options.keyInventory, minecraft.options.keyUse}) {
            while (key.consumeClick()) continue;
        }
        for (KeyMapping key : minecraft.options.keyHotbarSlots) while (key.consumeClick()) continue;
    }

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isTugging()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (isTugging()) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onScreen(ScreenEvent.Opening event) {
        if (isTugging() && event.getNewScreen() instanceof AbstractContainerScreen<?>) event.setCanceled(true);
    }

    public static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui) return;
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        if (player.hasEffect(PigRegistry.WOUND)) {
            float pulse = 0.2F + 0.04F * Mth.sin((player.tickCount + partialTick) * 0.15F);
            graphics.drawManaged(() -> EndermanOverlay.edges(graphics, PigCombat.ORANGE, pulse, 0.14F));
        }
        if (!isTugging()) return;
        float progress = hook.progress();
        boolean hit = player.tickCount - lastPress < 2;
        int center = graphics.guiWidth() / 2 + (hit ? player.tickCount % 2 * 2 - 1 : 0);
        int top = graphics.guiHeight() / 2 + 30;
        int left = center - WIDTH / 2;
        int bar = top + 17;
        graphics.drawCenteredString(minecraft.font, TITLE, center, top, 0xFFFFFFFF);
        // El jinete a la izquierda, el jugador a la derecha y el nudo entre los dos
        int knot = left + Mth.floor((WIDTH - 6) * progress);
        int rope = 0xFF000000 | VfxDraw.mix(0xEFE6CF, PigCombat.ORANGE, progress);
        graphics.fill(left - 1, bar - 1, left + WIDTH + 1, bar + 8, 0xD0101418);
        graphics.fill(left, bar + 2, left + WIDTH, bar + 5, 0xFF4A4036);
        graphics.fill(left, bar + 2, knot + 3, bar + 5, rope);
        graphics.fill(knot, bar - 2, knot + 6, bar + 9, hit ? 0xFFFFFFFF : rope);
        float time = Math.min(1.0F, (hook.stateTicks + partialTick) / HookShot.TUG_TICKS);
        graphics.fill(left, bar + 10, left + Mth.ceil(WIDTH * (1.0F - time)), bar + 11, time > 0.7F ? 0xFFFF3A2A : 0xFFFF8A50);
        graphics.renderItem(new ItemStack(Items.SKELETON_SKULL), left - 20, bar - 5);
        PlayerFaceRenderer.draw(graphics, player.getSkin(), left + WIDTH + 5, bar - 4, 14);
    }
}
