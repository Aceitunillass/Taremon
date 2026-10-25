# CP03a — mapa de captura y autoridad por ruta

Revisión precedente: ab1fb485663ffa02e7736278957408c095c656ef.
La captura biológica común queda conectada al selector existente. BrainPipeline,
ActionArbiter y ActionExecution aún no gobiernan cuerpos; no hay migración tricerebro completa.
Las rutas se han contrastado con llamadas y ramas Java, no con una matriz dinámica de cada etapa.

## Captura conectada

IntentRegistry.decide obtiene BiologicalOrganism.decisionInputs una vez antes de los providers.
DecisionContext.BiologicalInputs contiene BiologicalSnapshot, capacidades, hábitat tipado,
LearningFrame, interrupción fisiológica y agua observada. No guarda referencias a Entity,
Level, JsonObject mutable, HydrationState o NBT. Se captura en el hilo de simulación;
no supone atomicidad entre hilos. Cada decisión crea una muestra nueva, sin cache entre ciclos.

LifeGoalRisk, CapabilityRequirements, la muestra de BiologyExtensions, todas las consultas
SOCIAL del registro y continuationHealth consumen esos valores. El bandit sigue siendo
BiologicalDecisionState.adaptation; Psychology sigue tras BiologyExtensions. Ninguna segunda
memoria ni recompensa adicional se introduce. La fisiología se actualiza antes, en sus cuerpos.

| Ruta de Shores | Tipos | Etapas/rama que debe verificarse | Entrada actual | Captura común |
|---|---:|---|---|---|
| entity/ArticulatedBody.java | 13 ShoreMorph | BABY/ADULT; pose, alimentación, concha, escenas | decide → intentRegistry.decide | Conectada |
| fauna/MetabolicBody.java y subtipos | 15 FaunaMorph | BABY/ADULT; acuático/bentónico/cola; respiración y escenas | choose → intents.decide | Conectada |
| entity/FlightBody.java | 1 gull | BABY/ADULT; suelo/vuelo; cuidado y escenas | intentRegistry.decide | Conectada |
| biology/ModularFeeding.java | anemone | PLANULA/POLYP; pólipo adherido o móvil; BABY/ADULT | intentRegistry.decide | Conectada |
| biology/ModularFeeding.java | jellyfish | PLANULA/POLYP/STROBILATING/MEDUSA; BABY/ADULT | intentRegistry.decide | Conectada |
| biology/SettlementFilterFeeding.java | barnacle_colony | PLANULA/POLYP; larva/asentado; BABY/ADULT | c.intentRegistry.decide | Conectada |

Son 32 identidades con la ruta común, no 32 tipos con cada etapa validada en mundo.
Los providers conservan acceso al organismo y sus observaciones propias; este paso evita
remuestreo en la infraestructura común, no afirma capturar todavía toda percepción del cuerpo.
Las columnas biological_capture/capture_validation del CSV separan esta mejora de
instinct/deliberative/subconscious/arbiter, que siguen NOT_MIGRATED.

## Rutas restantes y autoridad física

| Ruta | Estados observados | Selección actual | Efectos/autoridad que debe conservar el adaptador |
|---|---|---|---|
| ecology/PorousFilterFeeding.java | COLONY/PROPAGULE/HOSTED/COLLAPSE | IntentRegistry.select estático con snapshot manual | brain.pulse; filtrado y consumo pagado después; colapso/propágulos |
| biology/PlanktonBehavior.java + SpatialEcosystem.java | IDLE/SEEK_LIGHT/SEEK_FOOD/FEED/REST/FLEE | select de actividad + PopulationGenetics.choose de destino | Masa y genomas por cohortes; deriva física aun descansando; no entidad por partícula |
| reef/ReefSymbiontEntity.java | FREE/HOSTED; actividad agregada | PopulationGenetics.choose y decisions.accept | state.advance paga respiración/flujo; contacto real de simbiosis |
| biology/SessileOrganism.java | MACROALGAE/CORAL; soporte, crecimiento, alimentación, respiración | activity derivada del flujo | advance y ProducerFlux; no convertir fotosíntesis continua en premio por elegirla |
| entity/EggClutchEntity.java | CARRIED/ATTACHED/PELAGIC; egg_clutch/fauna_larva | Ciclo/soporte/eclosión | Brood pagado y nacimientos; determinar no-op legítimo, sin segundo controlador |
| entity/GullNestEntity.java | Incubación/cuidado | Nido físico; actor parental en FlightBody | Comida y huevos finitos; no duplicar comportamiento del progenitor |
| entity/ShellEntity.java + CarcassEntity.java | Concha/host/restos | Recursos, soporte y física | No son cerebros independientes; organismos hospedados conservan controlador propio |

La base de rutas es modules/taremon-shores/src/main/java/com/taremon/shores/.
Las 12 identidades restantes (sponge, dos plancton, symbiont, siete algas y coral)
no quedan cubiertas por cambiar IntentRegistry.decide. Tampoco las cinco representaciones auxiliares.

## Emergencias y motores durante la transición

- ArticulatedBody.hurt puede cambiar defensa y adelantar decisión; MetabolicBody.hurt puede
  ejecutar inmediatamente con dt=0; FlightBody.hurt invalida rutas; ModularBody.hurt marca amenaza.
  Estos caminos siguen vigentes y deben pasar al dueño común antes de certificar autoridad única tricerebro.
- CoordinatedScene controla temporalmente motores y contacto. Sus comprobaciones urgent y
  marcadores committed/detached siguen intactos; no deben competir con ActionExecution ni pagar dos veces.
- SURFACE de ForagingBody depende de capacidad de aire, velocidad y distancia reales. El nuevo
  adaptador debe transportar ese plazo, nunca deducir un plazo de un valor normalizado de estrés.
- BiologicalInputs transporta la interrupción existente sin reinterpretarla como InstinctSignals.CRITICAL.
  No se han inventado tiempos hasta daño, dimensiones ni versiones de sensores/memorias.

## Siguiente conexión necesaria

Construir DecisionContext completo desde adaptadores del host: dimensión real, Anchor real,
revisiones de entorno/percepción/memoria y plazos físicos medidos. Capturar asociaciones existentes
en vistas acotadas; enlazar luego BrainPipeline y ejecución al único compromiso de cada dueño.
Hasta entonces no reutilizar BiologicalInputs como cache versionado ni declarar retiradas las rutas antiguas.
Los presets de Consciousness siguen siendo .50 PROVISIONAL y no cambian en esta fase.
