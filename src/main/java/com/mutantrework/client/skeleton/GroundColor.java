package com.mutantrework.client.skeleton;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

/** Color medio de una cara de un bloque, con el tinte de su bioma. */
final class GroundColor {
    private GroundColor() {
    }

    static int of(Level level, BlockPos pos, Direction face) {
        BlockState state = level.getBlockState(pos);
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        List<BakedQuad> quads = model.getQuads(state, face, RandomSource.create(42L), ModelData.EMPTY, null);
        TextureAtlasSprite sprite = quads.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : quads.getFirst().getSprite();
        int color = average(sprite);
        if (!quads.isEmpty() && quads.getFirst().isTinted()) {
            int tint = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, quads.getFirst().getTintIndex());
            if (tint != -1) {
                color = (color >> 16 & 255) * (tint >> 16 & 255) / 255 << 16 | (color >> 8 & 255) * (tint >> 8 & 255) / 255 << 8
                        | (color & 255) * (tint & 255) / 255;
            }
        }
        return 0xFF000000 | color;
    }

    private static int average(TextureAtlasSprite sprite) {
        long r = 0;
        long g = 0;
        long b = 0;
        int count = 0;
        for (int x = 0; x < sprite.contents().width(); x++) {
            for (int y = 0; y < sprite.contents().height(); y++) {
                int pixel = sprite.getPixelRGBA(0, x, y); // ABGR
                if (pixel >>> 24 < 128) continue;
                r += pixel & 255;
                g += pixel >> 8 & 255;
                b += pixel >> 16 & 255;
                count++;
            }
        }
        return count == 0 ? 0x808080 : (int) (r / count) << 16 | (int) (g / count) << 8 | (int) (b / count);
    }
}
