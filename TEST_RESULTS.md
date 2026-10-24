# Resultados — 0.7.9.7 OPT SNAIL LAYERS / ALGAE2

Identificador del JAR de Shores: `0.7.9.7-OPT-SNAIL-LAYERS-ALGAE2-20261023`.
Base: entrega anterior OPT BABY ALGAE; se mantienen las correcciones de OPT CRITICAL.

## Ejecutado y aprobado

Java 21.0.2; Gradle 8.12; Minecraft 1.21.1; NeoForge 21.1.249; GeckoLib 4.8.4.

`build :anchorlib-environment:nativeGraphicsTest :taremon-shores:nativeGraphicsTest -PwithPsychology -PclientResources=<recursos 1.21.1>`: BUILD SUCCESSFUL. Incluye architectureCheck y los cinco módulos.

1.674 invocaciones JUnit aprobadas, cero fallos/errores. Las 34 entradas gráficas condicionales omitidas en las tareas ordinarias se ejecutaron y aprobaron en tareas EGL separadas; no representan 34 casos pendientes. Las tareas de módulos sin cambios reutilizan sus resultados válidos cuando Gradle las marca UP-TO-DATE.

| Módulo / tarea | Aprobadas | Condicionales omitidas |
|---|---:|---:|
| AnchorLib / test | 200 | 0 |
| Biology / test | 153 | 0 |
| Psychology / test | 52 | 0 |
| Environment / test | 157 | 20 |
| Shores / test | 1.078 | 14 |
| Environment / nativeGraphicsTest | 20 | 0 |
| Shores / nativeGraphicsTest | 14 | 0 |

### Nuevas regresiones de esta entrega

**NativeSnailLayeringTest — 4 casos EGL:**

1. Reproduce el rechazo de profundidad del interior cuando se dibuja primero la concha transparente. La cola corregida coincide píxel a píxel con la referencia correcta en 24 envíos alternando el orden de cuerpo/concha.
2. Dos individuos: toda anatomía opaca precede a las pieles; cada cuerpo se dibuja antes de su propia concha; igualdad de píxeles con referencia.
3. Límite temprano de contornos: prepara anatomía una sola vez, sin repetirla en el límite normal.
4. Una concha marcada para contorno no puede enviarse antes de su cuerpo sin contorno. Prueba de planificación de grupos con marcador de tipo OutlineBufferSource; no verifica la composición visual final del contorno del cliente completo.

La prueba usa buffers y contexto OpenGL reales y geometría de capas simplificada para aislar el fallo de profundidad. No es un lanzamiento del cliente completo ni renderiza el modelo/textura real del caracol. Las pruebas existentes de geometría, texturas y materiales siguen pasando.

**AlgalRebalanceTest — 5 casos:**

- Umbrales menores de algas con madurez, masa y soporte obligatorios; corales conservan sus requisitos.
- Progreso del inspector, periodo real y progreso guardado coherentes, con resultado normalizado 0–1.
- Mejor afinidad y rendimiento mineral; consumo limitado por recursos y fijación externa declarada.
- Los siete morphs producen su primer propágulo pagado sin forzar edad adulta, reservas ni progreso. Frontera explícita: oxígeno mantenido en 0,9 y minerales en 10, luz alternada día/noche. Primer nacimiento a 7580 ticks en cada morph. No extrapolar esa frecuencia a cualquier ecosistema cerrado.
- Balance de materia cerrado durante luz/oscuridad, salvo fijación fotosintética externa registrada.

Se actualizó la expectativa numérica de `ProducerRebalanceTest.macroalgaeUsesOwnRateAndCost` exclusivamente para la nueva afinidad y coste solicitados. Permanecen las aserciones exactas y las tolerancias; no se excluyó ni desactivó ninguna prueba existente.

### Servidor real

`runGameTestServer -PgameTests -PgameTestNamespaces=taremon_baby_algae_fix_qa`: BUILD SUCCESSFUL. Una GameTest adicional aprobada con el código actual. Verifica que un progenitor preparado en una piscina de un bloque de profundidad libera un propágulo sumergido, paga la masa una sola vez y conserva su identidad al guardar/cargar. Mundo sintético aislado, no El Kariba. Esta prueba prepara explícitamente la madurez/progreso del progenitor para aislar la salida física; el desarrollo natural está cubierto por la prueba controlada anterior.

### Empaquetado

- Auditoría `source_audit.py --archives`: 6.392 recursos de ejecución, 1.989 JSON, 635 referencias y cinco JAR; sin errores.
- Ninguna textura, geometría, animación, shader o recurso de producción cambió respecto a la entrega anterior. No se modificó el contrato de hashes para aceptar diferencias visuales.
- 1.091 clases verificadas byte a byte contra los archivos compilados: Core 186; Environment 205; Biology 117; Psychology 21; Shores 562. Sin GameTests en JAR instalables.
- `git diff --check`: aprobado.

## Pendiente / límites

- Confirmar en el cliente interactivo del usuario el golpe a varias crías, cambios de cámara y contornos con su instalación y partida exactas. Se corrigió y reprodujo una causa concreta de capas; no se afirma haber repetido su grabación dentro del cliente completo.
- Repetir el establecimiento y la frecuencia de reproducción en su ecosistema cerrado, con sus corrientes, luz, minerales y herbívoros. No se ha materializado ni modificado El Kariba en esta tarea.
- No se midieron FPS de su equipo ni se afirma una cifra de mejora de rendimiento.

Ver SNAIL_LAYERS_ALGAE2_CHANGELOG.md para parámetros y cambios técnicos. Los ZIP contienen registros, XML, auditoría, hashes y hojas de revisión del vídeo.
