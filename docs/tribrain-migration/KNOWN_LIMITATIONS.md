# Limitaciones de la migración en curso

BrainPipeline y ActionArbiter aún no gobiernan la selección de los organismos. Los perfiles de Consciousness
son una primera definición de tipos; no implican que la decisión, memoria o ejecución estén migradas.
AI_COVERAGE continúa marcando NOT_MIGRATED y STATIC_ONLY hasta validar cada ruta.

La ronda nueva de integración ejecutó 617 GameTests: 580 aprobados y 37 fallidos.
Fixtures de guardado específicos de la futura migración, estrés y simulación anual siguen pendientes.
Los 43 registros históricos no se cierran por pasar tests unitarios ni por una ronda variable.
El inventario de 44 Morph incluye productores y tipos compartidos; no son 44 especies animales.

El entorno necesita resolver dependencias por su proxy y usar certificados Java del sistema.
NeoForm 2.0.31 falla al consultar ProcessHandle.current().info().command() porque aquí devuelve vacío.
La adaptación de arranque local sustituye solo esa consulta en NeoFormEngine y ExternalJavaToolAction
por java.home/bin/java cuando no existe comando. No cambia los mods ni las aserciones.
Toolchain, agentes y caches deben permanecer fuera de los JAR y del source de producción.

La validación gráfica es EGL offscreen; no sustituye una sesión interactiva en la partida del usuario.
El Kariba no se abre ni modifica. Los cambios de IA permanecen en la rama de trabajo para revisión.

CP02b implementa y prueba contratos, pero los cuerpos no llaman aún a BrainPipeline ni
ActionExecution. Los 37 fallos del baseline completo siguen abiertos. La vista MemoryCue
no es una segunda memoria: el aprendizaje saliente y NBT se integrarán con los sistemas
existentes. No se han medido mejoras de rendimiento por el nuevo contexto sin adaptadores.

Al conectar ActionExecution en CP03, el dueño debe retener una instancia por compromiso
y asignar identidad única por organismo. La deduplicación de este contrato es por instancia;
no sustituye los marcadores persistentes de pagos/escenas ni da atomicidad de cambios
de mundo y NBT entre instancias o tras un cierre del proceso.

CP03a conecta la captura biológica al registro existente (32 identidades por sus rutas),
no el arbitraje tricerebro ni sus estados de ejecución. Las lecturas propias de providers,
las entradas estáticas de porosos y los agregados/sésiles siguen pendientes. BiologicalInputs
es una muestra nueva por decisión, no un contexto cacheable: no inventa dimensiones,
revisiones de sensores/memorias o plazos físicos. Adaptadores que antes personalizaban
biologicalSnapshot/learningFrame deben integrar su captura en decisionInputs; no hay tales
overrides de producción en este repositorio. Los métodos independientes se conservan.

La ronda CP03a completa vuelve a dar 37 fallos, pero cambian tres nombres. Los dos nombres
nuevos se conservan abiertos: pasan aislados en código actual y previo, sin causa atribuida.
Ver CURRENT_CASE_CONTROLS.json; no presentar el total estable como prueba de ausencia de regresiones.

CP03b conecta ActionExecution a la infraestructura de ejecución y a los motores enumerados
en EXECUTION_INTEGRATION.md. No implica retirar todavía cada controlador directo de daño,
locomoción o ciclo biológico. Los 33 tipos de la matriz son una comprobación de cableado/NBT,
no todas las etapas/acciones posibles. Cohortes, productores y simbiontes siguen pendientes.
La API de outcome permite origen explícito; productores asíncronos antiguos fuera de un
pulso deben migrar a ese origen para impedir atribución ambigua entre compromisos similares.
Se mantiene la protección de origen dentro del pulso. No hay atomicidad mundo+NBT.

CP03b final conserva37 fallos de integración; el control completo CP03a con los mismos
fixtures de reloj conserva38. Dos nombres de la ronda actual ausentes de ese control
(mantis/hagfish) pasan aislados en ambos códigos y quedan abiertos. La igualdad o reducción
del total no certifica la migración. Siguen los comandos iniciales de gaviota y las entradas
directas de daño, además del árbitro/BrainPipeline y adaptadores de cohortes/sésiles.

## CP03c — alcance real de la conexión

Las33 rutas individuales usan el árbitro, pero aún existen controladores directos de
defensa/movimiento/despacho inicial/escenas; agregados y sésiles siguen pendientes.
El contexto es de consumo síncrono, no prueba frescura de todos los sensores antiguos.
La señal de respuesta de emergencia identifica acciones; el adaptador físico debe validar
el objetivo concreto y su recurso, sin asumir que dos destinos de una acción son iguales.
Las revisiones de percepción/memoria identifican adquisiciones, no caches globales.
No se declara mejora de FPS ni cierre de los37 fallos del baselineCP03b.

## CP04 — reef-host checkpoints of 2026-10-27

Commits `0f896ecc` and `42c29e61` separate destructive symbiont unlink from biomass accounting and reject contradictory **loaded** reverse-host IDs. They remain source candidates pending their exact CI and live GameTests; they do not prove atomic host transfer across chunks or safe resolution of an unloaded host that never reloads. No worldwide scan, extra per-particle AI, physiology parameter or Consciousness weighting change was introduced. Historical AI_COVERAGE rows remain unverified until case-by-case runtime testing.

## CP04 barnacle reproductive acceptance

Commits `1a3c2d50` and `6f453cdc` retain the same paid biological costs while rechecking physical bud feasibility and donor identity at execution. Initial source checks are not equivalent to a GameTest proving mass/genetics or concurrency safety; the multi-host settlement lambda and world/UUID/NBT atomicity still require audit. See `CP04_2026_10_27_CI_COMPARISON.md` for older matched-name integration observations and uncertainty.


## Runtime correction, Work failure repair 2026-10-27

The contextual plankton destination adapter added earlier is unreachable from the actual world tick, as is the legacy active migrate method in the unchanged main baseline. Earlier notes calling it a connected production destination route are superseded. Only the minimal physical regime adapter and passive conservative transport currently execute in that route. This finding remains a coverage/documentation task; no active locomotion is added to restore obsolete tests. STATUS.json records the latest exact case counts and pending repairs. The supplied-world test has a genuinely absent external input and remains an unmet gate.
