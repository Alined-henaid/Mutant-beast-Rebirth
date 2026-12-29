package com.mutantrework.client.vfx;

import com.mutantrework.MutantRework;
import com.mutantrework.client.enderman.EndermanOverlay;
import com.mutantrework.client.enderman.EndermanSenses;
import com.mutantrework.entity.ZombieRock;
import com.mutantrework.vfx.ModParticles;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxParticleOptions;
import com.mutantrework.vfx.VfxPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.world.entity.projectile.MutantArrow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Lista de efectos activos: los crea, actualiza y dibuja. Todo ocurre en el hilo del cliente. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class VfxManager {
    private static final int MAX_EFFECTS = 64;
    private static final double DUST_RANGE_SQR = 48.0 * 48.0;

    private static final List<VfxEffect> EFFECTS = new ArrayList<>();
    /** Creados durante el tick: se suman al acabar, para no modificar la lista mientras se recorre. */
    private static final List<VfxEffect> PENDING = new ArrayList<>();
    @Nullable
    private static ClientLevel level;
    private static boolean ticking;

    private VfxManager() {
    }

    public static void accept(VfxPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        syncLevel(level);
        Vec3 pos = payload.pos();
        float size = payload.size();
        int color = payload.color();
        Entity entity = payload.entityId() < 0 ? null : level.getEntity(payload.entityId());
        switch (payload.vfx()) {
            case WARNING -> add(new GroundEffects.Warning(level, pos, size, color, payload.duration(), entity));
            case WARNING_LANE -> {
                if (entity != null) add(new GroundEffects.Lane(level, entity, size, color, payload.duration()));
            }
            case SHOCKWAVE -> {
                add(new GroundEffects.Ring(level, pos, size, color, payload.duration(), 4));
                add(new GroundEffects.Crack(level, pos, size * 0.7F, color, 60, 4));
                BurstEffects.debris(level, pos.add(0.0, 0.1, 0.0), (int) (size * 5.0F), size * 0.35, 0.35);
                BurstEffects.smoke(level, pos.add(0.0, 0.1, 0.0), (int) (size * 2.5F), size * 0.5, 1.5F, 0.04);
                ScreenShake.add(pos, size * 0.45F, size * 6.0F, 12);
                if (payload.dir().lengthSqr() > 1.0E-4) {
                    int length = payload.dir().length() > 1.5 ? Mth.floor(payload.dir().length() + 0.5) : 6;
                    add(new BurstEffects.WaveFront(level, pos, payload.dir().normalize(), length, color));
                }
            }
            case CRACK -> add(new GroundEffects.Crack(level, pos, size, color, 60, 4));
            case BLAST -> {
                add(new BurstEffects.Blast(level, pos, size, color));
                ScreenShake.add(pos, size * 0.5F, size * 7.0F, 12 + (int) (size * 1.5F));
            }
            case IMPLOSION -> add(new BurstEffects.Implosion(level, pos, entity, size, color, payload.duration()));
            case SMOKE_BURST -> BurstEffects.smoke(level, pos, (int) (size * 4.0F), size * 0.5, 1.3F, 0.06);
            case TRAIL -> {
                if (entity != null) addTrail(level, entity, size, color);
            }
            case FIRE_CRACK -> {
                if (payload.dir().lengthSqr() > 1.0E-4) {
                    add(new FireEffects.Fissure(level, pos, payload.dir(), size, color, payload.duration()));
                }
            }
            case SLASH -> {
                if (payload.dir().lengthSqr() > 1.0E-4) {
                    add(new FireEffects.Slash(level, pos, payload.dir().normalize(), size, color, payload.duration()));
                }
            }
            case FORGE -> FireEffects.forge(level, pos, size, color);
            case ROAR -> {
                if (entity != null) add(new FireEffects.Roar(level, entity, size, color, payload.duration()));
            }
            case MUZZLE -> HunterEffects.muzzle(level, pos, payload.dir(), size, color);
            case CLOAK -> HunterEffects.cloak(level, pos, size, color, payload.duration() == 2);
            case STUN -> HunterEffects.stun(level, pos, size, color, payload.duration());
            case SONIC -> {
                if (payload.dir().lengthSqr() > 1.0E-4) {
                    add(new HunterEffects.Sonic(level, pos, payload.dir(), size, color, payload.duration()));
                }
            }
            case BURROW -> HunterEffects.burrow(level, pos, size, color);
            case DASH -> {
                if (entity != null) add(new HunterEffects.Dash(level, entity, size, color, payload.duration()));
            }
            case ELECTRIC -> {
                if (entity != null) add(new HunterEffects.Arcs(level, entity, size, color, payload.duration()));
            }
            case MARK -> add(new CreeperEffects.Mark(level, pos, size, color, payload.duration(), entity, VfxDraw.MARK));
            case CIRCUIT -> add(new CreeperEffects.Mark(level, pos, size, color, payload.duration(), entity, VfxDraw.CIRCUIT));
            case CROSSHAIR -> add(new CreeperEffects.Mark(level, pos, size, color, payload.duration(), entity, VfxDraw.CROSSHAIR));
            case LINE -> {
                if (payload.dir().horizontalDistanceSqr() > 1.0E-4) {
                    add(new CreeperEffects.Line(level, pos, payload.dir(), size, color, payload.duration(), entity));
                }
            }
            case SHELL -> add(new CreeperEffects.Shell(level, pos, size, color, payload.duration()));
            case PLATE_HIT -> CreeperEffects.plateHit(level, pos, payload.dir(), size, color, payload.duration());
            case PART -> add(new PartEffect(level, pos, payload.dir(), Math.round(size), payload.duration()));
            case PIERCE -> CreeperEffects.pierce(level, pos, payload.dir(), size, color, payload.duration());
            case FIZZLE -> CreeperEffects.fizzle(level, pos);
            case SIGHT_LINE -> {
                if (entity != null) add(new CreeperEffects.SightLine(level, entity, (int) payload.dir().x, size, color, payload.duration()));
            }
            case SCORCH -> CreeperEffects.scorch(level, pos, payload.dir(), size, color, payload.duration());
            case SPLAT -> CreeperEffects.splat(level, pos, size, payload.duration() == 2);
            case CONE -> CreeperEffects.cone(level, pos, payload.dir(), size, color, payload.duration());
            case LAUNCH -> CreeperEffects.launch(level, pos, size, color, payload.duration());
            case ARC -> add(new CreeperEffects.Arc(level, pos, payload.dir(), size, color, payload.duration()));
            case SHATTER -> CreeperEffects.shatter(level, pos, size, color);
            case CLASH -> CreeperEffects.clash(level, pos, size, color, payload.duration());
            case NOVA -> add(new CreeperEffects.Nova(level, pos, size, color, payload.duration()));
            case PORTAL -> add(new EndermanEffects.Portal(level, pos, payload.dir(), size, color, payload.duration()));
            case RETURN_PORTAL -> EndermanEffects.returned(level, pos, payload.dir(), size, color, payload.duration(), entity);
            case LAVA_SPLASH -> EndermanEffects.lava(level, pos, payload.dir(), size, color, payload.duration());
            case VOID_CRACK -> EndermanEffects.crack(level, pos, payload.dir(), size, payload.duration());
            case PIXELS -> add(new EndermanEffects.Pixels(level, pos, size, color, payload.duration()));
            case CUT -> EndermanEffects.cut(level, pos, size, color, payload.duration());
            case SHIELD_CRACK -> EndermanEffects.shield(level, pos, payload.dir(), size, color, payload.duration(), entity);
            case RIPPLE -> EndermanEffects.ripple(level, pos, payload.dir(), size, color, payload.duration());
            case KINESIS_CHARGE -> {
                if (entity != null) add(new EndermanEffects.Charge(level, entity, (int) payload.dir().x, size, color, payload.duration()));
            }
            case KINESIS_BEAM -> EndermanEffects.beam(level, pos, payload.dir(), size, color, payload.duration());
            case KINESIS_FREE -> EndermanEffects.free(level, pos, size, color, payload.duration());
            case ROAR_WAVE -> {
                EndermanEffects.wave(level, pos, size, color, payload.duration());
                EndermanSenses.wave(pos);
            }
            case TUNNEL -> {
                add(new EndermanEffects.Pixels(level, pos.add(0.0, 1.0, 0.0), 1.0F, color, 16));
                if (entity == Minecraft.getInstance().player) EndermanOverlay.tunnel(payload.duration());
            }
            case RIFT_CLOSE -> EndermanEffects.riftClose(level, pos, size, color, payload.duration());
            case FORCE -> EndermanEffects.force(level, pos, size, color, payload.duration(), entity);
            case CRYSTAL -> add(new EndermanEffects.Crystal(level, pos, payload.dir(), color, payload.duration()));
            case CLAWS -> {
                if (entity != null) add(new PigEffects.Claws(level, entity, color, payload.duration()));
            }
            case HUNT_MARK -> {
                if (entity != null) add(new PigEffects.HuntMark(level, entity, size, color, payload.duration()));
            }
            case THREADS -> {
                if (entity != null) add(new PigEffects.Threads(level, entity, (int) payload.dir().x, payload.dir().y > 0.5, size, color, payload.duration()));
            }
            case THREADS_BURN -> {
                if (entity != null) PigEffects.Threads.burn(entity);
            }
            case SILK_CUT -> PigEffects.silkCut(level, pos, payload.dir(), color, payload.duration());
            case SILK -> {
                if (entity != null) add(new PigEffects.Pull(level, entity, (int) payload.dir().x, size, payload.duration()));
            }
            case SPIKE -> {
                add(new PigEffects.Spike(level, pos, payload.dir(), size, payload.duration()));
                BurstEffects.debris(level, pos.add(0.0, 0.1, 0.0), 6, 0.3, 0.3);
                PigEffects.chips(level, pos.add(0.0, 0.4, 0.0), 0.4F, color, 5);
            }
            case SWEEP -> PigEffects.sweep(level, pos, size, color, payload.duration());
            case HOOK -> PigEffects.hook(level, pos, payload.dir(), size, color, payload.duration());
            case PEBBLES -> PigEffects.pebbles(level, pos, payload.dir(), size, color, payload.duration());
            case DIZZY -> {
                if (entity != null) add(new PigEffects.Dizzy(level, entity, size, color, payload.duration()));
            }
            case SADDLE_BREAK -> PigEffects.saddleBreak(level, pos, payload.dir());
            case MOUND -> PigEffects.mound(level, pos, size, payload.duration());
            case SPIRAL -> {
                if (entity != null) add(new PigEffects.Spiral(level, entity, size, color, payload.duration()));
            }
            case HEARTS -> {
                add(new PigEffects.Hearts(level, pos, size, color, payload.duration()));
                PigEffects.chips(level, pos.add(0.0, -0.5, 0.0), 0.25F, 0xD98A7A, 8);
            }
            case LOOT_BEAM -> {
                if (entity != null) add(new PigEffects.LootBeam(level, entity, size, color, payload.duration()));
            }
            case VENOM -> {
                add(new PigEffects.Venom(level, pos, size, color, payload.duration()));
                CreeperEffects.sparks(level, pos.add(0.0, 0.2, 0.0), new Vec3(0.0, 1.0, 0.0), 14, 0.25, color);
            }
            case BOUNCE -> PigEffects.bounce(level, pos, payload.dir(), size, color, payload.duration());
            case SPARKS -> CreeperEffects.sparks(level, pos, payload.dir(), payload.duration(), size, color);
            case CHIPS -> PigEffects.chips(level, pos, size, color, payload.duration());
            case KICK -> PigEffects.kick(level, pos, size, color, payload.duration());
            case FLARE_BURST -> PigEffects.flareBurst(level, pos, size, color, payload.duration());
            case FLARE_GRIP -> {
                if (payload.dir().lengthSqr() > 1.0E-4) add(new PigEffects.Grip(level, pos, payload.dir(), color, payload.duration()));
            }
            case BEACON_CUT -> {
                add(new PigEffects.BeaconCut(level, pos, size, color, payload.duration()));
                CreeperEffects.fizzle(level, pos);
            }
            case HOWL -> PigEffects.howl(level, pos, payload.dir(), size, color, payload.duration());
            case ICE_SPIKES -> add(new IceEffects.Spikes(level, pos, payload.dir(), size, color, payload.duration()));
            case FROST_BREATH -> add(new IceEffects.Breath(level, pos, payload.dir(), size, color, payload.duration()));
            case ICE_SHATTER -> IceEffects.shatter(level, pos, size, color, payload.duration());
            case SHAKE -> ScreenShake.add(pos, size * 0.5F, size * 8.0F, payload.duration());
        }
    }

    static void add(VfxEffect effect) {
        if (!effect.isWarning() && minimal()) return;
        if (EFFECTS.size() + PENDING.size() >= MAX_EFFECTS) {
            if (!effect.isWarning() || !removeDecoration()) return;
        }
        PENDING.add(effect);
    }

    private static boolean removeDecoration() {
        // Puede llamarse mientras se recorre EFFECTS, asi que ahi solo se quita desde PENDING o fuera del tick
        for (List<VfxEffect> list : ticking ? List.of(PENDING) : List.of(PENDING, EFFECTS)) {
            for (int i = 0; i < list.size(); i++) {
                if (!list.get(i).isWarning()) {
                    list.remove(i);
                    return true;
                }
            }
        }
        return false;
    }

    /** Efecto activo de esa clase que cumpla la condicion. */
    @Nullable
    static <T extends VfxEffect> T find(Class<T> type, Predicate<T> test) {
        for (List<VfxEffect> list : List.of(EFFECTS, PENDING)) {
            for (VfxEffect effect : list) {
                if (type.isInstance(effect) && test.test(type.cast(effect))) return type.cast(effect);
            }
        }
        return null;
    }

    static void addTrail(ClientLevel level, Entity entity, float width, int color) {
        if (!VfxConfig.TRAILS.get()) return;
        for (VfxEffect effect : EFFECTS) {
            if (effect instanceof TrailEffect trail && trail.follows(entity)) return;
        }
        add(new TrailEffect(level, entity, width, color));
    }

    /** Vacia todo al cambiar de mundo o dimension. */
    private static void syncLevel(@Nullable ClientLevel current) {
        if (level == current) return;
        level = current;
        EFFECTS.clear();
        PENDING.clear();
        ScreenShake.clear();
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        syncLevel(minecraft.level);
        if (minecraft.level == null || minecraft.isPaused()) return;
        ScreenShake.tick();
        ticking = true;
        EFFECTS.removeIf(effect -> !effect.tick());
        ticking = false;
        EFFECTS.addAll(PENDING);
        PENDING.clear();
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        // Las particulas aditivas dejan cambiada la mezcla de color
        RenderSystem.defaultBlendFunc();
        if (EFFECTS.isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (VfxEffect effect : EFFECTS) {
            AABB bounds = effect.bounds();
            if (bounds != null && event.getFrustum().isVisible(bounds)) effect.render(pose, buffers, camera, partialTick);
        }
        buffers.endLastBatch();
    }

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        ScreenShake.apply(event);
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        Entity entity = event.getEntity();
        if (entity instanceof MutantArrow) {
            syncLevel(level);
            addTrail(level, entity, 0.35F, Vfx.SKELETON);
        } else if (entity instanceof ZombieRock) {
            syncLevel(level);
            addTrail(level, entity, 0.9F, Vfx.DUST);
        } else if (entity instanceof Trailed) {
            syncLevel(level);
            addTrail(level, entity, 0.0F, 0);
        }
    }

    // --- Particulas ---

    private static boolean minimal() {
        return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
    }

    /** Ajusta una cantidad a la calidad elegida y a la opcion de particulas de Minecraft. */
    static int amount(float base) {
        if (minimal()) return 0;
        float scaled = base * VfxConfig.QUALITY.get().particles;
        if (Minecraft.getInstance().options.particles().get() == ParticleStatus.DECREASED) scaled *= 0.5F;
        return Mth.floor(scaled + (level == null ? 0.5F : level.random.nextFloat()));
    }

    static void smoke(Vec3 pos, double dx, double dy, double dz, int color, float size, int life) {
        if (VfxConfig.SMOKE.get() && isNear(pos)) spawn(ModParticles.SMOKE, pos, dx, dy, dz, color, size, life);
    }

    static void debris(Vec3 pos, double dx, double dy, double dz, int color, float size, int life) {
        if (isNear(pos)) spawn(ModParticles.DEBRIS, pos, dx, dy, dz, color, size, life);
    }

    static void spark(Vec3 pos, double dx, double dy, double dz, int color, float size, int life) {
        spawn(ModParticles.SPARK, pos, dx, dy, dz, color, size, life);
    }

    static void glow(Vec3 pos, Vec3 motion, int color, float size, int life) {
        spawn(ModParticles.GLOW, pos, motion.x, motion.y, motion.z, color, size, life);
    }

    private static boolean isNear(Vec3 pos) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pos) < DUST_RANGE_SQR;
    }

    private static void spawn(Supplier<? extends ParticleType<VfxParticleOptions>> type, Vec3 pos,
                              double dx, double dy, double dz, int color, float size, int life) {
        if (minimal()) return;
        Minecraft.getInstance().particleEngine.createParticle(new VfxParticleOptions(type.get(), color, size, life),
                pos.x, pos.y, pos.z, dx, dy, dz);
    }
}
