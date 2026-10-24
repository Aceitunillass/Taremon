# Taremon Shores 0.7.9.6 — revisión de optimización conservadora

**Base exacta:** `Taremon_0.7.9.6_SOURCE (1).zip`. La entrega incluye los recursos del source original íntegros. No contiene modificaciones de la partida «El Kariba».

**Estado:** 12 archivos Java nuevos o modificados. Análisis sintáctico (API `javac` Java 21) correcto; **no hay compilación Gradle, GameTests ni perfilado de rendimiento completados en este entorno**. Sin prueba de rendimiento no se garantiza una mejora de FPS. No instalar en la partida principal sin validar los JAR construidos sobre una copia.

## Cambios integrados

1. **`BiologyClient`**: índice `renderCandidates` actualizado al recibir celdas, con el predicado original literal (incluye ABIOTIC); el renderer consulta ese índice en lugar de buscar todas las celdas en cada fotograma. Limpieza explícita al reiniciar geometría.
2. **`BiologyRenderer.prewarm`**: precalienta únicamente celdas seleccionables cuya geometría puede producir caras; evita precalentar celdas invisibles y descartarlas enseguida. Conserva el límite de cuatro celdas y el presupuesto temporal originales, sin variar geometría ni frecuencia de simulación.
3. **`BiologyGeometryCache`**: memoriza `Appearance` y `visualSignature` por identidad exacta del snapshot `Cell`, con invalidación al sustituir el objeto, perder la celda o recargar recursos. Se conserva el historial óptico de histéresis de cada entrada retenida.
4. **`BiologyClient.View.visible`**: elimina nuevas celdas idénticas cuando no hay estado previo que interpolar ni movimiento por UUID a conservar; **no cambia** el blending cuando hay historial.
5. **`BiologyClient.View.presented`**: cuando no hay transferencias y las masas son no negativas, devuelve la celda tal cual, sin explorar dos veces la lista vacía de flujos.
6. **`BiologyClient.View.hasMovingIndividuals`**: evita forzar una actualización completa por individuos móviles ubicados exclusivamente en celdas no cargadas.
7. **`AttachedColonyRenderIndex`**: reconstrucción por cambio de dimensión, adhesión, alta/baja de entidades y validación periódica de seguridad cada 200 ticks. Retiene los mismos criterios de selección y orden de listas de colonias.
8. **`BiomassInspection.aggregateId`**: cachea el UUID derivado por celda/especie y Anchor sin cambiar la fórmula `UUID.nameUUIDFromBytes`. Claves débiles por Anchor para evitar retener identidades de mundos cerrados. La biomasa ya sigue siendo un escalar por celda.
9. **`ReefEchinodermEntity`**: cachea la unión exacta de cajas de las partes rígidas y la recalcula cuando cambia la lista de cajas. Mantiene las dos actualizaciones existentes de posición por tick.
10. **`CarcassEntity.separateSkeletons`**: detiene la búsqueda de colisiones al primer bloque que ya impide desplazarse; se conserva el mismo resultado booleano, magnitud y orden de movimiento.
11. **`TranslucentCreaturePass`**: elimina la exploración O(N) al comprobar la presencia de contornos; integra telemetría *desactivada por defecto*. NO altera las llamadas originales a `endBatch` ni el orden de transparencias.
12. **`ReefRenderer`**: contador opcional de módulos enviados a GeckoLib (sin cambios en modelos, materiales ni animación).

## Diagnóstico de las transparencias

Para obtener métricas al arrancar con estos JAR desde Modrinth, agregar el argumento JVM `-Dtaremon.render.profile=true`. Al cabo de cada 240 fotogramas, `latest.log` mostrará `Taremon rendering`, con el número de `transparentDraws`, `endBatches`, tiempo de la pasada, tiempo del render individual, `reefModules` y pico de criaturas pendientes. No hace falta activar esto para jugar y es recomendable desactivarlo tras medir.

## Pruebas añadidas y pendientes

* `BiomassIdCache0796Test`: UUID deterministas compatibles con el guardado, incluidas claves negativas y máximas.
* `RenderCandidateIndex0796Test`: exhaustividad del predicado de selección para masas negativas, cero, subnormales y positivas, igual al de la revisión anterior.
* Validación sintáctica realizada: 1087 archivos Java, 0 errores de parseo, no de resolución de tipos.
* Validación de recursos: 6392 archivos de `src/main/resources`, 147758189 bytes presentes y **comparados byte por byte** con el ZIP original. No se modifican texturas, modelos, sonidos ni animaciones.
* **Pendiente indispensable:** `gradlew.bat --offline test`, `gradlew.bat build` (sin `--offline` si no se han descargado dependencias), GameTests de la simulación, prueba gráfica y flamegraph en «El Kariba».

## Por qué no se han incorporado otras propuestas

No se ha implementado paralelización del renderer GeckoLib, instancing de colonias, traslado de rasterización GPU a CPU, sustitución de `endBatch()` por agrupaciones, deduplicación dinámica de texturas bajo resource packs, reescritura de 282.760 cohortes genéticas, reorganización de la cola ecológica ni un nuevo contrato de la barra de carga. Cambiar estas rutas sin poder ejecutar compilación NeoForge + GameTests + comparativas de render supondría un riesgo serio de diferencias en el gameplay, las transparencias, la genética o la persistencia. **La presente entrega es una primera revisión parcial y verificable, no la aplicación completa de todas las ideas.**

## Compilación

En Windows con Java 21 y red disponible, abrir una terminal en la raíz del source completo y ejecutar:

```
gradlew.bat architectureCheck test
gradlew.bat -PwithPsychology assemble
```

Copiar únicamente los JAR definitivos de `modules/*/build/libs/` que NO terminen en `-sources.jar` ni `-javadoc.jar`, junto con las dependencias correctas de la misma versión. El paquete aún no contiene ningún JAR nuevo: `services.gradle.org` devuelve `UnknownHostException` en el entorno de construcción de esta revisión.
