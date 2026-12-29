package com.mutantrework;

import com.mutantrework.entity.ArmorBearer;
import com.mutantrework.entity.Impostor;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.pig.RiderRole;
import fuzs.mutantmonsters.world.entity.CreeperMinion;
import fuzs.mutantmonsters.world.entity.EndersoulClone;
import fuzs.mutantmonsters.world.entity.EndersoulFragment;
import fuzs.mutantmonsters.world.entity.MutantSkeletonBodyPart;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

/** config/mutantrework-mutantes.toml. Lo basico de cada mutante en porcentajes: 100 es lo normal. */
public final class MutantsConfig {
    public static final String FILE = MutantRework.MOD_ID + "-mutantes.toml";
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final Mutant ZOMBIE = mutant("zombie", "Zombie mutante.");
    public static final Mutant SKELETON = mutant("skeleton", "Esqueleto mutante.");
    public static final Mutant CREEPER = mutant("creeper", "Creeper mutante.");
    public static final Mutant ENDERMAN = mutant("enderman", "Enderman mutante.");
    public static final Mutant HUNTERS = mutant("spiderPig", "Cerdos arana cazadores con jinete (aparecen desde que alguien entra al Nether).");

    public static final ModConfigSpec SPEC = BUILDER.build();

    private MutantsConfig() {
    }

    private static Mutant mutant(String name, String comment) {
        BUILDER.comment(comment, "Todo va en porcentaje: 100 = normal, 50 = la mitad, 200 = el doble.").push(name);
        Mutant mutant = new Mutant(
                BUILDER.comment("Cuanto aparece de forma natural. 0 = nunca. Bajarlo se nota al momento; subirlo, al volver a abrir el mundo.")
                        .defineInRange("spawnPercent", 100, 0, 5000),
                BUILDER.comment("Vida maxima. Multiplica la de mutantrework-common.toml; el limite del juego es 1024 puntos.")
                        .defineInRange("healthPercent", 100, 1, 1000),
                BUILDER.comment("Dano de todos sus ataques y de lo que invoca.")
                        .defineInRange("damagePercent", 100, 0, 1000),
                BUILDER.comment("Velocidad al moverse.")
                        .defineInRange("speedPercent", 100, 10, 300),
                BUILDER.comment("Espera entre ataques. 50 = ataca el doble de seguido.")
                        .defineInRange("cooldownPercent", 100, 10, 1000));
        BUILDER.pop();
        return mutant;
    }

    /** El mutante, o de cual ha salido. null si no es de ninguno o pelea por un jugador. */
    @Nullable
    public static Mutant of(@Nullable Entity entity) {
        return switch (entity) {
            case MutantZombie ignored -> ZOMBIE;
            case ArmorBearer ignored -> ZOMBIE;
            case Zombie zombie when com.mutantrework.coop.Truce.isSummoned(zombie) -> ZOMBIE;
            case MutantSkeleton ignored -> SKELETON;
            case MutantSkeletonBodyPart ignored -> SKELETON;
            case MutantCreeper ignored -> CREEPER;
            case CreeperMinion minion when !minion.isTame() -> CREEPER;
            case MutantEnderman ignored -> ENDERMAN;
            case EndersoulClone ignored -> ENDERMAN;
            case Impostor ignored -> ENDERMAN;
            case EndersoulFragment fragment when !fragment.isTamed() -> ENDERMAN;
            case PigHunter ignored -> HUNTERS;
            case SpiderPig pig when !pig.isTame() && pig instanceof com.mutantrework.pig.ReworkedPig hunter && hunter.mutantrework$role() != RiderRole.NONE -> HUNTERS;
            case null, default -> null;
        };
    }

    /** Ticks de espera de un ataque para ese mutante. */
    public static int cooldown(Entity mob, double ticks) {
        Mutant mutant = of(mob);
        return (int) (mutant == null ? ticks : ticks * mutant.cooldown.get() / 100.0);
    }

    public record Mutant(ModConfigSpec.IntValue spawn, ModConfigSpec.IntValue health, ModConfigSpec.IntValue damage,
                         ModConfigSpec.IntValue speed, ModConfigSpec.IntValue cooldown) {
        public double healthShare() {
            return this.health.get() / 100.0;
        }
    }
}
