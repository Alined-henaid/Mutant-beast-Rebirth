package com.mutantrework.pig;

import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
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
            // Recien bajado de una pared: no vuelve a subir hasta que mire a otro lado
            Direction wall = isHeld(pig, state) ? null : wall(pig, wish);
            if (wall == null) return false;
            turn(pig, state, surface, wall, up(surface));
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
        double speed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.9;
        Vec3 step = Vec3.ZERO;
        if (length > 0.05) {
            step = way.scale(speed * Math.min(1.0, length) / length);
            float goal = yaw(surface, way);
            pig.setYRot(Mth.approachDegrees(pig.getYRot(), goal, 18.0F));
            pig.yBodyRot = pig.getYRot();
            pig.yHeadRot = pig.getYRot();
        }
        Vec3 glide = pig.getDeltaMovement().scale(0.5);
        glide = glide.subtract(up.scale(glide.dot(up))).add(step.scale(0.5));
        Vec3 before = pig.position();
        pig.move(MoverType.SELF, glide.subtract(up.scale(STICK)));
        Vec3 moved = pig.position().subtract(before);
        pig.setDeltaMovement(glide);
        pig.calculateEntityAnimation(true);

        if (length > 0.05) {
            Direction ahead = Direction.getNearest(way.x, way.y, way.z);
            Vec3 axis = Vec3.atLowerCornerOf(ahead.getNormal());
            double wanted = glide.dot(axis);
            // Rincon: lo que tiene delante pasa a ser su suelo
            if (wanted > 0.02 && moved.dot(axis) < wanted * 0.3 && isSupported(pig, ahead)) {
                turn(pig, state, surface, ahead, up);
                return true;
            }
        }
        if (isSupported(pig, surface)) return true;
        // Esquina: se paso del borde y sigue por la otra cara
        Vec3 last = glide.lengthSqr() > 1.0E-6 ? glide : forward(surface, pig.getYRot());
        Direction next = Direction.getNearest(last.x, last.y, last.z).getOpposite();
        if (next.getAxis() != surface.getAxis()) {
            Vec3 old = pig.position();
            pig.move(MoverType.SELF, up.scale(-0.75));
            pig.move(MoverType.SELF, up(next).scale(-0.4));
            if (isSupported(pig, next)) {
                turn(pig, state, surface, next, up.scale(-1.0));
                return true;
            }
            pig.setPos(old);
        }
        drop(pig);
        return true;
    }

    /** Se suelta y cae. */
    public static void drop(SpiderPig pig) {
        ReworkedPig state = ReworkedPig.of(pig);
        Direction surface = state.mutantrework$surface();
        if (surface == Direction.DOWN) return;
        Vec3 way = forward(surface, pig.getYRot());
        state.mutantrework$setSurface(Direction.DOWN);
        if (way.horizontalDistanceSqr() > 0.01) face(pig, yaw(Direction.DOWN, new Vec3(way.x, 0.0, way.z)));
        pig.setDeltaMovement(pig.getDeltaMovement().add(up(surface).scale(0.15)));
    }

    /** @param heading hacia donde sigue mirando, ya en la superficie nueva */
    private static void turn(SpiderPig pig, ReworkedPig state, Direction from, Direction to, Vec3 heading) {
        state.mutantrework$setSurface(to);
        if (pig.getControllingPassenger() instanceof Player rider) state.mutantrework$setHeld(rider.getLookAngle());
        face(pig, yaw(to, heading));
        pig.setDeltaMovement(heading.scale(from == Direction.DOWN ? 0.15 : 0.08));
        pig.getNavigation().stop();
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

    /** Hacia donde quiere ir quien lo monta. */
    public static Vec3 wish(SpiderPig pig, LivingEntity rider) {
        Direction surface = ReworkedPig.of(pig).mutantrework$surface();
        if (Math.abs(rider.zza) < 0.01F && Math.abs(rider.xxa) < 0.01F) return Vec3.ZERO;
        Vec3 up = up(surface);
        // Tras un rincon sigue recto mientras no cambie la mirada
        if (surface != Direction.DOWN && rider.zza > 0.0F && isHeld(pig, ReworkedPig.of(pig))) return forward(surface, pig.getYRot());
        Vec3 look = surface == Direction.DOWN ? Vec3.directionFromRotation(0.0F, rider.getYRot()) : rider.getLookAngle();
        Vec3 ahead = look.subtract(up.scale(look.dot(up)));
        // Mirando de frente a la pared, adelante es hacia arriba
        if (ahead.lengthSqr() < 0.02) ahead = surface.getAxis() == Direction.Axis.Y ? forward(surface, pig.getYRot()) : new Vec3(0.0, 1.0, 0.0);
        ahead = ahead.normalize();
        Vec3 left = up.cross(ahead);
        Vec3 way = ahead.scale(rider.zza).add(left.scale(rider.xxa));
        return way.lengthSqr() > 1.0 ? way.normalize() : way;
    }

    /** Si quien lo monta mira a donde miraba al cambiar de superficie. */
    private static boolean isHeld(SpiderPig pig, ReworkedPig state) {
        Vec3 held = state.mutantrework$held();
        if (held == null) return false;
        if (pig.getControllingPassenger() instanceof Player rider && rider.getLookAngle().dot(held) > 0.9) return true;
        state.mutantrework$setHeld(null);
        return false;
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
