package com.mutantrework.client.vfx.particle;

import com.mutantrework.vfx.VfxParticleOptions;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.ParticleGroup;
import net.minecraft.util.Mth;

import java.util.Optional;

/** Las cuatro particulas del mod. Cambian de tamano, color y transparencia segun su edad. */
public final class VfxParticle extends TextureSheetParticle {
    /** El propio motor de Minecraft descarta las que pasen del limite. */
    private static final ParticleGroup LIMIT = new ParticleGroup(600);

    /** Suma luz en vez de tapar. Usa el shader de particulas vanilla, que Iris reconoce. */
    private static final ParticleRenderType ADDITIVE = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getParticleShader);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public String toString() {
            return "MUTANTREWORK_ADDITIVE";
        }
    };

    public enum Style {SMOKE, GLOW, SPARK, DEBRIS}

    private final Style style;
    private final SpriteSet sprites;
    private final float size;
    private final float red;
    private final float green;
    private final float blue;
    private final float spin;

    private VfxParticle(Style style, SpriteSet sprites, VfxParticleOptions options, ClientLevel level,
                        double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        this.style = style;
        this.sprites = sprites;
        this.size = options.size() * 0.5F;
        this.red = (options.color() >> 16 & 255) / 255.0F;
        this.green = (options.color() >> 8 & 255) / 255.0F;
        this.blue = (options.color() & 255) / 255.0F;
        this.setParticleSpeed(dx, dy, dz);
        this.setLifetime(options.lifetime());
        this.setSize(0.1F, 0.1F);
        this.setPos(x, y, z);
        this.hasPhysics = style == Style.SPARK || style == Style.DEBRIS;
        switch (style) {
            case SMOKE -> {
                this.gravity = -0.03F;
                this.friction = 0.9F;
            }
            case GLOW -> this.friction = 1.0F;
            case SPARK -> {
                this.gravity = 0.7F;
                this.friction = 0.95F;
            }
            case DEBRIS -> this.gravity = 1.0F;
        }
        boolean turns = style == Style.SMOKE || style == Style.DEBRIS;
        this.roll = turns ? this.random.nextFloat() * Mth.TWO_PI : 0.0F;
        this.oRoll = this.roll;
        this.spin = turns ? (this.random.nextFloat() - 0.5F) * (style == Style.SMOKE ? 0.04F : 0.6F) : 0.0F;
        if (style == Style.SMOKE) this.setSpriteFromAge(sprites);
        else this.pickSprite(sprites);
        this.shape(0.0F);
    }

    /** Tamano, color y transparencia para una edad de 0 a 1. */
    private void shape(float t) {
        float left = 1.0F - t;
        float light = 1.0F;
        switch (this.style) {
            case SMOKE -> {
                this.quadSize = this.size * (0.45F + 0.55F * (1.0F - left * left));
                this.alpha = 0.75F * Math.min(t * 8.0F, 1.0F) * Math.min(left * 1.8F, 1.0F);
                light = 1.0F - 0.45F * t;
            }
            case GLOW -> {
                this.quadSize = this.size * (0.6F + 0.4F * Mth.sin(t * Mth.PI));
                this.alpha = left * left;
            }
            case SPARK -> {
                this.quadSize = this.size * (0.25F + 0.75F * left);
                this.alpha = Math.min(left * 3.0F, 1.0F);
            }
            case DEBRIS -> {
                this.quadSize = this.size * Math.min(left * 5.0F, 1.0F);
                this.alpha = 1.0F;
            }
        }
        this.setColor(this.red * light, this.green * light, this.blue * light);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        if (!this.onGround) this.roll += this.spin;
        if (this.style == Style.SMOKE) this.setSpriteFromAge(this.sprites);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        this.shape(Mth.clamp((this.age + partialTick) / this.lifetime, 0.0F, 1.0F));
        super.render(buffer, camera, partialTick);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return this.style == Style.GLOW || this.style == Style.SPARK ? LightTexture.FULL_BRIGHT
                : super.getLightColor(partialTick);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return switch (this.style) {
            case SMOKE -> ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
            case GLOW, SPARK -> ADDITIVE;
            case DEBRIS -> ParticleRenderType.PARTICLE_SHEET_OPAQUE;
        };
    }

    @Override
    public Optional<ParticleGroup> getParticleGroup() {
        return Optional.of(LIMIT);
    }

    public static ParticleProvider<VfxParticleOptions> provider(Style style, SpriteSet sprites) {
        return (options, level, x, y, z, dx, dy, dz) ->
                new VfxParticle(style, sprites, options, level, x, y, z, dx, dy, dz);
    }
}
