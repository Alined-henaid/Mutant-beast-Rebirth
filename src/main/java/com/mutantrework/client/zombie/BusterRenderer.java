package com.mutantrework.client.zombie;

import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.entity.BusterShot;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** Bola de energia con el nucleo blanco y rayos alrededor. La estela la pone el motor de efectos. */
public class BusterRenderer extends EntityRenderer<BusterShot> {
    public BusterRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BusterShot shot, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (ShaderCompat.isShadowPass()) return;
        float time = shot.tickCount + partialTick;
        // Las formas se dibujan con el origen en la camara
        Vec3 feet = shot.getPosition(partialTick).subtract(this.entityRenderDispatcher.camera.getPosition());
        Vec3 at = feet.add(0.0, shot.getBbHeight() * 0.5, 0.0);
        float beat = Mth.sin(time * 1.9F) * 0.05F;
        pose.pushPose();
        pose.translate(-feet.x, -feet.y, -feet.z);
        PoseStack.Pose raw = pose.last();
        VertexConsumer solid = buffers.getBuffer(VfxDraw.SOLID);
        Shapes.sphere(raw, solid, at, 0.62F + beat, 0xFFFFFF, 1.0F, 1.0F);
        Shapes.sphere(raw, solid, at, 1.12F - beat, Vfx.CREEPER_CHARGED, 0.25F, 0.9F);
        VertexConsumer arcs = buffers.getBuffer(VfxDraw.BEAM);
        for (int i = 0; i < 6; i++) {
            long seed = shot.getId() * 31L + shot.tickCount * 7L + i * 131L;
            double a = i * Mth.TWO_PI / 6.0F + time * 0.7;
            Vec3 from = new Vec3(Math.cos(a), Math.sin(a * 1.7), Math.sin(a)).scale(1.3);
            Vec3 to = new Vec3(Math.cos(a + 1.6), Math.sin(a * 1.7 + 1.2), Math.sin(a + 1.6)).scale(1.4);
            Shapes.bolt(raw, arcs, at.add(from), at.add(to), 0.09F, Vfx.CREEPER_CHARGED, 0.9F, seed);
        }
        pose.popPose();
        super.render(shot, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BusterShot shot) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
