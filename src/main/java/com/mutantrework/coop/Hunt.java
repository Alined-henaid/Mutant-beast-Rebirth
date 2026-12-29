package com.mutantrework.coop;

import com.mutantrework.ReworkConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * El jugador que un mutante tiene marcado. No lo pierde por lejos que se vaya ni por mucho que tarde: solo lo olvida si
 * ese jugador muere. Si cambia de dimension o se desconecta, lo espera. Se guarda con la entidad.
 */
public final class Hunt {
    private static final String PREY = "MutantReworkPrey";
    private static final String DEATHS = "MutantReworkPreyDeaths";
    /** Sin persecucion infinita: distancia y ticks hasta olvidarlo. */
    private static final int MEMORY_TICKS = 1200;
    /** Desde aqui avanza por tramos: buscar un camino entero tan largo cuesta mucho y no llega. */
    private static final double STRIDE_FROM = 36.0;
    private static final double STRIDE = 24.0;

    private final Mob mob;
    private final double range;
    @Nullable
    private UUID prey;
    private int deaths;
    private int memory;

    /** @param range lo que lo persigue con la persecucion infinita apagada */
    public Hunt(Mob mob, double range) {
        this.mob = mob;
        this.range = range;
    }

    public static boolean isEndless() {
        return ReworkConfig.ENDLESS_CHASE.get();
    }

    public void mark(Player player) {
        this.memory = MEMORY_TICKS;
        if (!(player instanceof ServerPlayer server) || player.getUUID().equals(this.prey)) return;
        this.prey = player.getUUID();
        this.deaths = deaths(server);
        CompoundTag tag = this.mob.getPersistentData();
        tag.putUUID(PREY, this.prey);
        tag.putInt(DEATHS, this.deaths);
    }

    public void forget() {
        this.prey = null;
        this.mob.getPersistentData().remove(PREY);
        this.mob.getPersistentData().remove(DEATHS);
    }

    /** Las muertes cuentan aunque reaparezca al instante o este mutante no estuviera cargado. */
    private static int deaths(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
    }

    /**
     * Una vez cada 10 ticks: pone o quita el objetivo del mob.
     *
     * @return el jugador marcado si ahora mismo puede ir a por el
     */
    @Nullable
    public Player update() {
        if (!(this.mob.level() instanceof ServerLevel level)) return null;
        Feud.update(this.mob);
        CompoundTag tag = this.mob.getPersistentData();
        if (this.prey == null && tag.hasUUID(PREY)) {
            this.prey = tag.getUUID(PREY);
            this.deaths = tag.getInt(DEATHS);
        }
        LivingEntity target = this.mob.getTarget();
        if (target instanceof Player player) {
            if (this.canHunt(player)) {
                this.mark(player);
            } else {
                this.mob.setTarget(null);
                target = null;
            }
        }
        if (this.prey == null) return null;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.prey);
        if (player != null && (player.isDeadOrDying() || deaths(player) != this.deaths)) {
            if (target == player) this.mob.setTarget(null);
            this.forget();
            return null;
        }
        if (player == null || !this.canHunt(player)) {
            if (!isEndless()) this.forget();
            return null;
        }
        if (!isEndless() && target != player && (this.memory -= 10) <= 0) {
            this.forget();
            return null;
        }
        // Lo que otro mod le haya puesto delante va primero
        if (target == null || !target.isAlive() || target.level() != level) this.mob.setTarget(player);
        return player;
    }

    private boolean canHunt(Player player) {
        return player.isAlive() && player.level() == this.mob.level() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player)
                && (isEndless() || this.mob.distanceToSqr(player) < this.range * this.range);
    }

    /** Lejos de su objetivo, donde solo importa acercarse. */
    public static boolean isFar(Mob mob, LivingEntity target) {
        return mob.distanceToSqr(target) > STRIDE_FROM * STRIDE_FROM;
    }

    /** Camina hacia su objetivo: de cerca con un camino hasta el, de lejos por tramos en su direccion. */
    public static void approach(Mob mob, LivingEntity target, double speed) {
        if (!isFar(mob, target)) {
            mob.getNavigation().moveTo(target, speed);
            return;
        }
        // Mientras recorre un tramo no hace falta otro
        if (!mob.getNavigation().isDone() && mob.getRandom().nextInt(4) != 0) return;
        Vec3 way = target.position().subtract(mob.position()).multiply(1.0, 0.0, 1.0);
        double length = way.length();
        if (length < STRIDE) {
            mob.getNavigation().moveTo(target, speed);
            return;
        }
        Vec3 spot = mob.position().add(way.scale(STRIDE / length));
        int x = (int) Math.floor(spot.x);
        int z = (int) Math.floor(spot.z);
        double y = mob.getY();
        if (mob.level().hasChunk(x >> 4, z >> 4) && mob.level().canSeeSky(mob.blockPosition())) {
            y = mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        }
        if (!mob.getNavigation().moveTo(spot.x, y, spot.z, speed)) mob.getNavigation().moveTo(target, speed);
    }
}
