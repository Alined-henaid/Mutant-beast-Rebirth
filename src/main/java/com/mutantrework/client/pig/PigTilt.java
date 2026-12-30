package com.mutantrework.client.pig;

import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.pig.PigCrawler;
import com.mutantrework.pig.ReworkedPig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Inclinacion suave del cerdo y de quien lo monta. La camara va sobre el lomo, derecha como en el suelo; con
 * {@code vfxPigCamera} gira con el, y el raton se mide respecto a la superficie.
 */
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

    // Camara del jugador
    /** Mirada mas alta o mas baja respecto a la superficie. Justo en el polo no hay derecha. */
    private static final double STEEPEST = Math.toRadians(89.5);
    private static final Vec3 SKY = new Vec3(0.0, 1.0, 0.0);
    @Nullable
    private static SpiderPig ridden;
    private static Direction lastSurface = Direction.DOWN;
    /** Hacia donde es arriba para quien mira. */
    private static Vec3 up = SKY;
    /** Si la mirada gira con el cerdo: al doblar una esquina si, al soltarse no. */
    private static boolean carried;
    /** Ladeo que queda por quitar tras soltarse, en radianes. */
    private static double leftover;
    private static double rollTime;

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
        // De cara a la pared, el jugador mira hacia delante y no al lomo
        if (rider instanceof Player && !(rider == Minecraft.getInstance().player && VfxConfig.PIG_CAMERA.get())) look = PigCrawler.carry(look, new Vec3(0.0, 1.0, 0.0), PigCrawler.up(ReworkedPig.of(pig).mutantrework$surface()));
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
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().getCameraEntity() != player || !(player.getVehicle() instanceof SpiderPig pig)
                || pig.deathTime > 0 || !VfxConfig.PIG_CAMERA.get()) {
            if (ridden != null) ReworkedPig.of(ridden).mutantrework$setViewUp(null);
            ridden = null;
            up = SKY;
            leftover = 0.0;
            return;
        }
        float partialTick = (float) event.getPartialTick();
        PigTilt tilt = of(pig, partialTick);
        Vec3 now = tilt == null ? SKY : new Vec3(tilt.turn.transform(new Vector3f(0.0F, 1.0F, 0.0F))).normalize();
        ReworkedPig state = ReworkedPig.of(pig);
        Direction surface = state.mutantrework$surface();
        double time = pig.level().getGameTime() + partialTick;
        if (ridden != pig) {
            ridden = pig;
            lastSurface = surface;
            carried = false;
            leftover = 0.0;
            up = now;
        } else if (surface != lastSurface) {
            // Quien conduce lo sabe seguro; el de atras lo deduce
            carried = pig.getControllingPassenger() == player ? state.mutantrework$held() != null
                    : surface != Direction.DOWN || lastSurface != Direction.UP && pig.onGround();
            if (!carried) {
                leftover = roll(event.getYaw(), event.getPitch(), up);
                rollTime = time;
            }
            lastSurface = surface;
        }
        if (!carried && surface == Direction.DOWN) {
            // Suelto en el aire: sigue mirando a donde miraba y solo se endereza
            up = SKY;
            if (pig.getControllingPassenger() == player) state.mutantrework$setViewUp(up);
            leftover *= Math.exp(-SPEED * Mth.clamp(time - rollTime, 0.0, 20.0));
            rollTime = time;
            event.setRoll(event.getRoll() + (float) Math.toDegrees(leftover));
            return;
        }
        if (carried) {
            Vec3 axis = up.cross(now);
            if (axis.lengthSqr() > 1.0E-14) {
                double angle = Math.atan2(axis.length(), up.dot(now));
                axis = axis.normalize();
                float yaw = player.getYRot();
                float pitch = player.getXRot();
                look(player, rotate(direction(yaw, pitch), axis, angle), 0.0F, 0.0F);
                event.setYaw(event.getYaw() + player.getYRot() - yaw);
                event.setPitch(event.getPitch() + player.getXRot() - pitch);
            }
            // Ya colocado, la mirada vuelve a mandar
            Quaternionf goal = PigCrawler.tilt(surface);
            if (now.dot(new Vec3(goal.transform(new Vector3f(0.0F, 1.0F, 0.0F)))) > 0.999999) {
                carried = false;
                state.mutantrework$setHeld(null, 0);
                leftover = roll(event.getYaw(), event.getPitch(), now);
                rollTime = time;
            }
        }
        up = now;
        state.mutantrework$setViewUp(pig.getControllingPassenger() == player ? up : null);
        if (up != SKY) event.setRoll(event.getRoll() + (float) Math.toDegrees(roll(event.getYaw(), event.getPitch(), up)));
    }

    /** El juego lo mide donde estarian sus ojos de pie, que cerca del techo caen dentro del bloque. */
    @SubscribeEvent
    static void onBlockScreen(RenderBlockScreenEffectEvent event) {
        if (event.getOverlayType() == RenderBlockScreenEffectEvent.OverlayType.BLOCK && event.getPlayer().getVehicle() instanceof SpiderPig pig
                && pig.deathTime <= 0 && of(pig, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true)) != null) event.setCanceled(true);
    }

    /**
     * El raton, medido respecto a la superficie.
     *
     * @return si ya ha girado y el giro normal sobra
     */
    public static boolean turn(LocalPlayer player, double yaw, double pitch) {
        if (up == SKY || ridden == null || player.getVehicle() != ridden) return false;
        float right = (float) yaw * 0.15F;
        float down = (float) pitch * 0.15F;
        Vec3 look = direction(player.getYRot(), player.getXRot());
        double high = Mth.clamp(look.dot(up), -1.0, 1.0);
        Vec3 flat = look.subtract(up.scale(high));
        if (flat.lengthSqr() < 1.0E-8) return false;
        flat = rotate(flat.normalize(), up, -Math.toRadians(right));
        double angle = Mth.clamp(Math.asin(high) - Math.toRadians(down), -STEEPEST, STEEPEST);
        look(player, flat.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))), right, down);
        return true;
    }

    /** Ojos de quien lo monta, siguiendo al cerdo mientras gira. Nulo si van donde siempre. */
    @Nullable
    public static Vec3 eye(Entity rider, float partialTick) {
        if (!(rider instanceof Player) || !(rider.getVehicle() instanceof SpiderPig pig) || pig.deathTime > 0) return null;
        PigTilt tilt = of(pig, partialTick);
        if (tilt == null) return null;
        double height = PigCrawler.SEAT - tilt.extent - rider.getVehicleAttachmentPoint(pig).y + rider.getEyeHeight();
        Vector3f way = tilt.turn.transform(new Vector3f(0.0F, (float) height, (float) PigCrawler.front(pig, rider)));
        Vec3 middle = pig.getPosition(partialTick).add(0.0, pig.getBbHeight() * 0.5, 0.0);
        return PigCrawler.clear(rider, middle, middle.add(way.x, way.y, way.z));
    }

    /** @param right cuanto de ese giro es del raton: el resto no debe sacudir la mano */
    private static void look(LocalPlayer player, Vec3 look, float right, float down) {
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        if (flat > 1.0E-6) yaw += Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-look.x, look.z)) - yaw);
        float newPitch = (float) -Math.toDegrees(Math.atan2(look.y, flat));
        float yawJump = yaw - player.getYRot() - right;
        float pitchJump = newPitch - pitch - down;
        player.yBob += yawJump;
        player.yBobO += yawJump;
        player.xBob += pitchJump;
        player.xBobO += pitchJump;
        player.setYRot(yaw);
        player.setXRot(newPitch);
        player.yRotO = yaw;
        player.xRotO = newPitch;
    }

    /** Ladeo con el que {@code up} queda hacia arriba en la pantalla. */
    private static double roll(float yaw, float pitch, Vec3 up) {
        Vec3 look = direction(yaw, pitch);
        Vec3 right = direction(yaw + 90.0F, 0.0F);
        double x = up.dot(right);
        double y = up.dot(right.cross(look));
        return x * x + y * y < 1.0E-8 ? 0.0 : Math.atan2(x, y);
    }

    /** Como la del juego, pero sin su tabla de senos: aqui el error se acumularia. */
    private static Vec3 direction(float yaw, float pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    private static Vec3 rotate(Vec3 v, Vec3 axis, double angle) {
        double cos = Math.cos(angle);
        return v.scale(cos).add(axis.cross(v).scale(Math.sin(angle))).add(axis.scale(axis.dot(v) * (1.0 - cos)));
    }
}
