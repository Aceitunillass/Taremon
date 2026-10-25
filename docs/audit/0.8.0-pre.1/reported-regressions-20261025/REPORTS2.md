# Taremon Shores 0.8.0-pre.1 — REPORTS2

Código: `d7dacb8b05c3f00535274200b3cc94441509e956`.
Base: `8baed8478ae38c2aa2a1fb01c881046ce26af932`.
Minecraft 1.21.1; NeoForge 21.1.249; Java 21; Gradle 8.12; cinco módulos.

## Cambios entregados

**Recuperación de anémonas sin teletransporte.** `CnidarianSpace.repair` buscaba un soporte libre y ejecutaba `setPos` directamente, desplazando la colonia hasta dos bloques en una sola actualización. La recuperación ahora desprende el anclaje y proporciona un destino al objetivo existente `SEEK_SUPPORT`. La entidad se desplaza mediante su motor físico normal y solo se readhiere sobre un soporte libre real. Se conservan UUID, genoma, número de pólipos y masa al iniciar la recuperación.

**Llegada precisa al soporte.** El buscador podía dar por terminada una ruta cuando aún faltaban unos 0,316 bloques. Para pólipos móviles se conserva el destino hasta llegar al contacto; el motor limita el último paso a la distancia restante. No se cambian velocidades, coeficientes de gravedad, corrientes ni la tolerancia ordinaria de medusas y plánulas.

**Consultas locales de propágulos.** Las búsquedas repetían un barrido global de propágulos para cada muestra de una ruta. `PropaguleQuery` construye un índice efímero dentro de una operación de búsqueda de solo lectura y conserva exactamente el predicado anterior de intersección. Las tres primeras consultas siguen siendo lineales: un paso de movimiento aislado no paga la construcción del índice. Este se libera al cerrar la operación y no conserva posiciones obsoletas entre movimientos o ticks. Hay un recorrido lineal de respaldo para coordenadas no representables o consultas muy grandes. La malla ambiental sigue siendo de 3×3×3 bloques.

**Eliminación de una comprobación redundante.** `SessileReproduction.free` repetía una comprobación de distancias más débil después de que `SessileClearance` ya hubiera validado las mismas colisiones. Se conserva la comprobación de volúmenes y se elimina solo el barrido redundante.

Nueve archivos cambian respecto a la base: seis de producción y tres de pruebas. No se editan assets, modelos, texturas, genética, fisiología ni formato de guardado. No hay multiplicadores de alimentación, curación o población. El arreglo anterior de la cabeza del baby sea snail y del establecimiento de propágulos sigue incluido.

## Validación de la entrega

| Comprobación | Resultado |
|---|---:|
| Compilación de los cinco módulos | Correcta |
| Pruebas normales ejecutadas | 1.693 |
| Pruebas gráficas EGL ejecutadas | 36 |
| Fallos finales de JUnit | 0 |
| GameTests seleccionados | 7 superados |

Las 36 omisiones de la tarea normal son exactamente los 36 identificadores ejecutados con EGL en JVM separadas. No equivalen a 36 pruebas sin ejecutar. Gradle reutiliza resultados de tareas sin cambios; los XML conservan sus fechas de ejecución.

Los siete casos de servidor comprueban:

1. Recuperación física de una anémona inicialmente solapada hasta que vuelve a adherirse en un sitio libre. Comprueba cada paso, no solo el estado final.
2. Conservación de identidad y materia en la reparación de colocaciones antiguas y pólipos solapados.
3. Reacción del forager fish a un ataque real en las veinte fases posibles de mantenimiento. Se mide tras ocho actualizaciones reales de cada entidad, no tras ocho ticks del framework.
4. Contacto obligatorio antes de adherirse a una concha distante.
5. Liberación de una puesta pagada de reef echinoderm sin volver a cobrarla a la madre y posterior alimentación mediante el selector y ejecutor reales.
6. Consumo del reef equivalente para el mismo intervalo de alimentación, aunque se divida en deltas distintos.
7. Establecimiento de un propágulo antiguo con idoneidad adulta nula, conservando la biomasa pagada.

En el caso de recuperación se observaron 41 pasos, un máximo aproximado de 0,019 bloques por paso y un desplazamiento total de unos 0,72 bloques. Son medidas de una prueba controlada del motor del servidor, no una observación interactiva del cliente.

**Control negativo:** al restaurar únicamente la rutina anterior de `CnidarianSpace`, el nuevo caso falla al detectar el cambio instantáneo de posición. Restaurando el arreglo vuelve a pasar. El assert anterior que exigía una reparación instantánea se sustituye por el inicio de una recuperación sin movimiento instantáneo; el nuevo caso conserva la comprobación de que finalmente termina en un soporte realmente libre.

**Equivalencia del índice:** consultas aleatorias, contacto exacto entre caras, exclusión del propio UUID, coordenadas trasladadas, datos no representables y nueva operación tras un movimiento se contrastan con el predicado lineal anterior. En la muestra de 10.001 propágulos y 1.007 consultas se registran 71.253 candidatos examinados; el límite superior del recorrido lineal sería 10.071.007. Esto demuestra reducción del trabajo de búsqueda en esa muestra, no una ganancia de FPS medida en un ordenador de juego.

## Ensayo de oleaje descartado

Se probó reutilizar la ordenación de quads cuando sus distancias eran estrictamente distintas y seguían ordenadas. Las pruebas de equivalencia pasaron, pero la muestra de costa de 75 bloques no reutilizó ninguna de sus 29 actualizaciones de geometría. Por tanto, **ese cambio no forma parte de la entrega**: `WaveQuadOrder` queda igual que en la base y la prueba de ese experimento no pertenece al source final.

El experimento y sus resultados se conservan en la rama `reports2-candidate`, commit `038956ab4227cd4e330b9c23000b47159e1a9f6d`, y en la carpeta `experiment` del paquete. No es un benchmark de FPS del equipo del usuario.

Al retirarlo quedaron clases de prueba obsoletas en los resultados incrementales y dos comprobaciones fallaron con `NoSuchFieldError`. Se conservaron esos logs y se reconstruyeron completamente los outputs de Environment desde el source final. No se excluyeron pruebas del source final ni se rebajaron sus asserts para conseguir el resultado.

## Lo que continúa abierto

- No se han reproducido todos los congelamientos intermitentes del forager en el mundo del usuario. La cobertura de veinte fases no permite declarar imposible ese fallo.
- El caso controlado del reef libera la puesta y recupera reservas comiendo. No demuestra la ausencia de mortalidad posterior por hipoxia, inanición u otras interacciones en un ecosistema completo. No se ha alterado el balance para ocultarlo.
- **Los lagazos del oleaje y de ciertos giros de cámara siguen pendientes.** No se promete recuperación de FPS a partir de la mejora del buscador de propágulos.
- No se ha ejecutado un año ecológico ni toda la batería de 617 GameTests en esta entrega; se ejecuta la selección de siete casos descrita. Los fallos abiertos de auditorías anteriores no se dan por cerrados.
- No se ha iniciado un cliente interactivo para esta entrega. La validación gráfica es EGL y la conductual usa un servidor QA desechable.
- El mantenimiento automático eliminó una copia temporal durante el trabajo. El source se reconstruyó desde el archivo conservado, contrastando sus hashes con GitHub, y los binarios finales se volvieron a compilar y probar. No se entregan los binarios anteriores a esa reconstrucción.
- **El Kariba no se abrió ni se modificó.**

## Contenido e instalación

El ZIP contiene los cinco JAR, este informe, un parche contra la base indicada, SHA-256, resúmenes JSON, XML de pruebas y logs de validación y control. Sustituir las versiones anteriores correspondientes por los cinco JAR de esta misma entrega. Los manifiestos identifican el commit de código indicado arriba; no mezclar paquetes por compartir número de versión.

Source completo: https://github.com/Aceitunillass/Taremon

Reproducción con Gradle 8.12 y Java 21:

```bash
gradle -PwithPsychology -PreleaseRevision=d7dacb8b05c3f00535274200b3cc94441509e956 build :taremon-shores:nativeGraphicsTest :anchorlib-environment:nativeGraphicsTest
gradle -PwithPsychology -PgameTests :taremon-shores:runGameTestServer -PgameTestCases=overlappinganemonerecoversbyphysicalstepsandthenattaches,duplicateplacementandlegacyoverlapkeepmatter,foragerattackmovesateverymaintenancephase,mobileanemonemustreachshellbeforeattachment,reefpaidbirthdoesnotdoublechargeandcanresumefiltering,reeffilteringaccountsforthewholehandlinginterval,anoldpaidalgalsporecanattachbeforeadulthabitatbecomessuitable -PgameTestIsolated=true -PqaTickRate=20 -PgameTestDirectory=/ruta/a/un/QA_desechable
```

Aceptar la EULA en el directorio QA. Nunca usar una partida del usuario como directorio de pruebas.
