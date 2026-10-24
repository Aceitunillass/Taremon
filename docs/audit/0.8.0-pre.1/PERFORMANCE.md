# Rendimiento medido — 0.8.0-pre.1

## Entorno y alcance

Java 21.0.2, Gradle 8.12, NeoForge 21.1.249, Linux, cuatro procesadores visibles para las JVM; OpenGL de software Mesa en EGL/GLX para las pruebas gráficas. El portátil objetivo con GTX 1050 no está disponible. No se atribuye una ganancia de FPS al equipo del usuario ni se afirma haber medido VRAM física.

Las mediciones siguientes se realizaron antes de A16/A18/A19; el código gráfico medido es idéntico al entregado. A16 añade el rechazo de claves inválidas y conserva exhaustivamente los índices válidos; A18 solo cambia la preparación de pruebas; A19 mueve un helper de inicialización, sin cambiar el esquema o cálculos genéticos. No se presenta una medición anterior como si hubiese sido repetida después de esas correcciones. Los CSV y JFR filtrados acompañan esta entrega. Se eliminaron de las grabaciones únicamente eventos que revelaban variables del entorno, propiedades y comandos del host; se conservan eventos de ejecución, heap y GC. Las métricas se calcularon sobre los registros originales.

## Corrección algorítmica nueva: retención de celdas de macroalgas

`BiologyRenderer` ya construía un HashSet para retener geometrías, pero retenía la otra caché mediante una lista: una búsqueda lineal por cada entrada residente. Ahora reutiliza ese mismo conjunto para ambas retenciones. La pertenencia de cada celda es idéntica; no cambia la selección, las frondas, las poses, la luz ni el orden de emisión.

Benchmark Java del mismo kernel con entradas iguales, ocho calentamientos y 24 muestras alternadas por implementación. Se mide CPU del hilo y bytes asignados dentro de la operación; no el fotograma completo. La copia del mapa de entrada queda fuera de ambos tiempos. Percentiles según posiciones del CSV/harness (mediana ordenada y muestra 22 de 24 para p95).

| Celdas residentes | Lista anterior p50 / p95 ms | Conjunto reutilizado p50 / p95 ms | Asignación p50 en ambas, bytes |
|---|---:|---:|---:|
| 256 | 0.147890 / 0.281709 | 0.056645 / 0.085287 | 9,216 |
| 1,024 | 0.585572 / 0.736006 | 0.090665 / 0.200869 | 36,416 |
| 3,751 | 4.003990 / 5.708136 | 0.081692 / 0.160369 | 135,744 |
| 15,625 | 78.119403 / 121.357016 | 0.350081 / 0.499474 | 559,712 |

Son tamaños de un microbenchmark de retención, no una afirmación de que todas esas celdas se rendericen en cada frame de una partida. Se conserva la aserción de igualdad del conjunto final en cada muestra. El ahorro procede de pasar de búsquedas cuadráticas a pertenencia hash; la asignación del conjunto ya existía y no disminuye.

## Renderer real y equivalencia

Se ejecutaron las clases nativas de render con shader/atlas/buffers reales, incluyendo `NativeMacroCullingTest` y las regresiones de capas del Sea snail. Comparan atributos y píxeles por frame contra controles concretos. Los controles que incorpora cada clase son implementaciones históricas de esas fixtures, **no necesariamente el source adjunto inmediatamente anterior**; no se atribuye a esta prerelease todo el ahorro control/current que muestran.

En la columna `current_cpu_ns` de macro-culling, descontados 20 frames iniciales y con 100 muestras: source recibido p50/p95 1.686330/5.976085 ms; prerelease 1.222956/3.746287 ms. Asignación p50: 625,440/623,112 bytes; GPU de software p50: 0.278026/0.232970 ms. Son dos ejecuciones de laboratorio y tienen ruido; la prueba causal más precisa del cambio nuevo es el kernel anterior. La prueba nativa conserva 12,096 bytes de vértices y sus comprobaciones visuales. No se utiliza el valor GPU de Mesa como predicción de la GTX.

## Simulación celular y codec, misma entrada

Se fijó únicamente el UUID de la fixture para hacer deterministas ambas ejecuciones, manteniendo producción base intacta. Cada escena mide 1,000 pasos con presupuesto de 160 avances celulares por paso. No es la actualización de todas las entidades del mundo ni tiempo total del tick del servidor. La escena cúbica 93 es una carga deliberada; no se cambió el Anchor predeterminado de 75.

| Escena | Base p50 / p95 ms | Nueva p50 / p95 ms | Codec p95 base / nueva ms | Bytes de codec, ambas |
|---|---:|---:|---:|---:|
| Vacía | 0.000130 / 0.000180 | 0.000130 / 0.000190 | 0.137196 / 0.323607 | 2,650 |
| Parcial, 3,751 celdas / 128 colonias | 0.455014 / 1.650640 | 0.631349 / 1.657632 | 3.587250 / 5.623604 | 718,310 |
| Densa, 29,791 celdas / 1,024 colonias | 2.004782 / 3.580620 | 2.020698 / 3.702666 | 2.389110 / 2.750615 | 723,586 |
| Dos Anchors densos | 3.466999 / 7.170543 | 3.450056 / 6.174783 | 2.908891 / 2.316122 | 1,447,167 |

Los cuatro SHA-256 del NBT final son exactamente iguales entre ambas producciones (`ecology-differential.json`). Las variaciones temporales son mixtas; **no se afirma una aceleración de la simulación celular o del codec**, que no fueron reescritos. La igualdad no prueba equivalencia de una trayectoria anual de toda la fauna. La reparación respiratoria de ballenas cambia intencionadamente el comportamiento defectuoso.

## Heap y GC registrados con JFR

Estas cifras corresponden a la JVM completa de los benchmarks, incluyendo arranque, carga de clases y varias escenas; no son pausas medidas del cliente mientras se juega.

| JVM | GCs base / nueva | Suma de pausas base / nueva ms | Mediana de pausa base / nueva ms | Máximo heap usado muestreado base / nuevo bytes |
|---|---:|---:|---:|---:|
| Shores | 38 / 37 | 988.798 / 1,044.708 | 16.574 / 15.717 | 1,144,749,664 / 1,197,464,424 |
| Environment | 7 / 7 | 21.131 / 17.511 | 3.530 / 2.429 | 72,843,320 / 65,519,072 |

El máximo individual de pausa Shores fue 85.784 ms en base y 123.173 ms en nueva. No hay evidencia suficiente para afirmar menor presión general de GC o ausencia de stutter. El alcance pequeño y el arranque dominan parte de esas cifras. Las pruebas gráficas aparte verifican eliminación real de buffers/fences; no son una medida de VRAM a largo plazo.

## Pendiente en el equipo objetivo

Repetición de cámara fija con y sin macroalgas en copia del mismo mundo; frame time p50/p95/p99, 20 TPS bajo carga real, VRAM, working set del cliente y guardados grandes; prueba larga de alta población y subida desde el abismo. No se inventa una mejora de 5–8 FPS ni se reduce la población para obtenerla.
