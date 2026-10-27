# CP03c — arbitraje individual conectado; migración universal pendiente

Las cuatro instancias de IntentRegistry usadas por ArticulatedBody, MetabolicBody,
FlightBody y ModularFeeding configuran explícitamente ShoreBrainContext. Incluye la
entrada de barnacles que usa el registro de ModularFeeding. PorousFilterFeeding pasa
su muestra ya calculada al overload scoped de IntentRegistry. Estas 33 rutas ya usan
BrainPipeline y ActionArbiter para seleccionar; no se calcula una selección heredada
para compararla o sobrescribirla después. La API genérica sin adaptador sigue siendo
explícitamente heredada para consumidores externos/tests. No es el fallback de Shores.

## Contexto y dominios de valor

- Se conserva BiologicalInputs, una captura biológica por decisión, incluida LearningFrame.
- DecisionScope exige perfil explícito por Morph, dimensión del cuerpo, UUID del Anchor
  y revisión real de MarineEnvironment. Un perfil de otro Morph es un error.
- La percepción y la memoria preparadas son adquisiciones síncronas nuevas: su revisión
  es el contador del muestreo, no una supuesta versión global de Psychology. El contexto
  se consume en ese ciclo; no se guarda ni reutiliza entre ciclos. Los proveedores siguen
  validando sus propios sensores/caches; esto no certifica la frescura de todos ellos.
- Instintivo: predicción normalizada de la propuesta con genética y costes existentes,
  sin crisis deliberativa ni memoria. Una respuesta permitida a una necesidad URGENT
  recibe valor instintivo1. CRITICAL se resuelve por restricciones antes de los pesos.
- Deliberativo: valor normalizado del modelo genético existente, con crisis, costes,
  riesgo objetivo y cambio de compromiso. NormalizedUtility se reutiliza para calcular
  valores, nunca para producir una segunda elección en la ruta scoped.
- Subconsciente: captura acotada por propuesta de Psychology.utility/risk, el bandit
  AdaptiveExperience, habituación y variación individual existente. El riesgo aprendido
  se traduce a diferencia de valor de acción y se aplica una vez aquí, sin volver a
  penalizar el valor deliberativo. No se crea otro almacén ni otra recompensa.
- El árbitro aplica los pesos canónicos del perfil y la histéresis genética original.
  **Decisión canónica confirmada el 2026-10-27:** S es un ajuste firmado, no una tercera
  valoración de base. La base se normaliza sobre `wI+wD` antes de añadir `wS*S`.
  El caso `S=0` no disminuye la motivación por tener más Consciousness; si I=D,
  el score de base permanece invariante respecto a C. Cuando I y D difieren,
  Consciousness sí desplaza su influencia relativa. C=0 conserva aprendizaje y
  C=1 duplica el peso subconsciente. No se compensan los cambios de elección
  alterando umbrales, fisiología, reservas o tolerancias de tests.
  Ver `AI_ARCHITECTURE.md` y los tests de `ActionArbiter`/`PopulationDecision`.

Los MemoryCue de este contexto son predicciones capturadas de alternativas ya propuestas,
con confianza1 en la captura; no afirman certeza zoológica ni son recuerdos nuevos.
Se conserva el límite de24 propuestas y3 por acción. Las respuestas a la emergencia
observada preceden al recorte; un flag hardInterrupt de un proveedor no otorga autoridad
física. Todas las alternativas incompatibles quedan ineligibles también para el preflight.
Una ruta crítica que falla no se sustituye por cortejo/exploración por el mero orden de scores.

## Riesgos físicos y plazos

Las señales del cuerpo no avanzan fisiología. Se exportan los interruptores ya existentes
de hipoxia y emersión. La exposición respiratoria se convierte a ticks mediante el déficit
cuadrático real; sin dosis conocida no se inventa un plazo. Emersión de ArticulatedBody y
cnidarios sin una tasa temporal fiable mantienen +Infinity hasta el interruptor real.
La gaviota exporta sed anticipatoria; una amenaza percibida no adquiere por sí sola prioridad
crítica. Un golpe real reciente puede producir urgencia defensiva; sólo condición física
grave permite elevarlo a crítico en este adaptador. Las rutas inmediatas de daño aún se auditan.

Ballenas conservan capacidad de aire, consumo, reserva .03, velocidad y cálculo de ascenso.
El cálculo de distancia/tiempo existente se factoriza sin cambiar surfaceLeadTicks. La
reserva segura menor que ese presupuesto de ascenso ya es crítica antes de llegar a cero;
la presión anticipatoria más temprana es negociable. Se permiten SURFACE/BREATHE; la
disponibilidad del objetivo y el pago real siguen perteneciendo al adaptador físico.

AdaptiveExperience incorpora la dimensión en claves locales de bloque/celda. SpatialScope
sigue guardando el UUID antiguo y SpatialDimension es un metadato opcional; Version2 y
los tags antiguos siguen cargando. El aprendizaje general de acciones no se borra al
cambiar dimensión. Consciousness sigue fuera del NBT mutable.

## Cobertura comprobable y límites

21 pruebas normales nuevas cubren la ruta real del registro, pesos, lectura única,
prioridad física bajo presupuesto, imposibilidad/fallo de rutas, aprendizaje básico,
riesgo sin doble aplicación, histéresis/motor y persistencia espacial entre dimensiones.
Tres GameTests nuevos comprueban los registros reales de32 cuerpos más el ciclo de
alimentación pagada de esponja, los plazos de aire reales de ballena y la procedencia de golpes físicos. La matriz pasa
propuestas controladas en tres familias y usa los proveedores reales de MetabolicBody;
no certifica todas las alternativas, etapas vitales, contactos o entornos.

Código f335459:1780 normales correctos; cinco módulos compilados. Tres GameTests
CP03c aprobados y dos enterramientos defensivos históricos restaurados:5/6 focalizados.
El caso histórico de EMERGE con comida local disponible sigue fallando. Dos controles
físicos nuevos (fixture58fab902) prueban que FORAGE consume detrito y paga hambre/reserva
bajo tierra y que, al faltar el alimento local, EMERGE se elige y completa. La repetición
con genoma baseline en fixtureb027e7a se registra por separado. No se cambia el assert
histórico ni se impone artificialmente una prioridad de especie. La última completa es
17ebd00:587/624;37 fallos cuyos nombres difieren de CP03b. No atribuir esa ronda a f335459.

Persisten entradas directas de defensa/movimiento, despacho inicial de comandos, posesión
de escenas, agregados de plancton, simbiontes, algas/corales y etapas/auxiliares. Los perfiles
de44 Morph no equivalen a cobertura global. No se declara terminada CP03 ni la migración,
ni se retiran los37 fallos de CP03b por ausencia en una ronda nueva. No hay benchmark FPS.

## Revisión de la entrega al ejecutor

La resolución conserva su señal crítica de forma tipada. Si todos sus preflights fallan,
se retira el compromiso antiguo; impedir alternativas incompatibles no basta si la tarea
previa podía seguir moviendo. El despacho también respeta un reemplazo síncrono con igual
acción/objetivo y distinta identidad. Dos pruebas adicionales cubren esa identidad y
la recarga de memoria local cuando no existe Anchor. No se cambian asserts históricos.
