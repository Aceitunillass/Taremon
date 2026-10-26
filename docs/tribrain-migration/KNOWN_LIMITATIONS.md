# Limitaciones de la migración en curso

BrainPipeline, ActionArbiter y ActionExecution aún no gobiernan los organismos. Los perfiles de Consciousness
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
