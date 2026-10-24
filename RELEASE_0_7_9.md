# Taremon Shores — prerelease 0.7.9

Build: `0.7.9-20261020-AUDIT` · Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21 · GeckoLib 4.8.4.

Esta entrega contiene **24 correcciones delimitadas** encontradas al revisar la 0.7.8. Incluye errores de IA y estado, defectos de robustez ante datos inválidos o relojes restaurados, cuatro optimizaciones locales y correcciones de presentación. No son 24 fallos visuales reproducidos jugando: la tabla distingue la evidencia de cada caso.

## Registro de correcciones

| # | Problema y consecuencia anterior | Corrección | Evidencia |
|---|---|---|---|
| 1 | El selector común ignoraba `Scored.eligible`: podía elegir una alternativa rechazada por su evaluación biológica. | Respetar elegibilidad también en interrupciones y compromisos actuales. | Regresión de selección con puntuación alta e interrupción. |
| 2 | Una interrupción con puntuación NaN o infinita podía imponerse. | Rechazar valores no finitos antes de seleccionar. | Casos NaN y ambos infinitos. |
| 3 | Un compromiso con fecha futura podía retener al animal tras retroceder el reloj. | Aplicar duración mínima solamente si el inicio pertenece al pasado del reloj actual. | Regresión de retroceso temporal. |
| 4 | Cada variación ambiental de puntuación construía un `Random`. | Calcular exactamente sus dos pasos de estado necesarios, sin instancia temporal. | 20.000 comparaciones bit a bit y microbenchmark. |
| 5 | Una consulta de vecinos acumulaba y ordenaba todos los candidatos aunque pidiese sólo 16. | Mantener un heap de los K más cercanos; desempatar UUID sin generar cadenas. | Paridad con ordenación completa sobre 3.000 objetos, empates y varios K; microbenchmark. |
| 6 | La ordenación sensorial repetía consultas de prioridad y distancia, incluidas conversiones de UUID a texto en adaptadores. | Capturar ambos metadatos una vez por candidato conservando orden estable y atención rotatoria. | 100 candidatos: 100 lecturas de cada metadato y 16 comprobaciones de detección. |
| 7 | El cerebro podía volver a ejecutar el motor de un compromiso ya completado. | Hacer terminal la finalización hasta seleccionar un compromiso nuevo; conservar la fase COMPLETE. | Contador de efectos: una ejecución; un nuevo compromiso sí puede ejecutarse. |
| 8 | Al recuperarse una ejecución, Mind podía conservar el motivo del fallo anterior. | Limpiar el fallo al validar el siguiente pulso. | Fallo, reintento válido y diagnóstico limpio. |
| 9 | Una distancia infinita evitaba el detector de atasco; NaN podía tratarse como contacto. | Mantener infinito en aproximación y rechazar NaN/distancias negativas. | Regresiones de watchdog y motor no ejecutado con NaN. |
| 10 | Un fallo de destino con fecha futura bloqueaba rutas y aumentaba su castigo tras restaurar otro tiempo. | No bloquear ni escalar a partir de evidencias futuras. | Fallo a tiempo 10.000 y consulta/reintento a tiempo 1. |
| 11 | El contador persistido de fallos podía desbordarse y pasar a negativo al incrementarlo. | Incremento saturado sin modificar los plazos normales ni perder contadores válidos. | Carga con Integer.MAX_VALUE y siguiente fallo. |
| 12 | Coordenadas inválidas o nulas entraban en memoria de rutas, provocando excepciones o destinos inutilizables. | Validar coordenadas en el punto común de entrada, también durante carga. | Visita nula, rechazo NaN y guardado/carga de una visita válida. |
| 13 | Las visitas y rechazos de rutas fechados en el futuro seguían penalizando posiciones. | Excluir recuerdos fuera de su horizonte temporal correspondiente. | Penalización y bloqueo tras retroceso de reloj. |
| 14 | La memoria de hábitat aceptaba alimento NaN y posiciones no finitas. | Descartar observaciones inválidas antes de que contaminen decisiones y persistencia. | Observaciones inválidas y conservación de una observación válida. |
| 15 | Si el participante secundario cancelaba una escena, el principal podía quedar reservado hasta su siguiente actualización. | Liberar simétricamente ambos extremos de la misma escena y sus estados visuales. | GameTest con dos ballenas y cancelación desde la secundaria. |
| 16 | Dos participantes del mismo Anchor podían reservar una concha perteneciente a otro Anchor. | Validar también la pertenencia ecológica del objeto de la escena. | GameTest con murex, almeja y objeto ajeno. |
| 17 | La recuperación de solapamientos podía devolver éxito comprobando sólo bloques, aun quedando intersección con otro organismo. | Usar la misma comprobación de bloques y partes biológicas al iniciar y al verificar recuperación. | Revisión del flujo y regresiones de contactos biológicos. |
| 18 | Los desvíos laterales alrededor de organismos no consultaban las condiciones acuáticas de quien se mueve. | Permitir al adaptador validar todo desvío con sus requisitos de inmersión; conservar libertad de especies anfibias. | Revisión de los dos tipos de desvío, compilación y replay de fauna. |
| 19 | Cada barrido de colisión creaba cinco arrays pequeños. | Evaluar los tres ejes con variables escalares, conservando el algoritmo y tolerancias. | Comparación con referencia independiente en 10.000 barridos. |
| 20 | El overlay de hábitat seguía dibujándose al ocultar la interfaz con F1. | Respetar `hideGui`. | Revisión del guard de dibujo; no inspección interactiva de F1. |
| 21 | El overlay limitaba los casos no evaluados, pero podía dibujar más de doce coincidencias evaluadas fuera de su panel. | Compartir el límite de doce iconos para ambos conjuntos. | Revisión de ambos bucles de composición. |
| 22 | Al entrar en aproximación otra escena del mismo tipo podía conservar el reloj interpolado de la anterior. | Invalidar la interpolación anterior mientras llega el reloj negativo de aproximación. | Revisión del ciclo aproximación/acción de CoordinatedPose. |
| 23 | El número de piezas de restos se mantenía en caché por vida del proceso y se leía siempre del classpath. | Recargar su manifiesto desde el ResourceManager actual junto con los recursos de cliente. | Revisión de carga, invalidación y recursos empaquetados. |
| 24 | La copia diferida de PoseStack perdía `trustedNormals`; ciertas transformaciones podían producir normales de longitud incorrecta y sombreado diferente. | Copiar mediante la operación que restaura el estado de normalización, conservando la matriz normal original. | Regresión de normales unitarias y matrices independientes con transformación no uniforme. |

## Alcance y compatibilidad

Las correcciones del selector, ejecución, percepción y memorias comunes se aplican a los adaptadores que usan esa arquitectura, independientemente de la fecha en que se incorporó cada criatura. La navegación conserva sus diferencias biológicas: un desvío de una especie que necesita inmersión tiene restricciones diferentes de las de una especie anfibia. No se añadieron reglas de eliminación de población, ni bibliotecas nuevas.

Se conservan identificadores, partidas, genomas, tasas ecológicas y preferencias de hábitat. No se han repintado texturas ni modificado geometrías, animaciones o sonidos. La auditoría contrasta los recursos contra el paquete entregado de la 0.7.8; los cambios de recursos productivos son metadatos de versión y dependencias. Las correcciones de render actúan sobre cómo se muestran los recursos existentes.

Módulos modificados: AnchorLib **2.0.10**, AnchorLib Biology **2.3.5** y Taremon Shores **0.7.9**. Environment **2.0.9**, Psychology **2.0.2** y GeckoLib **4.8.4** conservan sus versiones. Cliente y servidor deben usar el mismo paquete.

## Validación

- **1595 JUnit**, cero fallos, errores u omisiones. Se habilitaron las pruebas gráficas nativas. Distribución: Core 200, Environment 165, Biology 137, Psychology 52 y Shores 1.041.
- Build completo y `architectureCheck` aprobados. Las advertencias de APIs obsoletas de Minecraft/NeoForge se conservan; no se ocultan con exclusiones generales.
- **10 GameTests requeridos aprobados**: los ocho de regresión física/larvas de la revisión anterior y dos nuevos de escenas. El servidor de GameTests volvió a bloquearse descargando las arenas remotas durante el cierre; tras registrar el éxito se interrumpió esa fase (salida 130). No se presenta ese proceso como cierre limpio.
- Replay independiente sobre una copia recién extraída de El Kariba: preparación del Anchor, 400 ticks activos de simulación, 53 organismos observados (27 con desplazamiento superior a 0,2 bloques; reposo y sésiles no requieren desplazamiento) y salida normal del servidor (código 0). No se modificó el archivo original del mundo.
- Auditoría de 6.392 recursos y cinco JAR productivos; los tres únicos cambios en recursos productivos son los metadatos de los módulos que cambian de versión. Todos los recursos visuales existentes coinciden byte a byte con la 0.7.8.
- Paquete inspeccionado por dentro: build ID, dependencias mínimas, seis JAR correctos, ausencia de clases GameTest/estructuras de prueba en producción y SOURCE correspondiente a esta entrega.

Las evidencias se incluyen en `docs/validation/0.7.9/`. Los GameTests verifican escenarios concretos; no representan todos los gremios, edades y estados posibles.

### Contraste con la versión anterior

Se recompilaron siete clases originales del SOURCE entregado de la 0.7.8 y se ejecutaron las mismas 16 pruebas dirigidas contra ellas, sin alterar las expectativas: **13 fallan en la versión anterior y 3 controles pasan**. Esas pruebas pasan sobre la 0.7.9 dentro de la batería completa. El ensayo adicional de copia de normales también pasa en la batería actual. La comparación cubre parte del registro; las filas que indican revisión de código no se presentan como bugs reproducidos con esta técnica.

### Rendimiento

Medianas de cinco muestras tras calentamiento, Java 21, mismo dataset y parámetros de JVM; asignaciones del hilo medidas con ThreadMXBean. La versión anterior usa sus clases originales. El contenedor es compartido y los tiempos son orientativos.

| Operación | Tiempo 0.7.8 | Tiempo 0.7.9 | Asignado 0.7.8 | Asignado 0.7.9 |
|---|---:|---:|---:|---:|
| 1.000.000 cálculos de variación de IA | 98.35 ms | 5.99 ms | 24.00 MB | 0.00 MB |
| 300 consultas: 16 vecinos entre 3.000 objetos | 268.06 ms | 46.89 ms | 20.91 MB | 1.14 MB |

Se verificó la identidad de resultados: la variación de IA conserva exactamente el generador anterior y los vecinos mantienen orden y desempates. La percepción limita a 16 verificaciones de detección y lee una sola vez prioridad/distancia por candidato; el barrido físico elimina cinco arrays por consulta. Estas mediciones no son un benchmark de FPS ni del tiempo total del tick de un mundo. Para repetir el microbenchmark: `tools/validation/audit079_compare.py` acepta el SOURCE original, el archivo de classpath generado por Gradle y una carpeta de salida.

## Instalación

Cierra Minecraft, conserva una copia del mundo y sustituye los seis JAR anteriores por los seis de `mods/`. Evita tener dos versiones de un mismo mod. No es necesario regenerar ni rellenar celdas. El SOURCE contiene código, recursos, Gradle wrapper, pruebas y evidencias de esta auditoría; no incluye tu save ni directorios locales de ejecución.

## Límites de la auditoría

La validación se hizo con JUnit, gráficos fuera de pantalla y servidor de Minecraft sobre una copia del save. **No se realizó una sesión interactiva del cliente**: las comprobaciones de F1, distribución del HUD, recarga de packs e interpolación de escenas indicadas como revisión de código no equivalen a comprobarlas visualmente en gameplay. La ordenación de transparencias existente tampoco ofrece una solución matemática exacta para cualquier volumen translúcido que atraviese otro.

Los casos de números no finitos y contadores extremos son pruebas de robustez, no afirmaciones de haber encontrado esos datos concretos en tu mundo. Los microbenchmarks no permiten prometer una cifra de FPS. Esta entrega acredita las correcciones enumeradas; no garantiza ausencia absoluta de otros defectos.
