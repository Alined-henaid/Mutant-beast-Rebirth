---
name: nuevo-ataque
description: Añade un ataque nuevo a un mutante (goal, animación, daño, configuración). Usar cuando el usuario pida un ataque, habilidad o fase de combate.
---

Ataque: $ARGUMENTS

Definir primero y mostrar al usuario: aviso visible (mínimo 10 ticks), daño, recuperación y **cómo se esquiva o castiga**. Un ataque sin respuesta posible no entra.

Piezas, en este orden:
1. **Animación**: constante `EntityAnimation` propia, añadida al final de `getAnimations()` mediante `@ModifyReturnValue`. Reutilizar una existente si sirve.
2. **Goal**: clase propia que extiende `AnimationGoal<Mutante>`, con `EnumSet.of(Flag.MOVE, Flag.LOOK)`. `canUse()`: que no haya animación en curso, objetivo vivo, rango y enfriamiento guardado en ticks. Usar `getAnimationTick()` para los momentos clave.
3. **Registro**: `@Inject` en TAIL de `registerGoals`.
4. **Pose**: mixin de cliente al modelo, en TAIL de `setupAnim`. Empezar y terminar en la pose base para que no salte.
5. **Efectos**: motor propio de `docs/EFECTOS.md` con `Vfx.send(...)` (aviso al empezar, impacto al golpear). Sonidos vanilla o por id del original.
6. **Config**: interruptor, daño y enfriamiento en `ReworkConfig` más las traducciones.

Comprobar: `./gradlew build`, `/summon` en juego, objetivo que muere a mitad del ataque, objetivo en la misma posición que el mob (NaN), escudo, modo creativo y guardar/recargar el mundo a mitad del ataque.
