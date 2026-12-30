# Mutant Rebirth

Complemento para [Mutant Monsters](https://modrinth.com/mod/mutant-monsters) (NeoForge 1.21.1) que rehace sus jefes: ataques nuevos con aviso, fases y efectos propios. El mod original no se modifica.

> **⚠️ Los mutantes son MUCHO más difíciles que en el mod original.** Además se endurecen cuando alguien entra al Nether y otra vez al llegar al End. Si es demasiado, casi todo se ajusta en la configuración.

> **🤖 Este mod está hecho enteramente con vibecoding:** el código lo escribió una IA siguiendo indicaciones. **El control de calidad de la jugabilidad lo hicieron personas reales**, jugándolo.

**[Descargar la última versión](https://github.com/Alined-henaid/Mutant-beast-Rebirth/releases/latest)**

**Estado:** versión 0.2.2, jugable y bastante pulida. Se queda así hasta la próxima actualización.

## Requisitos
- Minecraft 1.21.1 con NeoForge
- [Mutant Monsters](https://modrinth.com/mod/mutant-monsters) 21.1.1
- [Puzzles Lib](https://modrinth.com/mod/puzzles-lib)

Los tres mods van en el servidor y en los clientes.

## Recomendado: Hordes Unleashed
Hordas nocturnas configurables desde el juego. Es un mod aparte y opcional.

**[Descargar Hordes Unleashed 2.8.2](https://github.com/kemonogoat/HordesUnleashed/releases/tag/v2.8.2)** · [Código](https://github.com/kemonogoat/HordesUnleashed)

Las raids con un mutante al final llegarán con Hordes Unleashed 2.9.0; la 2.8.2 todavía no las trae.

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

Mutant Monsters tiene además su propio ajuste en `config/mutantmonsters-common.toml` (`mutant_zombie_spawn_weight` y los de esqueleto, creeper y enderman; `0.05` por defecto). Los dos se multiplican: lo más sencillo es dejar ese como está y usar `spawnPercent`. Si allí pones `0`, ese mutante no aparece aunque subas el porcentaje.

Los cerdos araña con jinete solo dependen de este mod: `spawnPercent` multiplica a `pigSpawnChance`, de `mutantrework-common.toml`, y aparecen desde que alguien entra al Nether.

## Compilar
Hace falta Java 21. Los jar de Mutant Monsters 21.1.1 (`MutantMonsters-*.jar`) y Puzzles Lib (`puzzleslib-*.jar`) no se incluyen: descárgalos y ponlos en `libs/`. Después:

```
./gradlew build
```

El resultado queda en `build/libs/`. Para preparar el entorno de desarrollo, ver [LEEME.md](LEEME.md).

## Licencia y créditos
[AGPL-3.0](LICENSE.md). Mutant Monsters es de shcott21, Chumbanotz, Fuzs y tdstress; aquí no se incluyen sus texturas ni sus sonidos. No es un proyecto oficial suyo.
