---
name: fase
description: Ejecuta una fase del plan de Mutant Rebirth. Usar cuando el usuario escriba /fase N o pida avanzar con el plan.
---

Fase pedida: $ARGUMENTS (si está vacío, la primera sin terminar en `docs/PLAN.md`).

1. Leer esa fase en `docs/PLAN.md` y la sección del mutante en `docs/ANALISIS.md`.
2. Leer el código implicado en `referencia/`. Confirmar nombres y firmas.
3. Decir al usuario en máximo 8 líneas qué se va a hacer y qué se cambiará del combate. Esperar su OK.
4. Implementar por partes pequeñas, con `./gradlew build` después de cada una.
5. Arrancar el juego o el servidor y revisar `run/logs/latest.log` buscando `Mixin`, `ERROR` y `mutantrework`.
6. Marcar en `docs/PLAN.md` lo hecho.
7. Terminar con: qué cambió, comandos exactos para probarlo (`/summon mutantmonsters:...`) y qué falta comprobar en juego. Proponer el commit; no hacerlo sin permiso.
