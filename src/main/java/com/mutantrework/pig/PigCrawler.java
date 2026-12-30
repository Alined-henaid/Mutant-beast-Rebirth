package com.mutantrework.pig;

import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Andar por paredes y techos. {@code surface} es el lado en que esta el bloque que pisa.
 * Su yaw se mide siempre como si estuviera en el suelo; {@link #tilt} lo lleva a la superficie.
 */
public final class PigCrawler {
    /** Altura del asiento sobre lo que pisa. */
    public static final double SEAT = 1.1;
    /** Lo que sube de un paso quien lo conduce, tambien por paredes y techos. */
    public static final float STEP = 1.1F;
    /** Lo que conserva de velocidad en cada tick sobre un bloque normal, igual que en el suelo. */
    private static final double GRIP = 0.546;
    private static final Vec3 SKY = new Vec3(0.0, 1.0, 0.0);
    private static final double STICK = 0.12;
    private static final double REACH = 0.3;

    private PigCrawler() {
    }

    /** Giro que lleva el suelo a esa superficie. */
    public static Quaternionf tilt(Direction surface) {
        float half = Mth.HALF_PI;
        return switch (surface) {
            case DOWN -> new Quaternionf();
            case UP -> new Quaternionf().rotationX(Mth.PI);
            case NORTH -> new Quaternionf().rotationX(half);
            case SOUTH -> new Quaternionf().rotationX(-half);
            case WEST -> new Quaternionf().rotationZ(-half);
            case EAST -> new Quaternionf().rotationZ(half);
        };
    }

    /** Vector hacia fuera de la superficie. */
    public static Vec3 up(Direction surface) {
        return Vec3.atLowerCornerOf(surface.getOpposite().getNormal());
    }

    /** Hacia donde mira en el mundo con ese yaw. */
    public static Vec3 forward(Direction surface, float yaw) {
        Vec3 flat = Vec3.directionFromRotation(0.0F, yaw);
        Vector3f way = tilt(surface).transform(new Vector3f((float) flat.x, 0.0F, (float) flat.z));
        return new Vec3(way.x, way.y, way.z);
    }

    /** Yaw con el que mira hacia {@code way}, que debe ir por la superficie. */
    private static float yaw(Direction surface, Vec3 way) {
        Vector3f flat = tilt(surface).conjugate().transform(way.toVector3f());
        return (float) (Mth.atan2(-flat.x, flat.z) * Mth.RAD_TO_DEG);
    }

    /** Del centro de su caja a la superficie. */
    public static double extent(SpiderPig pig, Direction surface) {
        return 0.5 * (surface.getAxis() == Direction.Axis.Y ? pig.getBbHeight() : pig.getBbWidth());
    }

    /** Si hay bloque a ese lado. */
    public static boolean isSupported(SpiderPig pig, Direction surface) {
        AABB box = pig.getBoundingBox();
        Vec3 way = Vec3.atLowerCornerOf(surface.getNormal());
        // Mas estrecha a lo ancho, para no apoyarse en la pared de al lado
        AABB probe = box.deflate(way.x == 0.0 ? 0.1 : 0.0, way.y == 0.0 ? 0.1 : 0.0, way.z == 0.0 ? 0.1 : 0.0).move(way.scale(REACH));
        return !pig.level().noCollision(pig, probe);
    }

    /**
     * Un tick de movimiento. En el suelo solo mira si toca subirse a una pared.
     *
     * @param wish hacia donde quiere ir en el mundo, con largo de 0 a 1
     * @return si ya se ha movido y el movimiento normal sobra
     */
    public static boolean crawl(SpiderPig pig, Vec3 wish) {
        ReworkedPig state = ReworkedPig.of(pig);
        Direction surface = state.mutantrework$surface();
        if (surface == Direction.DOWN) {
            Direction wall = wall(pig, wish);
            if (wall == null) return false;
            turn(pig, state, surface, wall, up(surface), wish);
            return true;
        }
        if (pig.isInWater() || pig.isInLava()) {
            state.mutantrework$setSurface(Direction.DOWN);
            return false;
        }
        pig.resetFallDistance();
        Vec3 up = up(surface);
        Vec3 way = wish.subtract(up.scale(wish.dot(up)));
        double length = way.length();
        boolean driven = isDriven(pig);
        // Mira a donde mira quien lo conduce, igual que en el suelo
        if (driven && state.mutantrework$viewUp() != null && pig.getControllingPassenger() instanceof Player rider) aim(pig, yaw(surface, tiltedAhead(pig, rider)));
        else if (driven && state.mutantrework$held() == null && pig.getControllingPassenger() instanceof Player rider)
            aim(pig, Mth.approachDegrees(pig.getYRot(), yaw(surface, carry(ahead(rider), SKY, up)), 30.0F));
        double speed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED) * (driven ? 1.0 : 0.9);
        Vec3 step = Vec3.ZERO;
        if (length > 0.05) {
            step = way.scale(speed * Math.min(1.0, length) / length);
            if (!driven) aim(pig, Mth.approachDegrees(pig.getYRot(), yaw(surface, way), 18.0F));
        }
        Vec3 glide = pig.getDeltaMovement().scale(driven ? GRIP : 0.5);
        glide = glide.subtract(up.scale(glide.dot(up))).add(step.scale(driven ? 1.0 : 0.5));
        Vec3 before = pig.position();
        pig.move(MoverType.SELF, glide.subtract(up.scale(STICK)));
        Vec3 moved = pig.position().subtract(before);
        pig.setDeltaMovement(glide);
        pig.calculateEntityAnimation(true);

        if (driven && length > 0.05 && stepUp(pig, surface, before, glide, moved)) return true;
        if (length > 0.05) {
            Direction ahead = Direction.getNearest(way.x, way.y, way.z);
            Vec3 axis = Vec3.atLowerCornerOf(ahead.getNormal());
            double wanted = glide.dot(axis);
            // Rincon: lo que tiene delante pasa a ser su suelo
            if (wanted > 0.02 && moved.dot(axis) < wanted * 0.3 && isSupported(pig, ahead)) {
                turn(pig, state, surface, ahead, up, wish);
                return true;
            }
        }
        if (isSupported(pig, surface)) return true;
        if (driven) {
            // En el filo de un saliente la caja aun se apoya, aunque la prueba estrecha ya no lo vea
            if (!pig.level().noCollision(pig, pig.getBoundingBox().deflate(1.0E-3).move(up.scale(-REACH)))) return true;
            // Un escalon hacia abajo tampoco es una esquina
            Vec3 edge = pig.position();
            pig.move(MoverType.SELF, up.scale(-STEP));
            if (isSupported(pig, surface)) return true;
            pig.setPos(edge);
        }
        // Esquina: se paso del borde y sigue por la otra cara
        Vec3 last = glide.lengthSqr() > 1.0E-6 ? glide : forward(surface, pig.getYRot());
        Direction next = Direction.getNearest(last.x, last.y, last.z).getOpposite();
        if (next.getAxis() != surface.getAxis()) {
            Vec3 old = pig.position();
            pig.move(MoverType.SELF, up.scale(-0.75));
            pig.move(MoverType.SELF, up(next).scale(-0.4));
            if (isSupported(pig, next)) {
                turn(pig, state, surface, next, up.scale(-1.0), wish);
                return true;
            }
            pig.setPos(old);
        }
        drop(pig);
        return true;
    }

    /** Sube a un saliente de un bloque en vez de tomarlo por otra pared. */
    private static boolean stepUp(SpiderPig pig, Direction surface, Vec3 before, Vec3 glide, Vec3 moved) {
        Vec3 up = up(surface);
        Vec3 missing = glide.subtract(moved.subtract(up.scale(moved.dot(up))));
        if (missing.lengthSqr() < 4.0E-4) return false;
        Vec3 after = pig.position();
        AABB high = pig.getBoundingBox().move(before.subtract(after)).move(up.scale(STEP));
        if (!pig.level().noCollision(pig, high)) return false;
        // En diagonal puede que solo un lado este libre
        for (Vec3 way : new Vec3[]{glide, missing}) {
            if (!pig.level().noCollision(pig, high.expandTowards(way))) continue;
            pig.setPos(before.add(up.scale(STEP)).add(way));
            pig.move(MoverType.SELF, up.scale(-STEP));
            if (isSupported(pig, surface)) return true;
            pig.setPos(after);
        }
        return false;
    }

    /** Se suelta y cae. */
    public static void drop(SpiderPig pig) {
        ReworkedPig state = ReworkedPig.of(pig);
        Direction surface = state.mutantrework$surface();
        if (surface == Direction.DOWN) return;
        Vec3 way = forward(surface, pig.getYRot());
        state.mutantrework$setHeld(null, 0);
        state.mutantrework$setSurface(Direction.DOWN);
        if (way.horizontalDistanceSqr() > 0.01) face(pig, yaw(Direction.DOWN, new Vec3(way.x, 0.0, way.z)));
        pig.setDeltaMovement(pig.getDeltaMovement().add(up(surface).scale(0.15)));
    }

    /**
     * @param heading hacia donde sigue mirando, ya en la superficie nueva
     * @param wish    hacia donde iba por la vieja
     */
    private static void turn(SpiderPig pig, ReworkedPig state, Direction from, Direction to, Vec3 heading, Vec3 wish) {
        boolean driven = isDriven(pig);
        Vec3 way = carry(wish, up(from), up(to));
        way = way.subtract(up(to).scale(way.dot(up(to))));
        if (driven && way.lengthSqr() > 1.0E-6 && pig.getControllingPassenger() instanceof Player rider) state.mutantrework$setHeld(way.normalize(), keys(rider));
        state.mutantrework$setSurface(to);
        face(pig, yaw(to, driven ? carry(forward(from, pig.getYRot()), up(from), up(to)) : heading));
        pig.setDeltaMovement(heading.scale(from == Direction.DOWN ? 0.15 : 0.08));
        pig.getNavigation().stop();
    }

    private static void aim(SpiderPig pig, float yaw) {
        pig.setYRot(pig.getYRot() + Mth.wrapDegrees(yaw - pig.getYRot()));
        pig.yBodyRot = pig.getYRot();
        pig.yHeadRot = pig.getYRot();
    }

    /** {@code v} con el giro mas corto que lleva {@code from} a {@code to}. */
    public static Vec3 carry(Vec3 v, Vec3 from, Vec3 to) {
        Vec3 axis = from.cross(to);
        double sin = axis.length();
        if (sin < 1.0E-6) return v;
        axis = axis.scale(1.0 / sin);
        double cos = from.dot(to);
        return v.scale(cos).add(axis.cross(v).scale(sin)).add(axis.scale(axis.dot(v) * (1.0 - cos)));
    }

    /** Adelante en la camara de quien lo conduce, que siempre esta derecha. */
    private static Vec3 ahead(LivingEntity rider) {
        return Vec3.directionFromRotation(0.0F, rider.getYRot());
    }

    /** Lo mismo con la camara girada con el cerdo: su mirada sobre la superficie, como quedara al terminar de girar. */
    private static Vec3 tiltedAhead(SpiderPig pig, LivingEntity rider) {
        ReworkedPig state = ReworkedPig.of(pig);
        Direction surface = state.mutantrework$surface();
        Vec3 up = up(surface);
        Vec3 view = state.mutantrework$viewUp();
        if (view == null || surface == Direction.DOWN && view.y > 0.9999) return ahead(rider);
        Vec3 look = carry(rider.getLookAngle(), view, up);
        Vec3 ahead = look.subtract(up.scale(look.dot(up)));
        return ahead.lengthSqr() < 1.0E-6 ? forward(surface, pig.getYRot()) : ahead.normalize();
    }

    /** Las teclas de direccion que pulsa. */
    private static int keys(LivingEntity rider) {
        return 3 * (Math.abs(rider.zza) < 0.01F ? 0 : (int) Math.signum(rider.zza)) + (Math.abs(rider.xxa) < 0.01F ? 0 : (int) Math.signum(rider.xxa));
    }

    /** Yaw de quien lo conduce por el suelo: el que lleva sus teclas por el rumbo que traia de la pared, si aun lo sigue. */
    public static float groundYaw(SpiderPig pig, Player rider, float yaw) {
        ReworkedPig state = ReworkedPig.of(pig);
        Vec3 view = state.mutantrework$viewUp();
        if (view != null) return view.y > 0.9999 || state.mutantrework$surface() != Direction.DOWN ? yaw : yaw(Direction.DOWN, tiltedAhead(pig, rider));
        Vec3 held = state.mutantrework$held();
        if (held == null || state.mutantrework$surface() != Direction.DOWN || keys(rider) == 0) return yaw;
        return yaw(Direction.DOWN, held) - yaw(Direction.DOWN, new Vec3(rider.xxa * 0.8, 0.0, rider.zza * 0.6));
    }

    /** Hacia donde salta desde una pared o un techo. Mirando al bloque, a lo largo de el. */
    public static Vec3 leap(Player rider, Direction surface) {
        Vec3 look = rider.getLookAngle();
        Vec3 up = up(surface);
        double out = look.dot(up);
        if (out >= 0.0) return look;
        return surface == Direction.UP ? look.subtract(up.scale(out)) : carry(look, SKY, up);
    }

    private static void face(SpiderPig pig, float yaw) {
        pig.setYRot(yaw);
        pig.yRotO = yaw;
        pig.yBodyRot = pig.yBodyRotO = yaw;
        pig.yHeadRot = pig.yHeadRotO = yaw;
    }

    /** Pared contra la que empuja, si sigue por encima de lo que puede subir de un paso. */
    private static Direction wall(SpiderPig pig, Vec3 wish) {
        if (!pig.horizontalCollision || wish.horizontalDistanceSqr() < 0.04 || pig.isInWater()) return null;
        Direction ahead = Direction.getNearest(wish.x, 0.0, wish.z);
        Vec3 way = Vec3.atLowerCornerOf(ahead.getNormal()).scale(REACH);
        if (!isSupported(pig, ahead)) return null;
        AABB high = pig.getBoundingBox().move(way.x, 1.6, way.z);
        return pig.level().noCollision(pig, high) ? null : ahead;
    }

    /**
     * Hacia donde quiere ir quien lo monta. Las teclas valen lo mismo que en el suelo: adelante es hacia donde mira la camara y,
     * de cara a una pared, hacia arriba. Tras una esquina sigue el rumbo que traia hasta que cambie de teclas o mire hacia alli:
     * si no, del techo volveria a la pared que tiene delante.
     */
    public static Vec3 wish(SpiderPig pig, LivingEntity rider) {
        ReworkedPig state = ReworkedPig.of(pig);
        int keys = keys(rider);
        if (state.mutantrework$viewUp() != null) {
            if (keys == 0) return Vec3.ZERO;
            Vec3 ahead = tiltedAhead(pig, rider);
            return ahead.scale(rider.zza * 0.6).add(up(state.mutantrework$surface()).cross(ahead).scale(rider.xxa * 0.8));
        }
        if (keys == 0) {
            state.mutantrework$setHeld(null, 0);
            return Vec3.ZERO;
        }
        // Las mismas proporciones que usa el original en el suelo
        Vec3 ahead = ahead(rider);
        Vec3 way = carry(ahead.scale(rider.zza * 0.6).add(SKY.cross(ahead).scale(rider.xxa * 0.8)), SKY, up(state.mutantrework$surface()));
        Vec3 held = state.mutantrework$held();
        if (held == null) return way;
        double length = way.length();
        if (keys == state.mutantrework$heldKeys() && way.dot(held) < 0.1 * length) return held.scale(length);
        state.mutantrework$setHeld(null, 0);
        return way;
    }

    /** Ojos del jugador que lo monta por una pared o un techo: sobre el lomo, no sobre sus pies. {@code eye} si va derecho. */
    public static Vec3 riderEye(Player rider, SpiderPig pig, Vec3 eye) {
        Direction surface = ReworkedPig.of(pig).mutantrework$surface();
        if (surface == Direction.DOWN || !pig.isAlive()) return eye;
        double half = rider.getBbHeight() * 0.5;
        Vec3 middle = eye.subtract(0.0, rider.getEyeHeight() - half, 0.0);
        return clear(rider, middle, middle.add(up(surface).scale(rider.getEyeHeight() - half)));
    }

    /** {@code to}, o antes si hay un bloque en medio. */
    public static Vec3 clear(Entity rider, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 1.0E-4) return to;
        Vec3 margin = way.scale(0.2 / length);
        BlockHitResult hit = rider.level().clip(new ClipContext(from, to.add(margin), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, rider));
        if (hit.getType() == HitResult.Type.MISS) return to;
        Vec3 near = hit.getLocation().subtract(margin);
        return near.subtract(from).dot(way) < 0.0 ? from : near;
    }

    /** Impulso vertical para subir esos bloques. */
    public static double jumpSpeed(SpiderPig pig, double height) {
        double gravity = Math.max(0.01, pig.getGravity());
        double low = 0.0;
        double high = 4.0;
        for (int i = 0; i < 16; i++) {
            double speed = (low + high) * 0.5;
            double risen = 0.0;
            // El cliente, que es quien lo conduce, frena dos veces por tick
            for (double v = speed; v > 0.0; v = (v - gravity) * 0.98 * 0.98) risen += v;
            if (risen < height) low = speed;
            else high = speed;
        }
        return high;
    }

    /** Lo que se hace en el cliente que lo conduce y en el servidor para los demas. */
    public static boolean isDriven(SpiderPig pig) {
        return pig.getControllingPassenger() instanceof Player && pig.isSaddled();
    }

    /** Cuanto se sienta por delante del centro. */
    public static double front(SpiderPig pig, Entity rider) {
        return pig.getPassengers().size() < 2 ? 0.0 : pig.getFirstPassenger() == rider ? 0.3 : -0.45;
    }

    /** Asiento respecto a su posicion. */
    public static Vec3 seat(SpiderPig pig, double front) {
        Direction surface = ReworkedPig.of(pig).mutantrework$surface();
        Vec3 up = up(surface);
        return new Vec3(0.0, pig.getBbHeight() * 0.5, 0.0).add(up.scale(SEAT - extent(pig, surface)))
                .add(forward(surface, pig.yBodyRot).scale(front));
    }
}
