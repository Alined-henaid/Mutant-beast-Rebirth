# Mutant Rebirth

Complemento para [Mutant Monsters](https://modrinth.com/mod/mutant-monsters) (NeoForge 1.21.1) que rehace sus jefes: ataques nuevos con aviso, fases y efectos propios. El mod original no se modifica.

> **Los mutantes son MUCHO más difíciles que en el mod original.** Además se endurecen cuando alguien entra al Nether y otra vez al llegar al End. Si es demasiado, casi todo se ajusta en la configuración.

> **Cerdo araña ahora es mas entretenido conseguirlo.** Necesitas el arpón que suelta el esqueleto mutante (nether) para desmontar a un jinete con poca vida a la fuerza, luego necesitas chuletas de cerdo o ojos de araña para domesticar al cerdo araña antes de que desaparesca o sea espantado por el esqueleto mutante.

> **Golems de nieve mutantes se vuelven mucho mas útiles** De por si sus ataques base fueron mejorados y ademas si le das un objeto o arma de otro mutante compatible adquieren algunas habilidades mas.

> **Este mod está hecho enteramente con vibecoding:** el código lo escribió una IA siguiendo indicaciones.

**[Descargar la última versión](https://github.com/Alined-henaid/Mutant-beast-Rebirth/releases/latest)**

## Requisitos
- Minecraft 1.21.1 con NeoForge
- [Mutant Monsters](https://modrinth.com/mod/mutant-monsters) 21.1.1
- [Puzzles Lib](https://modrinth.com/mod/puzzles-lib)

Los tres mods van en el servidor y en los clientes.

## Recomendado: Hordes Unleashed
Hordas nocturnas configurables desde el juego. Es un mod aparte y opcional.

**[Descargar Hordes Unleashed 2.8.2](https://github.com/kemonogoat/HordesUnleashed/releases/tag/v2.8.2)** · [Código](https://github.com/kemonogoat/HordesUnleashed)

## Configuración
- `config/mutantrework-mutantes.toml`: aparición, vida, daño, velocidad y espera entre ataques de cada mutante, en porcentaje.
- `config/mutantrework-common.toml`: interruptores de cada ataque y arreglo.

### Cuánto aparecen los mutantes
En `config/mutantrework-mutantes.toml`, cada mutante tiene su sección (`[zombie]`, `[skeleton]`, `[creeper]`, `[enderman]` y `[spiderPig]`, los cerdos araña con jinete). Cambia ahí `spawnPercent`:

```toml
[zombie]
	spawnPercent = 200
```

- `100` es lo normal, `50` la mitad, `200` el doble y `0` nunca. El máximo es `5000`.
- Bajarlo se nota al momento; subirlo, al volver a abrir el mundo.
- Solo afecta a la aparición natural, no a los huevos ni a los comandos.

Con este mod instalado, los pesos de aparición de Mutant Monsters (`mutant_*_spawn_weight` en `config/mutantmonsters-common.toml`) no se aplican: solo cuenta `spawnPercent`. Para que vuelvan a contar, pon `ownSpawns = false` en `config/mutantrework-common.toml`; entonces los dos ajustes se multiplican.

Los cerdos araña con jinete solo dependen de este mod: `spawnPercent` multiplica a `pigSpawnChance`, de `mutantrework-common.toml`, y aparecen desde que alguien entra al Nether.

## Compilar
Hace falta Java 21. Los jar de Mutant Monsters 21.1.1 (`MutantMonsters-*.jar`) y Puzzles Lib (`puzzleslib-*.jar`) no se incluyen: descárgalos y ponlos en `libs/`. Después:

```
./gradlew build
```



El resultado queda en `build/libs/`. Para preparar el entorno de desarrollo, ver [LEEME.md](LEEME.md).

## Licencia y créditos
[AGPL-3.0](LICENSE.md). Mutant Monsters es de shcott21, Chumbanotz, Fuzs y tdstress; aquí no se incluyen sus texturas ni sus sonidos. No es un proyecto oficial suyo.
