---
name: nuevo-efecto
description: Crea o mejora un efecto visual de Mutant Rebirth (onda, humo, estela, temblor, aviso, partículas). Usar cuando el usuario pida efectos, VFX o que un ataque se vea mejor.
---

Efecto: $ARGUMENTS

1. Leer `docs/EFECTOS.md`. No abrir ni descompilar Fancy VFX ni otro mod con derechos reservados: se trabaja desde la descripción visual.
2. Si el motor (`vfx/`, `client/vfx/`) no existe, crearlo primero según el documento.
3. Reutilizar una pieza del catálogo antes de crear otra. Un efecto grande es una combinación de piezas.
4. Texturas nuevas: añadirlas a `scripts/texturas.py`. Nunca copiarlas de otro mod.
5. Conectarlo al ataque con un solo `Vfx.send(...)` en el tick del impacto. El aviso va al iniciar el ataque.
6. Añadir su opción de configuración y traducciones si puede molestar o costar rendimiento.

Comprobar: `./gradlew build`; `runServer` arranca (ninguna clase de cliente cargada); en juego con y sin shaders, partículas en "Mínimas", cambiar de dimensión con efectos activos y cinco mutantes a la vez sin caída notable de FPS.
