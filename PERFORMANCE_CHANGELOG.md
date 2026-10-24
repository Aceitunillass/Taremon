# PERFORMANCE_CHANGELOG — 0.7.9.7 OPT MACRO

Fecha: 22 de octubre de 2026. Build: `0.7.9.7-OPT-MACRO-20261022`.

## Base y límites del cambio

Base única: `Taremon_0.7.9.7_OPT_SOURCE.zip`, SHA-256 `4cbb31b3fe31ae498145476f0250462a93d15119e303d3b883e0498d8d918edf`.
Se siguió el orden del paquete adjunto, dando prioridad a macroalgas. No se abrió ni modificó El Kariba. No se cambian gameplay, genética, física, presupuesto ecológico, densidad, animaciones, modelos, texturas, datos de organismos, UUID, cohortes ni formato NBT.

Los 6.392 recursos de producción coinciden con la base. Los JAR de Core, Environment, Biology y Psychology son idénticos byte a byte a los de la entrega inicial; los cambios de producción se limitan al cliente de Shores y a su identificador de build. No se añadieron bibliotecas.

## 0. Parche incluido

Aplicación limpia del parche Java proporcionado, sin duplicarlo:

- `View.visible()` conserva la instancia de la celda estática cuando el historial pertenece a otro organismo. Conserva la interpolación por UUID y el caso de cero negativo.
- `hasActiveMotionInterpolation()` permite dejar de actualizar la geometría cada frame cuando termina la interpolación. `BioTime`, `FlowData` y el dibujo del shader continúan sin reducir su frecuencia.
- Prueba nueva del parche ejecutada, junto con las pruebas anteriores de interpolación y presentación.

Correcciones adicionales necesarias: el parche retiraba `hasMovingIndividuals()`, que todavía usa el renderer de referencia de las pruebas; se conservó la API con su implementación previa, sin modificar esa prueba. Se añadió una actualización final cuando la interpolación cruza su tiempo límite, para no dejar el último estado fraccional hasta el siguiente chequeo periódico.

## 1. Páginas espaciales de macroalgas

Solo se particionan las caras que ya cumplen `residentVegetation(Face)`. Tiles locales de 12×12×12 bloques, claves enteras estables y registro de fragmentos mediante `LinkedHashMap`. Se conservan todos los vértices, UV, normales, colores, materiales y parámetros de movimiento.

Una primera variante que reunía caras no consecutivas del mismo tile produjo una diferencia real de píxeles en el fotograma 11 y fue rechazada. La versión entregada conserva también el **orden global de las caras**: cada fragmento consecutivo pertenece a un tile, con parte numerada estable. Las páginas translúcidas conservan su partición y clasificación anteriores.

Cada página residente tiene AABB calculado de sus vértices y margen de 0,35 bloques, superior a la desviación local del shader original. Una cara con desplazamiento de transferencia queda sin este culling local. El AABB se transforma con el origen del Anchor, se memoriza y se comprueba con el frustum real antes de dibujar. Las posiciones mundiales se invalidan si cambia ese origen.

Para evitar demasiadas llamadas pequeñas: por debajo de 1.024 caras residentes, o si la partición exige más de 128 páginas, se mantiene la partición contigua anterior por `FACE_LIMIT`. El fallback conserva todas las caras; no es LOD ni reducción de vegetación. No se incrementa el presupuesto ecológico ni se limitan organismos.

Las páginas reutilizan su VBO por clave estable; los sustituidos se cierran. `clear()` cierra todos los VBO, y la ruta existente de descarga de Anchor/dimensión lo invoca. La descarga/recarga de celdas invalida la selección; los recursos recargados fuerzan reemplazo por época de material, manteniendo las mallas anteriores hasta tener sus sustitutas iluminadas, como en la base.

## 2. Evitar trabajo sobre residentes inmóviles

- Clasificación residente/no residente por celda memorizada por identidad de la lista inmutable del caché geométrico.
- Si un propágulo regenera su propia celda, se comparan exactamente las caras residentes de esa celda; si son iguales se conserva su lista. No se vuelve a clasificar cada cara de todo el bosque.
- El plan de páginas residente solo se rehace si cambia realmente alguna lista residente. Un movimiento ajeno no reemite sus caras.
- Los vértices residentes conservan una correspondencia inmutable con sondas de iluminación únicas. El registro global continúa respetando el orden y el primer representante originales, pero no solicita luz una vez por cada vértice residente en cada actualización.
- Las luces de cada página se reutilizan si su revisión o sus valores siguen iguales. Cambiar una sonda ajena no regenera la matriz de luces de todos los vértices residentes.
- `Mesh.same`, las firmas ópticas y las comprobaciones exactas se mantienen. El atajo de identidad exige las mismas listas y luces inmutables, anclaje y época de material; no sustituye verificaciones por hashes nuevos.

Se conserva el muestreo real de luz, su presupuesto y su calendario. No se congelan luces. El registro `begin/end` sigue existiendo para reconciliar sondas dinámicas y residentes, pero las residentes se registran por sondas únicas, no recorriendo cada cara. La geometría canónica de una celda que cambia sigue pudiendo reconstruirse; este cambio no introduce un segundo emisor biológico.

Coste de memoria: una correspondencia de 4 bytes por vértice residente, más sondas únicas y metadatos de páginas, a cambio de menos trabajo y asignaciones repetidas. El registro global no duplica esa correspondencia por vértice. Son cachés locales del renderer, liberadas en `clear()`; no se almacenan en la partida.

## 3. Instrumentación

Se amplía la flag existente `-Dtaremon.render.profile=true`. Cada 240 frames, junto al resumen de transparencias, aparece un resumen de Biology con:

- `macroalgaeAvg`: media de organismos de los Anchors evaluados en la pasada opaca.
- `opaqueFacesConsidered/Drawn/Culled`: caras consideradas, enviadas y descartadas durante la ventana.
- `pagesRebuilt/Reused`, bytes de vértices subidos, tiempo CPU de actualización y dibujo.
- Solicitudes/registros de sondas y muestras de iluminación.

El resumen original mantiene `transparentDraws`, `endBatches`, `scopedFinishes`, tiempo y módulos reef. Los tiempos son de CPU, no tiempos GPU. No hay logs por frame, lecturas GPU bloqueantes, `glFinish` ni objetos de diagnóstico creados por frame. Los cronómetros adicionales solo se activan con la flag; se conserva el cronómetro previo de presupuesto de precarga.

## 4. Resto de optimizaciones: estado real

| Área | Estado y razón |
| --- | --- |
| Transparencias | La base ya evitaba recorridos vacíos de buffers fijos, mantenía outlines y orden. Se conserva. No se eliminan más límites de dibujo sin un perfil de cliente que justifique su equivalencia. |
| Colonias adheridas | Se mantiene la invalidación por eventos/revisión y el barrido de seguridad cada 200 ticks. No hay barrido por cada consulta estable. Alargar ese plazo sin probar todos los loaders podría retrasar altas/bajas: pendiente. |
| Reef | Se mantienen los modelos baked y los bounds ya cacheados. Cachear más matrices/poses requiere demostrar que el estado no es mutable ni animado: pendiente, no se comparte estado GeckoLib. |
| Esqueletos | La base ya consulta el AABB local con el índice de Minecraft, limita el trabajo existente a ocho vecinos y termina al encontrar bloqueo. No se añade un índice que pueda reordenar impulsos físicos. |
| Precarga/barra | Se mantienen las claves del caché geométrico utilizado por el renderer. No se afirma que la barra espere a tener todos los VBO iniciales listos; ese cambio de coordinación de inicialización queda pendiente. |
| Texturas/modelos | Atlas y baked existentes reutilizados. No se deduplican recursos distintos solo porque sus bytes actuales coincidan: un resource pack puede sustituirlos independientemente. |
| Plancton | `PlanktonColony.observe()` revisado; sin perfil temporal de un ecosistema vivo no se le atribuye esta pérdida de FPS. Sin cambios de almacenamiento, cohortes, RNG o cadencia. Perfil adicional pendiente. |
| Workers CPU | No introducidos: el trabajo actual se mantiene en su hilo original. Una construcción paralela determinista queda pendiente de una medición que justifique su complejidad. |

## 5. Validación

Comando real equivalente al solicitado, Java 21.0.2 / Gradle 8.12 / NeoForge 21.1.249:

```
./gradlew -PwithPsychology clean architectureCheck test assemble --no-daemon --stacktrace :taremon-shores:nativeGraphicsTest
```

**BUILD SUCCESSFUL**, 40 tareas ejecutadas. Cinco módulos compilados y ensamblados desde limpio. No se usó `-x test` ni se modificaron expectativas anteriores para conseguir verde.

| Suite | Passed | Failed | Condicionales no ejecutadas en esa suite |
| --- | ---: | ---: | ---: |
| Core | 200 | 0 | 0 |
| Environment | 151 | 0 | 14 |
| Biology | 153 | 0 | 0 |
| Psychology | 52 | 0 | 0 |
| Shores estándar | 1.065 | 0 | 10 |
| Shores gráfica aislada | 10 | 0 | 0 |

**Total: 1.631 pruebas ejecutadas y aprobadas, cero fallos.** Las diez gráficas de Shores desactivadas en la tarea estándar se ejecutaron y aprobaron en `nativeGraphicsTest`; no están omitidas. Quedan sin ejecutar catorce pruebas gráficas opcionales de Environment, módulo no modificado, condicionadas en la base a su flag de gráficos nativos. No se han deshabilitado pruebas nuevas. Sus nombres exactos y los XML completos figuran en `docs/validation/macro0797/results.json` y `junit/`.

Se ejecutaron específicamente las pruebas solicitadas: `PropaguleInterpolationTest`, `Beta3245GeometryParityTest`, `AlgalPresentation050Test`, `AlgalSurface076Test`, `AlgalOpacity077Test`, `AlgalSway078Test`, `NativeAlgalRender050Test`, `OpaqueVegetationRecoveryTest` y las existentes de transparencias/colonias.

La nueva prueba nativa compara con una copia congelada del renderer del source inicial. Usa el atlas de algas y el shader real, 256 algas densas y un propágulo. Compara píxeles con y sin culling, y atributos completos de vértices, en 120 fotogramas con 24 direcciones horizontales, FOV de 20/90 grados y alturas por encima/debajo del plano de plantas. Incluye reloj visual detenido, cambio de luz, descarga/recarga parcial de celdas, recarga de recursos, cambio del origen mundial y cierre de VBO. Se verifica que el culling descarte páginas realmente. Otra prueba cubre la envolvente de vaivén en las seis orientaciones de soporte y el límite de páginas.

No se modificaron pruebas anteriores salvo las adiciones indicadas por el parche y la prueba adicional del estado final de interpolación. Las adaptaciones del nuevo fixture de reload corrigen su modelo simulado: `getQuads()` devuelve una lista válida, no `null`; no se modifica producción para aceptar un modelo inválido.

Auditoría de archivos y JAR: 6.392 recursos, 1.989 JSON y 635 referencias resueltas; sin errores. Sin GameTests ni estructuras de prueba dentro de los JAR de instalación.

## Medición controlada y límites

EGL/OpenGL nativo sobre **llvmpipe**, framebuffer de 128×128; no es una GTX 1050 ni un cliente interactivo. Prueba controlada de fase 2, comparando el renderer base con el actual en el mismo proceso; medianas tras calentamiento, con un propágulo en movimiento:

| Métrica por actualización/fotograma de la prueba | Renderer base | Optimizado |
| --- | ---: | ---: |
| CPU de actualización | 2,774 ms | 1,773 ms |
| Bytes asignados durante actualización | 1.077.120 | 624.088 |
| Tiempo GPU de dibujo medido por query nativa | 0,415 ms | 0,359 ms |

CSV crudos y entorno en `docs/validation/macro0797/benchmarks/phase2/`. También se conserva la evidencia de la fase 1 y de la prueba final extendida. El coste de más llamadas se limita mediante los fallbacks descritos; la variante conservadora redujo el tiempo nativo de dibujo tanto en las vistas estrechas como en las amplias de esta prueba. Eso no prueba una ganancia universal para cualquier distribución o hardware.

**No se afirma haber recuperado los 5–8 FPS en tu equipo.** No se ha comparado mirando algas/frente a otra zona en tu partida, ni se ha validado visualmente un cliente completo con agua real o shaders externos. La cámara situada por debajo de las plantas en EGL no sustituye esa prueba submarina completa. No se ha ejecutado una prueba anual ni se ha abierto El Kariba.

## Entrega y reproducción

- JARs de los cinco módulos propios; conservar GeckoLib 4.8.4 ya instalado y no duplicar versiones.
- Source completo y parche aplicable contra el source inicial exacto indicado arriba.
- Resultados XML, logs y mediciones en el ZIP de pruebas y dentro del source.
- Este changelog describe los cambios de esta variante; los informes anteriores conservados en el source son históricos.

Las pruebas nativas requieren EGL/OpenGL y recursos del cliente de Minecraft. Puede indicarse el recurso local mediante `-PclientResources=/ruta/absoluta/client-resources.jar`. Los scripts/proxies/agente utilizados para adaptar el compilador a este contenedor son solo del entorno de construcción y no se incluyen en los JAR.
