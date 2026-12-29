package com.mutantrework.client.pig;

import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.pig.PigCrawler;
import com.mutantrework.pig.ReworkedPig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** Inclinacion suave del cerdo, de quien lo monta y de la camara. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class PigTilt {
    /** Con 0,45 por tick, el giro termina en unos 6 ticks. */
    private static final float SPEED = 0.45F;
    private static final Map<SpiderPig, PigTilt> ALL = new WeakHashMap<>();

    /** Orientacion completa, con su yaw. */
    private final Quaternionf turn = new Quaternionf();
    private float extent;
    private double time = -1000.0;
    private boolean active;

    // Lo que se cambia del jinete mientras se dibuja
    private static float headYaw;
    private static float headYawO;
    private static float pitch;
    private static float pitchO;
    @Nullable
    private static LivingEntity turned;

    private PigTilt() {
    }

    /** Su inclinacion ahora, o nulo si esta derecho en el suelo. */
    @Nullable
    private static PigTilt of(SpiderPig pig, float partialTick) {
        Direction surface = ReworkedPig.of(pig).mutantrework$surface();
        PigTilt tilt = ALL.get(pig);
        if (tilt == null) {
            if (surface == Direction.DOWN) return null;
            ALL.put(pig, tilt = new PigTilt());
        }
        double now = pig.level().getGameTime() + partialTick;
        double passed = now - tilt.time;
        if (passed == 0.0) return tilt.active ? tilt : null;
        tilt.time = now;
        float yaw = Mth.rotLerp(partialTick, pig.yBodyRotO, pig.yBodyRot);
        Quaternionf goal = PigCrawler.tilt(surface).rotateY(-yaw * Mth.DEG_TO_RAD);
        float extent = (float) PigCrawler.extent(pig, surface);
        // Recien visto, o parado en el suelo: sin suavizado
        if (passed < 0.0 || passed > 10.0 || !tilt.active && surface == Direction.DOWN) {
            tilt.turn.set(goal);
            tilt.extent = extent;
        } else {
            float step = 1.0F - (float) Math.exp(-SPEED * passed);
            tilt.turn.slerp(goal, step).normalize();
            tilt.extent = Mth.lerp(step, tilt.extent, extent);
        }
        tilt.active = surface != Direction.DOWN || Math.abs(tilt.turn.dot(goal)) < 0.9998F;
        return tilt.active ? tilt : null;
    }

    public static void apply(SpiderPig pig, PoseStack pose, float bodyYaw, float partialTick) {
        if (pig.deathTime > 0) return;
        PigTilt tilt = of(pig, partialTick);
        if (tilt == null) return;
        pose.mulPose(Axis.YP.rotationDegrees(bodyYaw - 180.0F));
        pose.translate(0.0F, pig.getBbHeight() * 0.5F, 0.0F);
        pose.mulPose(tilt.turn);
        pose.translate(0.0F, -tilt.extent, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity rider = event.getEntity();
        if (event.isCanceled() || !(rider.getVehicle() instanceof SpiderPig pig) || pig.deathTime > 0) return;
        float partialTick = event.getPartialTick();
        PigTilt tilt = of(pig, partialTick);
        if (tilt == null) return;
        PoseStack pose = event.getPoseStack();
        Vec3 base = pig.getPosition(partialTick).subtract(rider.getPosition(partialTick)).add(0.0, pig.getBbHeight() * 0.5, 0.0);
        double front = PigCrawler.front(pig, rider);
        float bodyYaw = Mth.rotLerp(partialTick, pig.yBodyRotO, pig.yBodyRot);
        pose.pushPose();
        pose.translate(base.x, base.y, base.z);
        pose.mulPose(tilt.turn);
        pose.translate(0.0, PigCrawler.SEAT - tilt.extent - rider.getVehicleAttachmentPoint(pig).y, front);
        pose.mulPose(Axis.YP.rotationDegrees(bodyYaw));

        // La mirada va en el mundo: se pasa a como la ve el cerdo
        Vec3 look = rider.getViewVector(partialTick);
        Vector3f local = new Quaternionf(tilt.turn).conjugate().transform(look.toVector3f());
        headYaw = rider.yHeadRot;
        headYawO = rider.yHeadRotO;
        pitch = rider.getXRot();
        pitchO = rider.xRotO;
        turned = rider;
        float yaw = (float) (Mth.atan2(-local.x, local.z) * Mth.RAD_TO_DEG);
        rider.yHeadRot = rider.yHeadRotO = bodyYaw + yaw;
        rider.setXRot((float) (-Math.asin(Mth.clamp(local.y, -1.0F, 1.0F)) * Mth.RAD_TO_DEG));
        rider.xRotO = rider.getXRot();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onRendered(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity rider = event.getEntity();
        if (turned != rider) return;
        turned = null;
        event.getPoseStack().popPose();
        rider.yHeadRot = headYaw;
        rider.yHeadRotO = headYawO;
        rider.setXRot(pitch);
        rider.xRotO = pitchO;
    }

    /** La camara de quien lo monta se inclina con el. */
    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Entity viewer = Minecraft.getInstance().getCameraEntity();
        if (viewer == null || !(viewer.getVehicle() instanceof SpiderPig pig) || !VfxConfig.PIG_CAMERA.get()) return;
        PigTilt tilt = of(pig, (float) event.getPartialTick());
        if (tilt == null) return;
        Vector3f up = tilt.turn.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vec3 look = Vec3.directionFromRotation(event.getPitch(), event.getYaw());
        Vec3 right = Vec3.directionFromRotation(0.0F, event.getYaw() + 90.0F);
        Vec3 top = right.cross(look);
        double x = up.dot(right.toVector3f());
        double y = up.dot(top.toVector3f());
        // Mirando a lo largo de la vertical del cerdo no hay inclinacion definida
        double weight = Mth.clamp((x * x + y * y - 0.02) * 6.0, 0.0, 1.0);
        event.setRoll(event.getRoll() + (float) (Mth.atan2(x, y) * Mth.RAD_TO_DEG * weight));
    }
}
