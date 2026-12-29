package com.mutantrework.client.creeper;

import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.entity.EnergySphere;
import com.mutantrework.entity.StickyBomb;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/** Avisos en pantalla: TNT pegada al escudo y tinte dentro de la esfera de energia. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class CreeperOverlay {
    private static final ItemStack SHIELD = new ItemStack(Items.SHIELD);

    @Nullable
    private static StickyBomb bomb;
    @Nullable
    private static EnergySphere sphere;
    private static float tint;
    private static float tintOld;

    private CreeperOverlay() {
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            bomb = null;
            sphere = null;
            tint = tintOld = 0.0F;
            return;
        }
        if (bomb != null && (bomb.isRemoved() || bomb.level() != player.level() || bomb.carrier() != player)) bomb = null;
        if (sphere != null && (sphere.isRemoved() || sphere.level() != player.level())) sphere = null;
        if (player.tickCount % 5 == 0) {
            for (StickyBomb near : player.level().getEntitiesOfClass(StickyBomb.class, player.getBoundingBox().inflate(4.0), near -> near.carrier() == player)) bomb = near;
            for (EnergySphere near : player.level().getEntitiesOfClass(EnergySphere.class, player.getBoundingBox().inflate(EnergySphere.RADIUS + 1.0F))) sphere = near;
        }
        boolean inside = sphere != null && player.getBoundingBox().getCenter().distanceToSqr(sphere.center()) < EnergySphere.RADIUS * EnergySphere.RADIUS;
        tintOld = tint;
        tint = Mth.clamp(tint + (inside ? 0.12F : -0.12F), 0.0F, 1.0F);
    }

    public static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float red = Mth.lerp(partialTick, tintOld, tint);
        if (red > 0.01F) graphics.fill(0, 0, width, height, VfxDraw.color(0xFF2A1A, 0.10F * red));
        if (bomb == null || bomb.state() != StickyBomb.STUCK) return;

        float time = bomb.stateTicks + partialTick;
        float fuse = Mth.clamp(time / StickyBomb.FUSE, 0.0F, 1.0F);
        float beep = VfxConfig.FLASHES.get() ? 0.5F + 0.5F * Mth.sin(time * (0.4F + fuse * 0.9F)) : 0.6F;
        float alpha = (0.12F + 0.4F * fuse) * (0.6F + 0.4F * beep);
        int edge = VfxDraw.color(0xFF2A1A, alpha);
        int depth = (int) (height * (0.12F + 0.14F * fuse));
        graphics.fillGradient(0, 0, width, depth, edge, 0xFF2A1A);
        graphics.fillGradient(0, height - depth, width, height, 0xFF2A1A, edge);
        // A los lados no hay degradado horizontal en vanilla: tiras cada vez mas claras
        int strips = 8;
        for (int i = 0; i < strips; i++) {
            int x0 = depth * i / strips;
            int x1 = depth * (i + 1) / strips;
            int color = VfxDraw.color(0xFF2A1A, alpha * (1.0F - (i + 0.5F) / strips));
            graphics.fill(x0, 0, x1, height, color);
            graphics.fill(width - x1, 0, width - x0, height, color);
        }

        // Escudo partido, junto a la mira
        int x = width / 2 - 8;
        int y = height / 2 + 14;
        graphics.renderItem(SHIELD, x, y);
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        int crack = beep > 0.5F ? 0xFFFF2A1A : 0xFFFFD9C2;
        int[] zigzag = {9, 8, 9, 7, 6, 8, 9, 7};
        for (int i = 0; i < zigzag.length; i++) graphics.fill(x + zigzag[i], y + i * 2, x + zigzag[i] + 2, y + i * 2 + 2, crack);
        graphics.fill(x - 4, y + 19, x + 20, y + 22, 0xD0101418);
        graphics.fill(x - 3, y + 20, x - 3 + Mth.ceil(22.0F * (1.0F - fuse)), y + 21, 0xFF000000 | CreeperRenderers.Sticky.slimeColor(fuse));
        graphics.pose().popPose();
    }
}
