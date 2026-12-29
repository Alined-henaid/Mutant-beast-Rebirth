package com.mutantrework.client.zombie;

import com.mutantrework.entity.ZombieRock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Escombro: varios bloques encajados. Los de arriba son la superficie arrancada; los de abajo, lo que habia debajo. */
public class RockRenderer extends EntityRenderer<ZombieRock> {
    /** x, y, z del centro, tamano y giro de cada trozo. */
    private static final float[][] PIECES = {
            {0.0F, -0.05F, 0.0F, 1.0F, 8.0F}, {0.45F, -0.3F, 0.3F, 0.7F, 35.0F}, {-0.45F, -0.25F, -0.3F, 0.75F, -20.0F},
            {-0.2F, -0.6F, 0.35F, 0.6F, 55.0F}, {0.1F, 0.45F, 0.05F, 0.95F, 14.0F}, {0.6F, 0.25F, -0.3F, 0.65F, -30.0F},
            {-0.55F, 0.3F, 0.35F, 0.7F, 25.0F}};
    private static final int BASES = 4;

    private final BlockRenderDispatcher blocks;

    public RockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.8F;
    }

    @Override
    public void render(ZombieRock rock, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float spin = (rock.tickCount + partialTick) * 13.0F;
        pose.pushPose();
        float scale = rock.isBig() ? 1.15F * ZombieRock.BIG_SCALE : 1.15F;
        pose.translate(0.0F, rock.getBbHeight() * 0.5F, 0.0F);
        pose.mulPose(Axis.of(new Vector3f(0.8F, 0.2F, 0.56F).normalize()).rotationDegrees(spin));
        pose.scale(scale, scale, scale);
        draw(this.blocks, rock.top(), rock.base(), pose, buffers, light);
        pose.popPose();
        super.render(rock, yaw, partialTick, pose, buffers, light);
    }

    /** Centrado en el origen, con y hacia arriba. */
    static void draw(BlockRenderDispatcher blocks, BlockState top, BlockState base, PoseStack pose, MultiBufferSource buffers, int light) {
        for (int i = 0; i < PIECES.length; i++) {
            BlockState state = i < BASES ? base : top;
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            float[] piece = PIECES[i];
            pose.pushPose();
            pose.translate(piece[0], piece[1], piece[2]);
            pose.mulPose(Axis.YP.rotationDegrees(piece[4]));
            pose.mulPose(Axis.XP.rotationDegrees(piece[4] * 0.6F));
            pose.scale(piece[3], piece[3], piece[3]);
            pose.translate(-0.5F, -0.5F, -0.5F);
            blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ZombieRock rock) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
