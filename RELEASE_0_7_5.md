# Taremon Shores — prerelease 0.7.5

BUILD_ID: `0.7.5-20261020-AUDIT`. Fecha: 20 de octubre de 2026.

## Resultado y alcance

Auditoría conservadora sobre el source entregado de 0.7.4: inventario de código y recursos, dependencias entre módulos, pruebas automatizadas, ejecución de escenarios en un servidor Minecraft de validación y revisión dirigida de los caminos donde se reprodujeron defectos. No es una certificación de ausencia de errores ni una medición del mundo del jugador.

Se conservan los modelos, texturas, animaciones, sprites, paletas, proporciones y reglas ecológicas existentes. No se han reajustado velocidades, preferencias ambientales, costes metabólicos, curvas de Utility AI ni tasas reproductivas. Las diferencias funcionales documentadas corrigen fallos de ejecución: atribución de resultados, persistencia visual durante una pausa y deriva de crías que había quedado desconectada tras una migración de guild.

## Defectos reproducidos y correcciones

| Área | Defecto | Corrección y comprobación |
|---|---|---|
| Biology / `AnimalBrain` | Un fallo de locomoción correspondiente a otro objetivo podía cancelar el objetivo actual si compartían acción. Un motivo vacío no proporcionaba un fallo utilizable. | Se comprueban acción **y** destino; se conserva el tipo de fallo como motivo de respaldo. Pruebas de atribución y de consumo único del resultado. |
| Psychology / `ExperienceMemory` | Una memoria comunicada y descartada inmediatamente por baja fuerza dejaba su clave en el conjunto auxiliar de recuerdos comunicados. Ese conjunto podía crecer sin el límite de la memoria real. | Sólo se registra la clave si el recuerdo fue retenido. Prueba con 2.000 entradas débiles y prueba de sustitución por experiencia directa. |
| Environment / `CoastTopologyCache` | El límite basado exclusivamente en referencias a distancias no limitaba los caminos vacíos: no gastan ese presupuesto. | Límite adicional de 4.096 entradas con expulsión LRU, manteniendo el límite existente de referencias. Prueba con 18.000 caminos bloqueados. Se descarta caché derivada, nunca organismos o masa. |
| Shores / reloj visual de biomasa | El evento de tick de cliente sigue llegando con Minecraft pausado. El reloj de interpolación podía continuar avanzando y concluir desplazamientos. | Se detiene ese reloj cuando el cliente está pausado. Pruebas de pausa, reanudación y distintas velocidades. Descansar no equivale a pausar: la corriente conserva su efecto sobre organismos en reposo. |
| Shores / peticiones de guía | JSON mal formado, raíces de tipo incorrecto o campos incompatibles podían escapar del control de errores. | Decodificador tipado y acotado antes de acceder al mundo: objeto, campos válidos, longitudes y coordenadas finitas. El receptor de cliente rechaza raíces incompatibles. Pruebas de cargas válidas e inválidas. |
| Shores / Discoveries | Se construía una lista de todos los organismos del radio local y después sólo se utilizaban los primeros 32. | La consulta espacial se detiene en 32. GameTest con 120 entidades comprueba la misma selección y orden que la consulta anterior, sin eliminar ninguna entidad. |
| Core / `SpatialIndex` | Tamaño de bucket o consultas no finitos podían producir resultados inválidos. En coordenadas finitas extremas, un contador entero podía desbordarse y no terminar. | Validación de entradas y contadores de recorrido ampliados. Pruebas de extremos, terminación y búsqueda normal. Esta utilidad no tiene consumidores de producción actuales: no se atribuye a ella el lag observado por el jugador. |
| Shores / crías de caballito de mar | La separación reproductiva SYNGNATHID dejó fuera a sus crías de un filtro de deriva que antes compartían con CRAB. | Se restablece la deriva pasiva de esas crías sin permitir cruces con cangrejos. Escenario físico con corriente, sin consumo de energía por propulsión. |

No se introducen dependencias externas nuevas. No se añaden controles de población ni se sustituye la arquitectura común de decisiones por selectores particulares.

## Pruebas antiguas y migración de código

Una aserción JUnit y dos escenarios de reproducción aún describían a los caballitos de mar como CRAB, con cruces entre guilds e incubación externa. Se han actualizado al contrato ya implantado: guild propia, incompatibilidad con cangrejos, transferencia parental finita e incubación paterna interna. No se ha alterado la reproducción para satisfacer las pruebas antiguas.

Se diagnosticó además una prueba de huida intermitente: esperaba movimiento tras ocho ticks del framework, aunque el chunk forzado todavía no actualizaba la entidad (`entityTicks=0`, edad cero, acción `FLEE` ya seleccionada). La prueba ahora cubre las veinte fases de mantenimiento con UUID controlados: exige reacción inmediata sin muestreo ambiental y comprueba desplazamiento tras ocho actualizaciones reales de cada entidad. No se ha cambiado la IA para compensar una entidad que todavía no recibía ticks del servidor. El log diagnóstico se conserva.

Otra prueba de comunicación confundía «cancelar los planes de las ballenas muertas» con «disminuir siempre el número total de planes». En el tick periódico de planificación, las supervivientes pueden rellenar legítimamente la cola. La prueba separa ahora pausa y muerte, verifica que había habla pendiente y comprueba la cancelación al morir todos los emisores de ese escenario. No se ha deshabilitado el habla espontánea para conseguir una cifra menor. Un intento fallido de esa aserción provocó además un fallo del reportero visual vanilla al intentar colocar su atril dentro de una zona protegida; está recogido en la evidencia de diagnóstico, fuera de los JAR de instalación.

La prueba de cortejo actualizado ejecuta el contacto real y comprueba que se paga exactamente una cohorte, que se conservan las reservas transferidas y los genomas parentales y que no comienza una segunda incubación simultánea. El escenario combinado comprueba además guardado y carga de la identidad de la cohorte, masa restante y nacimientos consumidos.

No cambian identificadores registrados, formatos NBT, esquema de genomas ni dimensiones de celdas. No se requiere convertir mundos o reiniciar genomas. El wrapper `gradlew` se entrega con permiso de ejecución Unix. Las correcciones de caché se aplican a datos reconstruibles y las validaciones de red conservan las peticiones válidas del cliente existente. Actualizar conjuntamente los cinco módulos evita mezclar versiones incompatibles del paquete.

## Verificación gráfica y de recursos

- 6.012 recursos de producción inventariados; 1.981 JSON analizados y 628 referencias de modelos, texturas y sonidos resueltas.
- Comparación directa contra el ZIP 0.7.4: **5.878 archivos bajo `assets/` idénticos byte a byte**. Esta cifra se ha contado de nuevo sobre ambos ZIP; corrige el recuento de 5.898 indicado en la nota anterior. Los únicos recursos de producción modificados son los cinco `neoforge.mods.toml` de versión.
- 3.960 PNG decodificados y verificados.
- Auditoría geométrica: 1.276 geometrías, 25.401 huesos y 33.244 cubos; sin hallazgos en las reglas comprobadas de estructura, padres, dimensiones y UV.
- Shrimps: 1.820 muestras de superficie y 700 caras mapeadas, sin incidencias coplanares detectadas.
- Larvas: 200 poses exportadas por los modelos reales, sin solapamientos coplanares de caras con la misma orientación detectados.
- Anatomía nativa: 357 modelos, 31.555 caras con UV y 104 vistas con shader/cámara. Cero píxeles diferentes al invertir el orden de dibujado en las vistas ensayadas.
- Las pruebas gráficas JUnit se ejecutaron con OpenGL/EGL nativo activado. No se abrió el cliente gráfico de Minecraft.

Estas comprobaciones detectan categorías concretas de errores; no prueban todos los ángulos de cámara, estados de animación, shaders de terceros o combinaciones de fenotipos posibles. No se han eliminado assets por parecer antiguos: hay selección dinámica y el contrato de recursos protege esas referencias.

## Validación y rendimiento

| Módulo | JUnit | Fallos / errores / omitidas |
|---|---:|---:|
| Core | 193 | 0 / 0 / 0 |
| Environment | 165 | 0 / 0 / 0 |
| Biology | 132 | 0 / 0 / 0 |
| Psychology | 52 | 0 / 0 / 0 |
| Shores | 1.000 | 0 / 0 / 0 |
| **Total** | **1.542** | **0 / 0 / 0** |

**238 GameTests nativos requeridos: todos pasan** en la ejecución conjunta final, incluidas alimentación, reproducción, guardado/carga, movimiento, ataques, colisiones y la nueva consulta densa de Discoveries. El escenario de ataque cubre las veinte fases de mantenimiento y confirma respuesta inmediata sin una muestra ambiental y desplazamiento en ocho actualizaciones reales de cada entidad. Antes del cierre también pasó el grupo focalizado de 59 escenarios. Compilación, `assemble`, `architectureCheck` y auditoría de los cinco JAR correctos.

Las cifras JUnit corresponden a la suite ordinaria configurada; las clases de benchmark de versiones anteriores están expresamente excluidas de esa tarea. No se contabilizan como pruebas omitidas ni como benchmarks ejecutados. La medición siguiente sí se ejecutó dentro del GameTest de esta auditoría. Los JAR se contrastaron con las 1.039 clases compiladas actuales, además del contrato de recursos; no son binarios recuperados de una entrega anterior.

La comparación de consultas de Discoveries mide únicamente adquisición de candidatos en un escenario denso de 120 entidades, 300 consultas consecutivas por implementación, en el mismo hilo. Conserva el límite funcional anterior de 32 descubrimientos. No es un benchmark del ecosistema completo y no permite deducir FPS, TPS o latencia de interfaz.

| Medida por consulta | Consulta anterior | Consulta limitada |
|---|---:|---:|
| Tiempo medio en este lote | 6.37 μs | 9.12 μs |
| Bytes asignados en el hilo, media | 2392.1 | 608.1 |

Reducción de asignaciones en este lote: **74.6%**. Se midió con `ThreadMXBean` del JDK. Es una microprueba con calentamiento corto y un único lote por variante; el orden, el JIT y la actividad del servidor afectan al tiempo. **No demuestra una mejora de CPU, FPS o memoria total retenida**. La mejora verificable es evitar construir el resto de la lista y conservar exactamente los mismos primeros 32 candidatos. El JSON y el código de medición están incluidos.

## Organización y reproducibilidad

Se mantiene la dirección de dependencias Core → consumidores; `architectureCheck` comprueba que Core no importe Biology, Environment, Psychology o Shores y que los módulos reutilizables no dependan de Shores. Las pruebas y estructuras GameTest permanecen fuera de los JAR de producción. El único nuevo tipo de producción es el decodificador `GuideQuery`, junto al protocolo de guía que valida; no se ha realizado una reorganización masiva de paquetes, que elevaría el riesgo sin corregir estos defectos.

Versiones: AnchorLib Core **2.0.8**, Environment **2.0.9**, Biology **2.3.3**, Psychology **2.0.2**, Shores **0.7.5**, GeckoLib **4.8.4**. Java 21, Minecraft 1.21.1, NeoForge 21.1.249.

Comandos de comprobación desde el source, con Java 21 y las dependencias accesibles:

```sh
bash gradlew -PwithPsychology -PnativeGraphics test architectureCheck assemble
bash gradlew -PgameTests -PwithPsychology -PgameTestDirectory=/ruta/a/qa-nueva :taremon-shores:runGameTestServer
python3 tools/validation/source_audit.py --archives
python3 tools/validation/model_audit.py
python3 tools/graphics/shrimp_geometry_qa.py
python3 tools/graphics/larval_surface_qa.py
TAREMON_MINECRAFT_CLIENT_JAR=/ruta/minecraft_1.21.1_client.jar python3 tools/graphics/native_anatomy_qa.py
```

Los análisis de superficies de crías requieren las poses exportadas por `BabyFaunaGeometryTest`, incluidas en la evidencia de esta entrega. Las pruebas con gráficos requieren EGL/OpenGL y recursos de Minecraft; no deben interpretarse como disponibles en cualquier entorno sin esas dependencias. La ejecución de esta auditoría usó una adaptación del entorno de compilación para reconocer Java y ubicar temporales; esa adaptación no forma parte de los mods ni de sus dependencias de ejecución.

## Límites y trabajo pendiente identificado

- El plancton y el simbionte conservan la falta de un perfil integral de suitability ya documentada en 0.7.4. Inventar preferencias o reequilibrar salinidad/temperatura alteraría la ecología, fuera de esta revisión conservadora. El indicador mantiene datos desconocidos como tales.
- El índice de cobertura conserva su reconstrucción periódica por participantes. Reducirla sin un protocolo fiable de invalidación podría mantener hábitats obsoletos; no se ha aplicado un retraso arbitrario.

- No se ha cargado un save personal en esta entrega, ni medido FPS o consumo total de memoria en el equipo del usuario. Los escenarios usan un mundo de QA aislado. No se declara corregida la ruta de una ballena concreta del save sin reproducirla allí.
- Las pruebas automatizadas no certifican la ausencia de otros problemas ni todo el comportamiento emergente de una simulación prolongada.

## Referencias técnicas

1. [NeoForge 1.21–1.21.1: registro y procesamiento de payloads](https://docs.neoforged.net/docs/1.21.1/networking/payload/). Se respeta el procesamiento en el hilo principal predeterminado.
2. [Gson: contrato de JsonParseException](https://github.com/google/gson/blob/main/gson/src/main/java/com/google/gson/JsonParseException.java). Excepción de parseo controlada explícitamente por el decodificador.
3. [Java 21: LinkedHashMap](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/LinkedHashMap.html). Orden de acceso y expulsión LRU de caché.
4. [LWJGL: gestión de memoria](https://blog.lwjgl.org/memory-management-in-lwjgl-3/). Referencia para la revisión de recursos nativos, sin introducir una biblioteca adicional.

Evidencias y resultados legibles por herramientas: `docs/validation/0.7.5/`. Los nombres históricos de algunos scripts corresponden a auditorías anteriores; se han ejecutado sobre los archivos actuales.
