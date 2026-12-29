# Mutant Rebirth: cómo empezar

1. Instala lo necesario:
   `sudo pacman -S --needed jdk21-openjdk git unzip`
2. Dentro de esta carpeta:
   `bash scripts/preparar.sh`
   Descarga el código de referencia, Minecraft y NeoForge, y compila. La primera vez tarda varios minutos.
3. Abre Claude Code en esta carpeta (`claude`) y escribe `/fase 0`.

| Quiero | Escribo |
|---|---|
| Avanzar con el plan | `/fase 2` |
| Un ataque nuevo | `/nuevo-ataque zombie: aplasta con las dos manos` |
| Un efecto visual | `/nuevo-efecto humo al aterrizar el creeper` |
| Probar en el juego | `./gradlew runClient` |
| Probar con los mods de "owo" | `./gradlew runPack` |
| Pasarlo a mi instancia | `./gradlew instalar` (la ruta está en `local.properties`) |

En tu instancia deben estar Mutant Monsters, Puzzles Lib y este mod.
