package com.mutantrework.client.pig;

import com.mutantrework.MutantRework;
import com.mutantrework.client.skeleton.HunterModels;
import com.mutantrework.client.vfx.PigEffects;
import com.mutantrework.client.vfx.ShaderCompat;
import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.entity.CallBeacon;
import com.mutantrework.entity.Flare;
import com.mutantrework.entity.HookShot;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.entity.PigTrap;
import com.mutantrework.entity.RiderBolt;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Virotes, trampas, baliza, bengala y arpon. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class PigRenderers {
    private PigRenderers() {
    }

    private static void solid(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
    }

    private static void glow(ModelPart part, PoseStack pose, MultiBufferSource buffers) {
        part.render(pose, buffers.getBuffer(RenderType.eyes(PigModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }

    /** Pone el frente del modelo (-z) mirando a esos angulos de proyectil. */
    private static void face(PoseStack pose, float yaw, float pitch, float scale) {
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-pitch));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(-scale, -scale, scale);
    }

    /** Luz redonda que mira a la camara. {@code at}: relativo a la entidad que se dibuja. */
    private static void halo(PoseStack pose, MultiBufferSource buffers, Vec3 origin, Vec3 at, double radius, int rgb, float alpha) {
        if (ShaderCompat.isShadowPass()) return;
        Vec3 way = origin.add(at).subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if (way.lengthSqr() < 1.0E-2) return;
        Shapes.disc(pose.last(), buffers.getBuffer(VfxDraw.HALO), at, way.normalize(), radius, VfxDraw.color(rgb, alpha));
    }

    public static final class Bolt extends EntityRenderer<RiderBolt> {
        private final ModelPart root;

        public Bolt(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(HunterModels.BOLT.layer);
        }

        @Override
        public void render(RiderBolt bolt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = bolt.tickCount + partialTick;
            Vec3 center = new Vec3(0.0, bolt.getBbHeight() * 0.5, 0.0);
            if (bolt.kind() == RiderBolt.Kind.SPIT) {
                if (ShaderCompat.isShadowPass()) return;
                float size = 0.26F + 0.03F * Mth.sin(time * 1.3F);
                Shapes.sphere(pose.last(), buffers.getBuffer(VfxDraw.SOLID), center, size, PigCombat.VENOM, 0.85F, 0.95F);
                Shapes.mesh(pose.last(), buffers.getBuffer(VfxDraw.MESH), center, size * 1.18F, time * 0.2F, 0xF4F4F0, 0.2F, 0.7F);
                return;
            }
            boolean explosive = bolt.kind() == RiderBolt.Kind.EXPLOSIVE;
            this.root.getChild("charge").visible = explosive;
            this.root.getChild("tip").visible = !explosive;
            float scale = bolt.kind() == RiderBolt.Kind.HEAVY ? 0.8F : 0.55F;
            pose.pushPose();
            pose.translate(center.x, center.y, center.z);
            face(pose, bolt.getViewYRot(partialTick), bolt.getViewXRot(partialTick), scale);
            if (bolt.isStuck()) pose.translate(0.0F, 0.0F, 0.75F);
            solid(this.root, pose, buffers, light, HunterModels.TEXTURE);
            pose.popPose();
            // Punta roja que late cada vez mas deprisa
            if (explosive) {
                float beat = bolt.isStuck() ? 0.5F + 0.5F * Mth.sin(time * 0.9F) : 0.7F;
                halo(pose, buffers, bolt.getPosition(partialTick), center, 0.35F + 0.3F * beat, Vfx.REDSTONE, 0.5F + 0.5F * beat);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(RiderBolt bolt) {
            return HunterModels.TEXTURE;
        }
    }

    public static final class Trap extends EntityRenderer<PigTrap> {
        private final ModelPart jaw;
        private final ModelPart log;

        public Trap(EntityRendererProvider.Context context) {
            super(context);
            this.jaw = context.bakeLayer(PigModels.JAW.layer);
            this.log = context.bakeLayer(PigModels.LOG.layer);
        }

        @Override
        public void render(PigTrap trap, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            if (trap.isLog()) {
                this.log(trap, partialTick, pose, buffers, light);
                return;
            }
            float time = trap.sprung + partialTick;
            float close = trap.isSprung() ? Mth.clamp(time / 2.0F, 0.0F, 1.0F) : 0.0F;
            float rise = Mth.clamp((trap.tickCount + partialTick) / 10.0F, 0.0F, 1.0F);
            for (int i = 0; i < 2; i++) this.jaw.getChild("turn" + i).getChild("jaw").xRot = close * 1.35F;
            pose.pushPose();
            // Medio enterrado: solo asoman los dientes
            pose.translate(0.0F, -0.32F + 0.26F * rise + 0.08F * close, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(-trap.getYRot()));
            pose.scale(-1.0F, -1.0F, 1.0F);
            solid(this.jaw, pose, buffers, light, PigModels.TEXTURE);
            pose.popPose();
        }

        private void log(PigTrap trap, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = trap.tickCount + partialTick;
            Vec3 way = trap.way();
            Vec3 side = new Vec3(-way.z, 0.0, way.x);
            if (!trap.isSprung()) {
                if (ShaderCompat.isShadowPass()) return;
                Vec3 a = side.scale(-PigTrap.THREAD).add(0.0, PigTrap.THREAD_HEIGHT, 0.0);
                Vec3 b = side.scale(PigTrap.THREAD).add(0.0, PigTrap.THREAD_HEIGHT, 0.0);
                VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
                int white = VfxDraw.color(0xF4F4F0, 0.85F);
                Shapes.beam(pose.last(), buffer, a, b, 0.035F, 0.035F, white, white);
                float t = Mth.frac(time * 0.02F) * 1.3F - 0.15F;
                Vec3 glint = a.lerp(b, Mth.clamp(t, 0.0F, 1.0F));
                Shapes.beam(pose.last(), buffer, glint, a.lerp(b, Mth.clamp(t - 0.15F, 0.0F, 1.0F)), 0.1F, 0.02F, VfxDraw.color(0xFFFFFF, 1.0F), VfxDraw.color(0xFFFFFF, 0.0F));
                // Las dos estacas que lo sujetan
                VertexConsumer dark = buffers.getBuffer(VfxDraw.DARK);
                for (Vec3 end : new Vec3[]{a, b}) {
                    Shapes.box(pose.last(), dark, end.subtract(0.0, 0.15, 0.0), new Vec3(0.05, 0.0, 0.0), new Vec3(0.0, 0.25, 0.0), new Vec3(0.0, 0.0, 0.05), 0x4A3A28, 0x8A7450, 1.0F);
                }
                return;
            }
            float swing = trap.sprung + partialTick;
            float angle = PigTrap.angle(swing);
            Vec3 at = PigTrap.logAt(way, angle);
            Vec3 pivot = new Vec3(0.0, 0.8 + PigTrap.ROPE, 0.0);
            float fade = Mth.clamp((PigTrap.CREAK + PigTrap.SWING + 6 - swing) / 5.0F, 0.0F, 1.0F);
            VertexConsumer rope = buffers.getBuffer(VfxDraw.DARK);
            for (int i = -1; i <= 1; i += 2) {
                Vec3 end = side.scale(i * 0.9);
                PigEffects.braid(pose.last(), rope, pivot.add(end), at.add(end), 0.07F, 0.0F, swing < PigTrap.CREAK ? 0.03F : 0.0F, swing, 0xA08A5C, 0x6E5C38, 1.0F);
            }
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(-trap.getYRot()));
            pose.mulPose(Axis.XP.rotation(-angle));
            pose.scale(-fade, -fade, fade);
            solid(this.log, pose, buffers, light, PigModels.TEXTURE);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(PigTrap trap) {
            return PigModels.TEXTURE;
        }
    }

    public static final class Beacon extends EntityRenderer<CallBeacon> {
        private final ModelPart root;

        public Beacon(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(PigModels.BEACON.layer);
            this.shadowRadius = 0.3F;
        }

        @Override
        public void render(CallBeacon beacon, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            ModelPart part = this.root.getChild("beacon");
            float time = beacon.tickCount + partialTick;
            float shake = beacon.shaken > 0 ? Mth.sin(time * 3.0F) * 0.12F * beacon.shaken / 8.0F : 0.0F;
            float bent = beacon.isBroken() ? Math.min(1.0F, (beacon.broken + partialTick) / 8.0F) : (1.0F - beacon.health()) * 0.2F;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation(bent * 0.9F + shake));
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.translate(0.0F, -1.501F, 0.0F);
            for (int i = 0; i < CallBeacon.LIGHTS; i++) part.getChild("light" + i).visible = true;
            solid(part, pose, buffers, light, PigModels.TEXTURE);
            boolean flicker = beacon.health() < 1.0F && beacon.tickCount % 7 < 2;
            if (!beacon.isBroken() && !flicker) {
                for (int i = 0; i < CallBeacon.LIGHTS; i++) part.getChild("light" + i).visible = i < beacon.lights();
                glow(part, pose, buffers);
            }
            pose.popPose();
            if (beacon.isBroken() || flicker || ShaderCompat.isShadowPass()) return;
            // Faro: dos haces que giran, mas rapidos cuantas mas luces
            Vec3 lamp = new Vec3(0.0, 0.76, 0.0);
            Vec3 origin = beacon.getPosition(partialTick);
            halo(pose, buffers, origin, lamp, 0.7F, Vfx.REDSTONE, 0.7F);
            float turn = time * (0.12F + 0.03F * beacon.lights());
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            for (int i = 0; i < 2; i++) {
                Vec3 way = new Vec3(Mth.cos(turn + i * Mth.PI), 0.12, Mth.sin(turn + i * Mth.PI));
                Shapes.beam(pose.last(), buffer, lamp.add(way.scale(0.1)), lamp.add(way.scale(2.6)), 0.1F, 0.9F, VfxDraw.color(Vfx.REDSTONE, 0.5F), VfxDraw.color(Vfx.REDSTONE, 0.0F));
            }
        }

        @Override
        public ResourceLocation getTextureLocation(CallBeacon beacon) {
            return PigModels.TEXTURE;
        }
    }

    public static final class FlareRenderer extends EntityRenderer<Flare> {
        private final ModelPart root;

        public FlareRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(PigModels.FLARE.layer);
        }

        @Override
        public void render(Flare flare, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            float time = flare.tickCount + partialTick;
            boolean still = flare.state() == Flare.State.CAUGHT || flare.state() == Flare.State.GROUND;
            pose.pushPose();
            pose.translate(0.0F, 0.15F, 0.0F);
            if (flare.state() == Flare.State.FALLING) pose.mulPose(Axis.ZP.rotation(Mth.sin(time * 0.15F) * 0.4F));
            if (flare.state() == Flare.State.GROUND) pose.mulPose(Axis.ZP.rotation(1.5F));
            pose.scale(-1.0F, -1.0F, 1.0F);
            solid(this.root, pose, buffers, LightTexture.FULL_BRIGHT, PigModels.TEXTURE);
            glow(this.root, pose, buffers);
            pose.popPose();
            Vec3 origin = flare.getPosition(partialTick);
            Vec3 at = new Vec3(0.0, 0.3, 0.0);
            float beat = 0.9F + 0.1F * Mth.sin(time * 1.7F);
            halo(pose, buffers, origin, at, (still ? 1.6F : 4.0F) * beat, Vfx.REDSTONE, 0.6F);
            halo(pose, buffers, origin, at, 0.6F * beat, 0xFFE0D0, 0.95F);
        }

        @Override
        public ResourceLocation getTextureLocation(Flare flare) {
            return PigModels.TEXTURE;
        }
    }

    public static final class Hook extends EntityRenderer<HookShot> {
        private final ModelPart root;

        public Hook(EntityRendererProvider.Context context) {
            super(context);
            this.root = context.bakeLayer(HunterModels.HARPOON.layer);
        }

        @Override
        public boolean shouldRender(HookShot hook, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
            // La cuerda llega hasta el jugador aunque el arpon quede fuera de la vista
            return true;
        }

        @Override
        public void render(HookShot hook, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            HookShot.State state = hook.state();
            float time = hook.stateTicks + partialTick;
            Vec3 here = hook.getPosition(partialTick);
            Entity hooked = hook.hooked();
            Vec3 at = Vec3.ZERO;
            if (state == HookShot.State.TUG && hooked != null) at = hooked.getPosition(partialTick).add(0.0, 1.1, 0.0).subtract(here);
            if (state == HookShot.State.LOST && time < 8.0F && hooked != null) {
                at = hooked.getPosition(partialTick).add(Vec3.directionFromRotation(0.0F, hooked.getViewYRot(partialTick)).scale(1.4)).add(0.0, 0.8, 0.0).subtract(here);
            }
            boolean nailed = state == HookShot.State.LOST && time >= 8.0F;
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            face(pose, hook.getViewYRot(partialTick), nailed ? -70.0F : hook.getViewXRot(partialTick), 0.5F);
            pose.translate(0.0F, 0.0F, 0.85F);
            solid(this.root, pose, buffers, light, HunterModels.TEXTURE);
            pose.popPose();
            if (!(hook.getOwner() instanceof Player owner)) return;
            Vec3 hand = hand(owner, partialTick).subtract(here);
            // Cuelga al volar; con algo enganchado se tensa y cambia de color
            float tight = state == HookShot.State.FLYING || state == HookShot.State.BACK ? 0.0F : Mth.clamp(time / 4.0F, 0.0F, 1.0F);
            float shake = Math.max(0.0F, 1.0F - (hook.tickCount + partialTick - hook.tuggedAt) / 5.0F) * 0.16F + (state == HookShot.State.LOST ? 0.05F : 0.0F);
            int color = state == HookShot.State.LOST ? Vfx.REDSTONE : VfxDraw.mix(0xEFE6CF, PigCombat.ORANGE, state == HookShot.State.TUG ? 0.15F + 0.85F * hook.progress() : 0.0F);
            Vec3 tail = at.lerp(hand, 0.65 / Math.max(1.0, at.distanceTo(hand)));
            PigEffects.braid(pose.last(), buffers.getBuffer(VfxDraw.DARK), tail, hand, 0.055F, 0.5F * (1.0F - tight), shake, hook.tickCount + partialTick,
                    color, VfxDraw.mix(color, 0x3A2A18, 0.45F), 1.0F);
        }

        /** Mano derecha: en primera persona, abajo a la derecha de la pantalla. */
        private static Vec3 hand(Player owner, float partialTick) {
            Minecraft minecraft = Minecraft.getInstance();
            boolean own = owner == minecraft.cameraEntity && minecraft.options.getCameraType().isFirstPerson();
            Vec3 look = Vec3.directionFromRotation(own ? owner.getViewXRot(partialTick) : 0.0F, own ? owner.getViewYRot(partialTick) : owner.getPreciseBodyRotation(partialTick));
            Vec3 flat = Vec3.directionFromRotation(0.0F, owner.getViewYRot(partialTick));
            Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
            return own ? owner.getEyePosition(partialTick).add(look.scale(0.9)).add(right.scale(0.35)).subtract(0.0, 0.3, 0.0)
                    : owner.getPosition(partialTick).add(look.scale(0.6)).add(right.scale(0.35)).add(0.0, 1.1, 0.0);
        }

        @Override
        public ResourceLocation getTextureLocation(HookShot hook) {
            return HunterModels.TEXTURE;
        }
    }

    public static final class Nothing<T extends Entity> extends EntityRenderer<T> {
        public Nothing(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return PigModels.TEXTURE;
        }
    }

    // --- Sobre los propios mobs ---

    @SubscribeEvent
    static void onRendered(RenderLivingEvent.Post<?, ?> event) {
        if (ShaderCompat.isShadowPass()) return;
        float partialTick = event.getPartialTick();
        PoseStack pose = event.getPoseStack();
        if (event.getEntity() instanceof SpiderPig pig) {
            if (ReworkedPig.of(pig).mutantrework$has(ReworkedPig.HANGING)) {
                float time = pig.tickCount + partialTick;
                Vec3 back = new Vec3(0.0, 1.1, 0.0);
                Vec3 roof = new Vec3(Mth.sin(time * 0.03F) * 0.05, 3.6, 0.0);
                PigEffects.braid(pose.last(), event.getMultiBufferSource().getBuffer(VfxDraw.SOLID), roof, back, 0.06F, 0.0F, 0.015F, time * 0.3F, 0xFFFFFF, 0xD6D9D2, 0.9F);
            }
            return;
        }
        if (!(event.getEntity() instanceof PigHunter rider)) return;
        Vec3 origin = rider.getPosition(partialTick);
        float time = rider.tickCount + partialTick;
        if (rider.getVehicle() instanceof SpiderPig pig && ReworkedPig.of(pig).mutantrework$has(ReworkedPig.HIDING)) {
            // Lo unico que los delata: un punto rojo y su haz, que barre despacio
            float yaw = rider.getViewYRot(partialTick) + Mth.sin(time * 0.02F + rider.getId()) * 50.0F;
            Vec3 way = Vec3.directionFromRotation(30.0F + 8.0F * Mth.sin(time * 0.013F), yaw);
            Vec3 eye = new Vec3(0.0, 1.68, 0.0).add(Vec3.directionFromRotation(0.0F, rider.yBodyRot).scale(0.3));
            halo(pose, event.getMultiBufferSource(), origin, eye, 0.5, Vfx.REDSTONE, 0.75F);
            Shapes.beam(pose.last(), event.getMultiBufferSource().getBuffer(VfxDraw.SOLID), eye, eye.add(way.scale(9.0)), 0.03F, 0.05F, VfxDraw.color(Vfx.REDSTONE, 0.35F), VfxDraw.color(Vfx.REDSTONE, 0.0F));
        }
        if (rider.hasBeacon() && rider.deathTime == 0) {
            float left = rider.beaconLeft(partialTick);
            float beat = 0.5F + 0.5F * Mth.sin(time * (left < 100.0F ? 0.9F : 0.3F));
            Vec3 back = Vec3.directionFromRotation(0.0F, Mth.rotLerp(partialTick, rider.yBodyRotO, rider.yBodyRot)).scale(-0.35).add(0.0, 1.7, 0.0);
            halo(pose, event.getMultiBufferSource(), origin, back, 0.5F + 0.4F * beat, Vfx.REDSTONE, 0.6F + 0.4F * beat);
            VertexConsumer buffer = event.getMultiBufferSource().getBuffer(VfxDraw.SOLID);
            Shapes.beam(pose.last(), buffer, back, back.add(0.0, 60.0, 0.0), 0.12F, 0.2F, VfxDraw.color(Vfx.REDSTONE, 0.35F + 0.4F * beat), VfxDraw.color(Vfx.REDSTONE, 0.05F));
            Vec3 sweep = new Vec3(Mth.cos(time * 0.35F), 0.0, Mth.sin(time * 0.35F));
            Shapes.beam(pose.last(), buffer, back, back.add(sweep.scale(1.6)), 0.06F, 0.5F, VfxDraw.color(Vfx.REDSTONE, 0.5F), VfxDraw.color(Vfx.REDSTONE, 0.0F));
        }
    }
}
