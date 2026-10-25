# Perfiles de Consciousness propuestos

Estado actual: contrato de perfiles implementado y probado en CP02a; conexión al árbitro pendiente. No existe valor canónico explícito
recuperado para estos tipos: se propone .50 PROVISIONAL según el encargo. Ningún
valor representa inteligencia, superioridad adaptativa ni conciencia subjetiva real.
Los productores se conservan en el catálogo por compartir controladores; se decidirá
el adaptador mínimo sin atribuir cognición compleja. Recursos y nidos no reciben
un perfil animal solo por aparecer en AI_COVERAGE.

Valor de solo lectura derivado del Morph persistente; no depende de edad, felicidad,
experiencia o heridas. La configuración de tipos debe fijarse antes de crear los
individuos; cambiar un preset de diseño exige versionar/documentar su significado
para guardados antiguos, no mutar animales durante ticks.

Curva provisional canónica: (.65-.45*C, .20+.30*C, .15+.15*C). A C=.50: (.425,.350,.225).
A C=0 el subconsciente pesa .15; a C=1 pesa .30. La emergencia física queda fuera de
esta ponderación. No hay calibración zoológica inventada.

| Morph | C propuesta | Estado | Alcance |
|---|---:|---|---|
| taremon_shores:clam | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:mussel | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:oyster | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:urchin | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:razor_limpet | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:turban_snail | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:murex | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:hermit_crab | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:chonky_shrimp | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:sea_slug | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:mantis_shrimp | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:prawn | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:crayfish | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:sea_star | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:sea_cucumber | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:shore_crab | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:seahorse | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:forager_fish | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:hagfish | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:zooid_copepod | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:zooid_ostracod | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:zooid_krill | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:zooid_sea_butterfly | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:blue_whale | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:stingray | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:reef_echinoderm | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:deep_hagfish | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:deep_sea_cucumber | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:anemone | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:jellyfish | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:barnacle_colony | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:phytoplankton | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:zooplankton | 0.50 | PROVISIONAL | AGGREGATE |
| taremon_shores:reef_symbiont | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:ulva | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:fucus | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:palmaria | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:codium | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:dictyota | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:corallina | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:cladophora | 0.50 | PROVISIONAL | SHARED_PRODUCER |
| taremon_shores:branching_coral_prototype | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:gull | 0.50 | PROVISIONAL | ANIMAL |
| taremon_shores:boring_sponge | 0.50 | PROVISIONAL | ANIMAL |

La calibración futura debe partir de capacidades y conducta canónicas, contrastar
escenarios y registrar los cambios por tipo. La prueba de registro deberá rechazar
tipos nuevos sin perfil explícito. Esta tabla no es cobertura runtime.

Implementado y probado en b37b75e: BrainProfile/BrainProfiles y sus presets explícitos.
Pruebas de dominio, curva, registro real y tipo desconocido correctas. Continúa pendiente
conectar perfiles al contexto/árbitro; no se afirma que cambien ya la conducta.
