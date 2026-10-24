# AnchorLib Biology 2.0.3

Dependencias: Core y Environment. No importa Shores, Psychology ni sus assets.

| API | Contrato |
|---|---|
| BiologicalOrganism / BiologicalState | Composición de genética, lifecycle, reproducción, needs, intents, modos y diagnósticos. No megaclase de animales. |
| SpeciesDescriptor | Morph, capacidades, maduración, longevidad y política de abandono juvenil aportadas por el consumidor. |
| Genome / GenomeSchema / GeneCell / NumericLocus / CategoricalLocus | Esquema discreto validado. Genome17 conserva exactamente 17 loci. |
| GeneticState / GeneticProfile / PopulationGenetics | Perfil cacheado, cohortes ponderadas y NBT estable. |
| PhenotypeResolver | Expresión juvenil/adulta específica sin assets en la biblioteca. |
| AnimalLifeHistory | BABY/ADULT, desarrollo pagado, sexo, elegibilidad y persistencia. Hatching/settlement son contextos. |
| MaturationTransaction | Hook previo a ADULT; requiere resolver/desprender el attachment y guarda un marcador idempotente. |
| IntentRegistry / NormalizedUtility / AnimalIntent | Proveedores de candidatos, gates, umbral, persistencia y alternativas. La biblioteca elige; el adaptador ejecuta. |
| LocomotionMode / LocomotionPlanner | Capacidades combinables, rechazo de modos ausentes, selección física y trace. Sin jerarquías Aquatic/Flying/Amphibious. |
| AerialController | TAKEOFF, ASCEND, CRUISE, APPROACH, DESCEND, LAND; velocidad, giro, aceleración, ascenso, altura, clearance, tolerancia de aterrizaje/superficie. El adaptador proporciona consultas cargadas y mueve la entidad. |
| FailedDestinations / MotionProgress | Memoria acotada de destinos fallidos, expiración y detección de rutas estancadas. |
| SuitabilityEngine | Factores normalizados/curvas, gates, factor limitante, trace JSON y caché invalidable por tiempo de mundo. |
| AnimalReproduction / BirthBudget / BirthIdentity / WeightedOutcome | Donante, estado reproductivo, cuotas locales, identidades deterministas, shares finitos y selección ponderada. |
| BiologyDiagnostics / BiologicallyInspectable / InspectorSnapshot | Esquema común individual y agregado, needs, intent/action, Genome, suitability y movimiento. Datos individuales desconocidos en agregados son null, no edades inventadas. |
| BiologyExtensions | Frontera opcional para eventos, Utility limitada, Inspector, save/load y retirada. No enlaces a Psychology. |

`IntentRegistry<C>.register(id, provider)` acepta reglas de especie. `decide(organism, context)` utiliza el mismo selector en todos los consumidores. Candidatos prohibidos nunca son rescatados por aprendizaje. PERSISTENCE cambia el umbral de abandono/hysteresis; ACTION_COST_SENSITIVITY cambia el coste percibido. Ninguno cambia el Energy gastado por ejecución.

Para vuelo, crear un controlador por organismo, fijar un objetivo y llamar step con delta de simulación y Environment. Aplicar motion físicamente; después verificar progreso/collision, registrar fallos con TTL y replantear en el siguiente think acotado. No llamar pathfinding global por frame. Delta cero devuelve movimiento cero sin avanzar fases. Guardar/cargar el controlador y FailedDestinations junto al organismo.

Los perfiles y rangos de especies, dietas, coreografías, geometría, texturas y redes concretas pertenecen al consumidor. Las consultas de mundo deben usar solamente chunks cargados. Los sensores/Utility usan think periódico en tiempo de mundo; 3x escala tiempo biológico, no triplica scans.
