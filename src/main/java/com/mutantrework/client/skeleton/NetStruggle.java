package com.mutantrework.client.skeleton;

import com.mutantrework.MutantRework;
import com.mutantrework.entity.Struggle;
import com.mutantrework.skeleton.StrugglePayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Forcejeo dentro de la red o la enderquinesis: lee las teclas de movimiento, avisa al servidor y muestra cuanto falta. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class NetStruggle {
    private static final Component TITLE = Component.translatable("mutantrework.net.struggle");
    private static final int WIDTH = 110;

    @Nullable
    private static Struggle net;
    private static final boolean[] HELD = new boolean[4];
    private static int lastKey = -1;
    private static int lastPress;

    private NetStruggle() {
    }

    @Nullable
    private static Struggle current(LocalPlayer player) {
        if (net != null && !net.isActive(player)) net = null;
        if (net == null && player.tickCount % 5 == 0) {
            for (Entity near : player.level().getEntities(player, player.getBoundingBox().inflate(3.0), Struggle.holding(player))) {
                net = (Struggle) near;
                lastKey = -1;
            }
        }
        return net;
    }

    // Ultimo: los mods de movimiento ya han leido su entrada
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Input input = event.getInput();
        boolean[] down = {input.up, input.left, input.down, input.right};
        if (current(player) != null) {
            for (int i = 0; i < 4; i++) {
                if (!down[i] || HELD[i] || i == lastKey) continue;
                lastKey = i;
                lastPress = player.tickCount;
                PacketDistributor.sendToServer(new StrugglePayload((byte) i));
                break;
            }
            input.up = input.down = input.left = input.right = input.jumping = false;
            input.leftImpulse = input.forwardImpulse = 0.0F;
        }
        System.arraycopy(down, 0, HELD, 0, 4);
    }

    /** Con velocidad 0 Minecraft cerraria el campo de vision. */
    @SubscribeEvent
    static void onFov(ComputeFovModifierEvent event) {
        if (net != null && net.isActive(event.getPlayer())) event.setNewFovModifier(1.0F);
    }

    public static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || net == null || !net.isActive(player)) return;
        int color = 0xFF000000 | net.color();
        int dark = 0xFF000000 | (net.color() >> 1 & 0x7F7F7F);
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        int center = graphics.guiWidth() / 2;
        int top = graphics.guiHeight() / 2 + 28;
        graphics.drawCenteredString(minecraft.font, TITLE, center, top, 0xFFFFFFFF);

        Options options = minecraft.options;
        KeyMapping[] keys = {options.keyUp, options.keyLeft, options.keyDown, options.keyRight};
        // Parpadean las teclas que cuentan: todas menos la ultima
        boolean flash = (int) ((player.tickCount + partialTick) / 3.0F) % 2 == 0;
        for (int i = 0; i < 4; i++) {
            int x = center - 46 + i * 24;
            int y = top + 13;
            boolean pressed = i == lastKey && player.tickCount - lastPress < 3;
            boolean spent = i == lastKey;
            int frame = pressed ? color : spent ? 0xFF4A4A4A : flash ? 0xFFFFFFFF : 0xFFA0A0A0;
            graphics.fill(x, y, x + 20, y + 16, frame);
            graphics.fill(x + 1, y + 1, x + 19, y + 15, pressed ? dark : 0xD0101418);
            Component name = keys[i].getTranslatedKeyMessage();
            String text = minecraft.font.plainSubstrByWidth(name.getString(), 18);
            graphics.drawCenteredString(minecraft.font, text, x + 10, y + 4, spent && !pressed ? 0xFF707070 : 0xFFFFFFFF);
        }

        int left = center - WIDTH / 2;
        int y = top + 33;
        graphics.fill(left - 1, y - 1, left + WIDTH + 1, y + 6, 0xD0101418);
        graphics.fill(left, y, left + Mth.ceil(WIDTH * Math.min(1.0F, net.progress())), y + 5, color);
        graphics.fill(left, y + 7, left + Mth.ceil(WIDTH * net.timeLeft(partialTick)), y + 8, 0xFFFF8A50);
    }
}
