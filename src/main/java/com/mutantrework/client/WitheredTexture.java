package com.mutantrework.client;

import com.mutantrework.MutantRework;
import com.mojang.blaze3d.platform.NativeImage;
import fuzs.mutantmonsters.client.renderer.entity.MutantSkeletonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;

/** La textura del esqueleto mutante oscurecida al cargarla, como la de un esqueleto wither. No se guarda ninguna copia. */
public final class WitheredTexture extends SimpleTexture {
    private static final ResourceLocation ID = MutantRework.id("runtime/withered_skeleton");
    private static boolean registered;

    private WitheredTexture() {
        super(MutantSkeletonRenderer.TEXTURE_LOCATION);
    }

    public static ResourceLocation get() {
        if (!registered) {
            registered = true;
            Minecraft.getInstance().getTextureManager().register(ID, new WitheredTexture());
        }
        return ID;
    }

    @Override
    protected TextureImage getTextureImage(ResourceManager resources) {
        TextureImage loaded = super.getTextureImage(resources);
        try {
            NativeImage image = loaded.getImage();
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    float gray = ((abgr & 255) * 0.3F + (abgr >> 8 & 255) * 0.59F + (abgr >> 16 & 255) * 0.11F) / 255.0F;
                    // Mas contraste que un simple tinte: los huecos quedan negros
                    int shade = (int) (10.0F + 58.0F * gray * gray);
                    image.setPixelRGBA(x, y, abgr & 0xFF000000 | Math.min(255, shade + 3) << 16 | shade << 8 | shade);
                }
            }
        } catch (IOException ignored) {
            // load() avisa del fallo
        }
        return loaded;
    }
}
