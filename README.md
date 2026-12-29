# Mutant Rework

Complemento para [Mutant Monsters](https://github.com/Fuzss/mutantmonsters) (NeoForge 1.21.1) que rehace sus jefes: ataques nuevos con aviso, fases, efectos propios y más dificultad cuando alguien entra al Nether y al End. El mod original no se modifica.

**En desarrollo.** Puede haber errores y cambios de equilibrio.

## Requisitos
- Minecraft 1.21.1 con NeoForge
- [Mutant Monsters](https://github.com/Fuzss/mutantmonsters) 21.1.1
- Puzzles Lib

Los tres mods van en el servidor y en los clientes.

## Configuración
- `config/mutantrework-mutantes.toml`: aparición, vida, daño, velocidad y espera entre ataques de cada mutante, en porcentaje.
- `config/mutantrework-common.toml`: interruptores de cada ataque y arreglo.

## Compilar
Hace falta Java 21. Los jar de Mutant Monsters 21.1.1 (`MutantMonsters-*.jar`) y Puzzles Lib (`puzzleslib-*.jar`) no se incluyen: descárgalos y ponlos en `libs/`. Después:

```
./gradlew build
```

El resultado queda en `build/libs/`. Para preparar el entorno de desarrollo, ver [LEEME.md](LEEME.md).

## Licencia y créditos
[AGPL-3.0](LICENSE.md). Mutant Monsters es de shcott21, Chumbanotz, Fuzs y tdstress; aquí no se incluyen sus texturas ni sus sonidos. No es un proyecto oficial suyo.
