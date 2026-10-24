# Taremon Shores — prerelease 0.7.7

Build: `0.7.7-20261020-VISUAL-MOTION`. Base: source 0.7.6 entregado, SHA-256 `0d3dafc79a939759d31a66f2589b81e495709370e7296e05bc3dd5dc5c02b461`.

Minecraft 1.21.1, NeoForge 21.1.249, Java 21 y GeckoLib 4.8.4. Core 2.0.8, Environment 2.0.9, Biology 2.3.3 y Psychology 2.0.2 mantienen sus versiones.

## Resultado y alcance

Se corrigen defectos confirmados en la presentación de movimiento de entidades, la física a velocidades fraccionarias, la oclusión de conchas y el estado de profundidad de materiales transparentes. Se elimina una reconstrucción redundante de geometría por frame en colonias.

Se conservan los archivos de modelos, texturas, animaciones y sus dimensiones de la 0.7.6. La revisión no rediseña animales ni modifica decisiones de IA, necesidades, reproducción, preferencias ambientales, reservas o límites de población. Las correcciones de gravedad sí sincronizan el desplazamiento con la velocidad y pausa de simulación existentes.

**No se ha demostrado que todos los defectos visuales de la grabación estén eliminados.** No se presenta esta revisión como una reproducción completa del mundo del vídeo ni como una medición de sus FPS. Los defectos confirmados y las observaciones pendientes se distinguen abajo.

## Revisión de la grabación

Entrada: «Grabación de pantalla 2026-10-20 140034.mp4», 1918 × 1078, 30 FPS, 196,77 segundos. Revisión mediante hojas de contacto a un segundo, capturas ampliadas y examen del código implicado. El muestreo permite localizar escenas; no equivale a examinar individualmente todos los frames ni proporciona tiempos de CPU/GPU.

| Tramo aproximado | Observación | Diagnóstico y alcance de la corrección |
| --- | --- | --- |
| 0:00–0:28 | Animales pequeños en pendiente y medusa, con cámara inicialmente estable. Movimiento visual discontinuo señalado por el usuario. | Se han localizado entidades sin interpolación de red propia y unificado ese camino. Los animales que heredan de LivingEntity conservan su interpolación vanilla; no se atribuyen todos sus posibles tirones a la misma causa. |
| 0:29–0:48 | Colonias, medusas y transparencias superpuestas; aparece «Saving world» aproximadamente en 0:40–0:42. | Se corrige profundidad de piel transparente y se almacena geometría de conexiones. El guardado puede producir pausas distintas; no se ha desactivado el guardado ni demostrado que sea la causa de todas las pausas. |
| 0:49–1:11 | Primeros planos de almejas, valvas, tejido y contactos con el terreno. | El renderer ya no infiere una cara oculta únicamente por tener un voxel vecino: exige que las caras transformadas coincidan. No se cambia la apertura biológica de las valvas. |
| 1:12–1:35 | Vista superior de medusas, geometría fina y conchas. | La piel translúcida deja de escribir una pared opaca en el buffer de profundidad. Se conservan pruebas contra terreno y anatomía opaca. Falta una comparación de todos los fenotipos animados desde todas las cámaras en el mundo original. |
| 1:36–2:24 | Recorrido por terreno escalonado y agua, cambios de cámara e iluminación. | Se revisan fuentes de gravedad, interpolación y cachés. No hay telemetría de frame time para separar con precisión tirones de cámara, servidor, render y codificación del vídeo. |
| 2:25–2:51 | Primer plano del cangrejo en una repisa y otras criaturas cerca de bloques. | No se redimensionan hitboxes ni modelos a partir de una perspectiva de vídeo. Los contactos concretos de esa escena no se dan por corregidos sin reproducir posición, orientación y estado de sus participantes. |
| 2:52–3:16,77 | Conchas en pendiente, cambios de ángulo, salida/entrada al agua y menú de pausa. | Se corrige la conservación de caras durante crecimiento/daño, la física fraccionaria y la pausa de conchas libres. Las transiciones del agua y posibles interpenetraciones restantes no se declaran resueltas por estas correcciones. |

Las líneas blancas aisladas de la grabación no se han eliminado por su apariencia: sin identificar su sistema emisor no se puede concluir que sean caras defectuosas de un animal.

## Cambios en código

### Movimiento de presentación

`InterpolatedEntity` implementa el destino de red de posición y orientación para entidades que no heredan de LivingEntity. Cada tick cliente avanza una fracción del trayecto pendiente; el renderer sigue interpolando entre ticks. La duración de interpolación cubre también el intervalo de seguimiento registrado de cada tipo: los nidos y huevas que se sincronizan cada diez ticks no completan un lerp de tres ticks para quedarse quietos los siete siguientes. No se aumenta la frecuencia de paquetes. Un paquete que sustituye al anterior parte de la posición visual actual. El giro toma el recorrido angular corto y los teleports de cero pasos cancelan el destino pendiente.

Usan esta base ModularBody, PorousBody, ShellEntity, CarcassEntity, EggClutchEntity, GullNestEntity y ReefSymbiontEntity. Los dos primeros ya tenían implementaciones locales de interpolación, ahora sustituidas por la común. ArticulatedBody y MetabolicBody mantienen la interpolación nativa de LivingEntity. La diferencia responde a su clase de ejecución, no a cuándo se añadió la fauna.

La interpolación no predice rutas, no mueve entidades en el servidor y no atraviesa obstáculos para alcanzar un destino. ModularBody y PorousBody conservan su bloqueo de presentación al pausar.

### Física de objetos ecológicos

- Las conchas libres vinculadas a un Anchor dejan de caer mientras este está pausado. El avance físico utiliza su velocidad fraccionaria y conserva la velocidad al pausar.
- Los cadáveres y nidos sin soporte ya no esperan a que el contador entero de edad complete un tick para mover su cuerpo. A media velocidad pueden avanzar en cada tick de mundo.
- Aceleración, amortiguación y desplazamiento usan el mismo paso fraccionario. Se conservan los coeficientes de gravedad/amortiguación a velocidad normal.
- Decaimiento e incubación mantienen sus contadores y condiciones existentes. Mover un nido sin cuidador no incuba huevos.

### Conchas: oclusión y crecimiento

`ShellFaceOcclusion` compara las cuatro esquinas transformadas de una cara. Un vecino solo puede ocultarla cuando presenta una superficie coincidente y normal opuesta, en el grupo de valva adecuado. Esto evita ocultaciones falsas en fragmentos rotados o de tamaños distintos.

La eliminación global de caras duplicadas se reserva a conchas completas, intactas y minerales. Durante crecimiento, daño o reemplazo por tejido se conserva quién posee cada cara; una cara duplicada se suprime únicamente si su propietario anterior está presente, expuesto y en el mismo material. Si desaparece ese fragmento, reaparece la cara del que permanece. Las vistas previas y el renderer comparten estas reglas.

### Transparencia

`CreatureTranslucency` conserva shader de entidad, luz, overlay, mezcla alfa, ordenación de quads, ausencia de backface culling y prueba de profundidad LEQUAL. Cambia la máscara de escritura a COLOR_WRITE para las pieles ya transparentes. Así una superficie transparente no bloquea como un sólido los fragmentos que se dibujan después.

Las pasadas opacas de ojos/órganos y los materiales opacos existentes se conservan. Los materiales se almacenan por textura y la recarga de recursos invalida la caché. Esta técnica no garantiza una ordenación perfecta entre todos los materiales transparentes independientes, agua incluida; no es transparencia independiente del orden.

### Trabajo redundante

Las conexiones de estolones se generaban con listas y arrays nuevos en cada render de colonia. Ahora se generan cuando cambia la descripción de nodos recibida y se reutilizan durante los frames siguientes. No se reduce la densidad, cantidad de organismos ni frecuencia de animación.

## Validación

Los resultados verificables y los registros de esta compilación están en `docs/validation/0.7.7/`.

- **1.566 tests JUnit: 0 fallos, 0 errores, 0 omitidos.** Incluyen 14 regresiones nuevas de esta revisión. Las tareas de los módulos sin cambios conservan sus resultados válidos y aparecen UP-TO-DATE en el build final.
- **3 GameTests nuevos: los tres requeridos pasaron**, sobre un mundo QA generado con entidades y colisiones reales. Se ejecutan a 1.000 ticks de mundo por segundo mediante la instrumentación de pruebas ya existente; cada test fija explícitamente la tasa del Anchor.
- **El cierre del servidor QA no terminó limpiamente**: después del resultado correcto quedó ejecutando descarga de chunks en `ChunkMap.scheduleUnload`. Se interrumpió con SIGINT (salida 130). Esto no invalida las aserciones completadas, pero tampoco certifica un cierre limpio ni una sesión prolongada en el mundo original.
- `source_audit.py --archives`: cinco JAR de producción comprobados, 6.391 recursos y 635 referencias resueltas. Las seis dependencias instalables incluyen además GeckoLib sin cambios.
- `architectureCheck` y build completo con gráficos nativos habilitados: correctos.

Microprueba del componente de conexiones, 20.000 consultas a una colonia mínima con nodos sin cambios (incluye consumo de identidad para impedir eliminación por el compilador):

```text
STOLON077_COMPONENT_ONLY calls=20000 old_ns=15689608 cached_ns=1978893 old_allocated_bytes=4805656 cached_allocated_bytes=0 checksum=38476160132355
```

Compara la expresión anterior que generaba conexiones en cada llamada con la caché utilizada ahora. Es una sola ejecución de componente, sin intervalos de confianza: no mide un frame completo, carga ecológica, red ni FPS del jugador. La regresión funcional confirma que cambiar la forma recibida reconstruye las conexiones.

Durante el desarrollo se corrigieron también fixtures de prueba: acceso a registros NeoForge en el JVM unitario, sincronización del estado GL entre contextos EGL y eje vertical de un nodo de colonia. El primer lanzamiento de GameTest filtraba el namespace de la plantilla y no ejecutó tests; la ejecución documentada arriba utiliza la plantilla QA en su namespace propio.

Incluye regresiones de posición/orientación, teletransporte, pausa visual, oclusión transformada, reaparición de caras después de daño, separación de materiales, estado OpenGL de profundidad y caché de conexiones. Las pruebas gráficas usan EGL/software OpenGL: comprueban código nativo real, pero no representan los FPS de un ordenador de juego ni una sesión manual en el save original.

La auditoría estructural revisa 1.276 geometrías, 25.401 huesos y 33.244 cubos, sin hallazgos en las reglas de estructura y UV implementadas. Esto **no prueba** ausencia de intersecciones durante animaciones ni de todo z fighting. El contrato de recursos valida 6.391 archivos y sus referencias; solo cambia el metadato de versión del mod en recursos de producción.

## Instalación y compatibilidad

Cierra Minecraft y sustituye los seis JAR del paquete anterior por los de `Taremon_0.7.7_JARS.zip`. No dejes ambos Shores instalados. GeckoLib se incluye con la misma versión requerida. El paquete SOURCE contiene el proyecto y la validación; no debe copiarse a `mods`.

Se conservan IDs de entidades, formatos de guardado y protocolos de datos. No hace falta regenerar el mundo ni rellenar celdas para aplicar estas correcciones. Cliente y servidor deben usar el mismo paquete.

## Límites pendientes

No hay una medición comparable de FPS/percentiles en el ordenador de la grabación. La supresión de trabajo redundante y los defectos corregidos están identificados; no se promete una ganancia numérica de FPS.

Las interpenetraciones concretas, desapariciones que persistan con el nuevo material, contactos de alas/patas y cualquier problema de agua requieren reproducción dinámica adicional antes de considerarlos cerrados. No se han ocultado esos posibles fallos rediseñando modelos, suprimiendo apéndices o modificando mecánicas.
