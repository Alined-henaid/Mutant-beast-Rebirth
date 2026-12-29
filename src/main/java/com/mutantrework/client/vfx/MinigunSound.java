package com.mutantrework.client.vfx;

import com.mutantrework.ModSounds;
import com.mutantrework.creeper.CreeperAction;
import com.mutantrework.creeper.ReworkedCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;

import java.util.Map;
import java.util.WeakHashMap;

/** Rafaga de las ametralladoras del creeper: suena mientras dispara y se corta en cuanto para. Volumen y alcance, en sounds.json. */
final class MinigunSound extends AbstractTickableSoundInstance {
    private static final Map<MutantCreeper, MinigunSound> PLAYING = new WeakHashMap<>();

    private final MutantCreeper mob;

    private MinigunSound(MutantCreeper mob) {
        super(ModSounds.MINIGUN_SHOOTING.get(), mob.getSoundSource(), SoundInstance.createUnseededRandom());
        this.mob = mob;
        this.looping = true;
        this.delay = 0;
        this.follow();
    }

    /** Cada tick de un creeper en el cliente. */
    static void update(MutantCreeper mob) {
        if (!isFiring(mob)) return;
        MinigunSound old = PLAYING.get(mob);
        if (old != null && !old.isStopped()) return;
        MinigunSound sound = new MinigunSound(mob);
        PLAYING.put(mob, sound);
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    private static boolean isFiring(MutantCreeper mob) {
        ReworkedCreeper creeper = ReworkedCreeper.of(mob);
        int tick = creeper.mutantrework$actionTick();
        return mob.isAlive() && !mob.isRemoved() && creeper.mutantrework$action() == CreeperAction.GUNS
                && tick >= CreeperAction.GUNS_FIRE && tick < CreeperAction.GUNS_END;
    }

    private void follow() {
        this.x = this.mob.getX();
        this.y = this.mob.getY() + 1.5;
        this.z = this.mob.getZ();
    }

    @Override
    public void tick() {
        if (isFiring(this.mob)) {
            this.follow();
            return;
        }
        this.stop();
        PLAYING.remove(this.mob, this);
    }
}
