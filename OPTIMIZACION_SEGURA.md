# Taremon Shores 0.7.9 HOTFIX3 — propuesta de optimización conservadora

Estado: **INTEGRADO Y COMPILADO EN 0.7.9-hotfix.4**. Véase la verificación posterior al final del documento.

## Implementado

- `BiologyStore`: memoriza las instantáneas **ordenadas e inmutables** de propágulos y algas móviles; invalida la instantánea solo cuando se modifica la membresía. Los objetos biológicos no se copian ni congelan: cambios de posición, estado y masa siguen siendo observables por las mismas referencias. Una iteración que ya empezó mantiene su cohorte original, incluidas bajas durante el tick.
- `SessileReproduction.tick`: utiliza la instantánea anterior sin crear una copia O(P) cada tick; `WORK_BUDGET`, cursor, selección y orden siguen idénticos.
- `BiologyNetwork.tick`: reutiliza `BiologyCaptureIndex` por Anchor en **un único ciclo de envío**, sin compartir los cursores por jugador y sin retener capturas después del tick.
- `BiologyClient.receive`: reemplaza el predicado `stream().noneMatch` por el índice `movingCells` ya mantenido en la recepción, conservando el orden original de celdas.
- `BiologyClient.View.visible`: crea un índice por UUID **solo durante interpolaciones que lo necesitan**. Usa `putIfAbsent` para reproducir `findFirst`, incluido el comportamiento ante UUID duplicado; mismas mezclas de componentes.
- `BiologyClient.View.receiveTransfers`: calcula una sola vez el conjunto de obstáculos de la escena cuando llegan transferencias; mantiene la validación incluso cuando la lista entrante está vacía.
- `SpatialEcosystem`: reutiliza valores de luz y profundidad local en una misma llamada a `store.advance`, sin cambiar parámetros.
- `ArticulatedBody`: reutiliza un conjunto constante de estados para la postura del mejillón, sin cambiar sus miembros.

## Pendiente a propósito: no aplicado sin pruebas de equivalencia

- Doble preparación del reloj Pre/Post: ambas fases podrían observar cambios diferentes dentro del mismo tick; saltarse la segunda requiere un test de equivalencia de eventos, reloj y sol.
- Cola de celdas sucias y starvation: la corrección alteraría el momento del primer escaneo bajo congestión; primero hay que definir un oráculo temporal de simulación.
- Renderizador biológico incremental, invalidación por chunk, ola/GeckoLib: requieren perfiles de CPU/GPU, pruebas VBO y capturas comparativas para certificar que ninguna geometría, interpolación, transparencia o luz cambia.
- Persistencia asíncrona o serialización de estados: no se ha cambiado para no comprometer saves.

## Compilación y verificación recomendadas

Requiere **Java 21**, internet para descargar Gradle 8.12, NeoForge 21.1.249 y GeckoLib 4.8.4. En Windows, ejecutar desde esta carpeta:

```
gradlew.bat clean test

gradlew.bat build
```

Artefactos esperados en `modules/<modulo>/build/libs/` para `anchorlib`, `anchorlib-environment`, `anchorlib-biology`, `taremon-shores` (y `anchorlib-psychology` si se desea). No confundir `*-sources.jar` con un JAR funcional del mod.

Prueba específica agregada: `PerformanceParity079Test` (orden de propágulos, invalidación de algas, guardado/carga). Deben ejecutarse también los tests existentes y, por separado, GameTests/client GPU, perfilado spark/JFR y comparativas deterministas de NBT y captura visual. No instalar en un mundo de producción sin probar antes.

## Verificación posterior e integración en HOTFIX4

La limitación de descarga descrita en la propuesta original se ha resuelto. El SOURCE OPT recibido se verificó mediante SHA-256 y aplicación inversa en seco del patch completo. Se compiló con Java 21, Gradle 8.12 y NeoForge 21.1.249; sus tres `PerformanceParity079Test` pasaron antes de incorporar las correcciones ecológicas.

Los cambios anteriores se conservan en `0.7.9-hotfix.4`. La integración añade correcciones ecológicas autorizadas: esta parte sí cambia decisiones y consecuencias de alimentación/reproducción. No debe describirse como una optimización de comportamiento idéntico. Véase `RELEASE_HOTFIX4.md` para alcance, pruebas y límites. No se han aplicado las optimizaciones pendientes de la sección anterior ni se anuncian mejoras de FPS sin medición.
