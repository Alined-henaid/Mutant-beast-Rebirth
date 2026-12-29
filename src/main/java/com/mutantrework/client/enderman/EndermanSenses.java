package com.mutantrework.client.enderman;

import com.mutantrework.MutantRework;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.entity.Rift;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import org.jetbrains.annotations.Nullable;

/** Lo que el Enderman mutante le hace al jugador: silencio junto al agujero negro, y controles y oido durante el rugido. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class EndermanSenses {
    /** Lo que se oye con el silencio entero. Con 0 el motor cortaria los sonidos y no volverian. */
    private static final float WHISPER = 0.012F;
    private static final int WAVE_TICKS = 10;
    /** Distancia en que el silencio ya es total. */
    private static final double DEEP = 5.0;
    private static final SoundEvent[] ELSEWHERE = {SoundEvents.GHAST_AMBIENT, SoundEvents.GHAST_WARN, SoundEvents.PIGLIN_AMBIENT, SoundEvents.PIGLIN_ANGRY,
            SoundEvents.WARDEN_AMBIENT, SoundEvents.WARDEN_HEARTBEAT, SoundEvents.SCULK_CLICKING, SoundEvents.SCULK_SHRIEKER_SHRIEK};

    @Nullable
    private static Rift rift;
    @Nullable
    private static MutantEnderman roarer;
    static float silence;
    static float silenceO;
    /** Ticks que quedan del salto de imagen. */
    static int jump;
    private static int nextSound;
    private static int muffled;
    private static float applied = 1.0F;
    private static boolean wasInverted;

    private EndermanSenses() {
    }

    /** Volumen que le queda a esa categoria. VOICE la usan solo el agujero negro y sus ecos. */
    public static float hearing(SoundSource source) {
        if (source == SoundSource.MASTER || source == SoundSource.VOICE) return 1.0F;
        float left = Mth.lerp(silence, 1.0F, WHISPER);
        // El propio grito sigue oyendose
        return muffled > 0 && source != SoundSource.HOSTILE && source != SoundSource.NEUTRAL ? left * 0.2F : left;
    }

    /** Una onda del rugido acaba de salir de ahi. */
    public static void wave(Vec3 from) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.position().distanceToSqr(from) < EndermanAction.ROAR_REACH * EndermanAction.ROAR_REACH) muffled = WAVE_TICKS;
    }

    /** Tick del rugido que le afecta, o -1. */
    static int roarTick() {
        if (roarer == null || roarer.deathTime > 0) return -1;
        ReworkedEnderman enderman = ReworkedEnderman.of(roarer);
        return enderman.mutantrework$action() == EndermanAction.ROAR ? enderman.mutantrework$actionTick() : -1;
    }

    /** 1 cerca, la mitad a mas de 10 bloques y 0 a mas de 20. */
    static float roarPower() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (roarer == null || player == null || player.isSpectator()) return 0.0F;
        double distance = player.distanceTo(roarer);
        return distance < 10.0 ? 1.0F : distance < EndermanAction.ROAR_REACH ? 0.5F : 0.0F;
    }

    private static boolean isInverted() {
        int tick = roarTick();
        return tick >= EndermanAction.ROAR_SCREAM && tick < EndermanAction.ROAR_END && roarPower() > 0.0F;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        silenceO = silence;
        if (player == null) {
            rift = null;
            roarer = null;
            silence = silenceO = 0.0F;
            jump = muffled = 0;
            wasInverted = false;
            refresh(minecraft);
            return;
        }
        if (minecraft.isPaused()) return;
        if (rift != null && (rift.isRemoved() || rift.level() != player.level())) rift = null;
        if (roarer != null && (roarer.isRemoved() || roarer.level() != player.level())) roarer = null;
        if (player.tickCount % 5 == 0) search(player);

        float goal = 0.0F;
        if (rift != null && !rift.isOpen()) {
            goal = Mth.clamp((float) ((Rift.SILENCE - player.position().distanceTo(rift.position())) / (Rift.SILENCE - DEEP)), 0.0F, 1.0F);
        }
        // Se va poco a poco, pero vuelve deprisa
        silence = Mth.approach(silence, goal, goal < silence ? 0.12F : 0.04F);
        if (goal > 0.3F) echoes(minecraft, player);
        else nextSound = 0;
        if (jump > 0) jump--;
        if (muffled > 0) muffled--;
        refresh(minecraft);

        boolean inverted = isInverted();
        if (wasInverted && !inverted) player.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.VOICE, 0.12F, 2.0F);
        wasInverted = inverted;
    }

    private static void search(LocalPlayer player) {
        for (Rift near : player.level().getEntitiesOfClass(Rift.class, player.getBoundingBox().inflate(Rift.SILENCE))) {
            if (rift == null || near.distanceToSqr(player) < rift.distanceToSqr(player)) rift = near;
        }
        if (roarTick() >= 0) return;
        for (MutantEnderman near : player.level().getEntitiesOfClass(MutantEnderman.class, player.getBoundingBox().inflate(EndermanAction.ROAR_REACH))) {
            if (ReworkedEnderman.of(near).mutantrework$action() == EndermanAction.ROAR) roarer = near;
        }
    }

    /** Sonidos de otras dimensiones, cada 8 a 15 segundos y desde cualquier lado. */
    private static void echoes(Minecraft minecraft, LocalPlayer player) {
        RandomSource random = player.getRandom();
        if (nextSound <= 0) nextSound = 60 + random.nextInt(60);
        if (--nextSound > 0) return;
        nextSound = 160 + random.nextInt(141);
        jump = 2;
        float angle = random.nextFloat() * Mth.TWO_PI;
        Vec3 at = player.getEyePosition().add(Mth.cos(angle) * 7.0, random.nextDouble() * 3.0 - 0.5, Mth.sin(angle) * 7.0);
        int pick = random.nextInt(ELSEWHERE.length + 1);
        if (pick < ELSEWHERE.length) {
            play(minecraft, ELSEWHERE[pick], 0.55F, 0.75F + random.nextFloat() * 0.2F, at, random);
            return;
        }
        // El dragon, muy roto y bajo: tres capas desafinadas
        for (float pitch : new float[]{0.5F, 0.57F, 1.7F}) play(minecraft, SoundEvents.ENDER_DRAGON_GROWL, 0.14F, pitch, at, random);
    }

    private static void play(Minecraft minecraft, SoundEvent sound, float volume, float pitch, Vec3 at, RandomSource random) {
        minecraft.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.VOICE, volume, pitch, random, at.x, at.y, at.z));
    }

    /** El motor solo recalcula lo que ya suena si se le pide. */
    private static void refresh(Minecraft minecraft) {
        float now = hearing(SoundSource.AMBIENT);
        if (Math.abs(now - applied) < 0.02F && (now == applied || now < 1.0F)) return;
        applied = now;
        minecraft.getSoundManager().updateSourceVolume(SoundSource.AMBIENT, now);
    }

    // Ultimo: solo se invierte lo vanilla, los demas mods ya han leido las teclas
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer) || !isInverted()) return;
        Input input = event.getInput();
        boolean up = input.up;
        boolean left = input.left;
        input.up = input.down;
        input.down = up;
        input.left = input.right;
        input.right = left;
        input.forwardImpulse = -input.forwardImpulse;
        input.leftImpulse = -input.leftImpulse;
    }

    /** Minecraft gira segun (s * 0,6 + 0,2) al cubo: con esta s sale el mismo giro al reves. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTurn(CalculatePlayerTurnEvent event) {
        if (VfxConfig.INVERT_CAMERA.get() && isInverted()) event.setMouseSensitivity(-event.getMouseSensitivity() - 2.0 / 3.0);
    }
}
