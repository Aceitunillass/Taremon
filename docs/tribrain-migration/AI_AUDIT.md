# CP01 — auditoría inicial, en curso

Revisión examinada: `6b8b5e1edc0b83c379a19cf1098916472872f1cd`.
Estado: **PARTIAL / NOT_VALIDATED**. Este informe registra hechos estáticos y pruebas propuestas;
no certifica cobertura dinámica ni causa de los bugs de las partidas.

## Inventario reproducible

Ejecutar `python3 docs/tribrain-migration/tools/inventory.py` desde el source.
AI_COVERAGE.csv contiene 44 Morph registrados y 5 representaciones auxiliares.
Incluye productores compartidos para evitar excluir por accidente la lógica de agregados o coral.
No asigna cognición animal a macroalgas ni simbiontes. Las filas de etapas indican estados pendientes
de verificación, no combinaciones biológicas que necesariamente existan en cada Morph.
AI_ENTRYPOINTS.csv contiene 33 coincidencias de entradas/selección/ejecución; es un índice léxico,
no un grafo de llamadas completo. Un test dinámico de registries sigue pendiente.

## Mapa de rutas actual

| Familia | Selección | Ejecución/efectos | Trabajo pendiente |
|---|---|---|---|
| ArticulatedBody | IntentRegistry.decide, línea 5040 | AnimalBehavior.pulse, línea 2589; efectores del cuerpo | Separar contexto, urgencias y modulación |
| FlightBody | IntentRegistry.decide, línea 2305 | AnimalBehavior.pulse, línea 1036; escenas parentales | Arbitraje con riesgo y cadencias de emergencia |
| MetabolicBody y subtipos | intents.decide, línea 983 | AnimalBehavior.pulse, línea 1045; Foraging/Benthic/Tail/Reef | Preservar respiración de ballena y capacidades |
| ModularBody | ModularFeeding.decide, línea 615 | Acciones y locomoción de colonia/cuerpo | Trazar todas las etapas y contacto físico |
| PorousBody | PorousFilterFeeding.select/execute, líneas 146–148 | brain.pulse y filtrado pagado posterior | Adaptador mínimo común sin duplicar fisiología |
| Plancton | PlanktonBehavior.select + SpatialEcosystem.selectDestination | Transferencia de masa/cohortes | Integración por agregado, nunca por partícula |
| ReefSymbiontEntity | PopulationGenetics.choose, línea 309 | Acción y fotosíntesis del agregado | Unificar autoridad, mantener cohortes |
| Coral SessileOrganism | Actividad derivada, línea 89 | advance; flujos de producción/consumo | Definir adaptador mínimo sin convertir flujos en elecciones |
| Huevos/nidos/recursos | Lifecycle y física | Hatch/incubación/soporte | Clasificar no-op legítimos frente a controladores reales |

Las rutas Java de Shores parten de `modules/taremon-shores/src/main/java/com/taremon/shores/`.
Las de Biology parten de `modules/anchorlib-biology/src/main/java/com/taremon/anchorlib/biology/`.

## Hallazgos confirmados por lectura

### AI-001 — Contexto recalculado por candidato (prioridad alta)

Biology `ai/IntentRegistry.java:27` obtiene snapshot; `:34` adapta cada candidato con LifeGoalRisk.
`ai/LifeGoalRisk.java:99,107` solicita suitability y otro snapshot por candidato.
`organism/BiologicalOrganism.java:148–149` solicita suitability dos veces si hay score.
LearningFrame vuelve a pedir suitability (`:35`); Registry lo pide en sample y por candidato SOCIAL (`:38,47`).
No se ha medido el coste de las implementaciones concretas ni se presupone que todas recalculen el mundo.
Propuesta: snapshot tipado una vez por ciclo y versión, compartido con aprendizaje.
Prueba: adaptador contador, equivalencia de candidatos con seed/snapshot idénticos y comprobación de invalidación.
Riesgo: congelar un valor cuando cambia fisiología o entorno; no reutilizar entre versiones inválidas.

### AI-002 — JSON forma parte del cálculo (prioridad alta)

Biology `ai/NormalizedUtility.java:494` crea JsonObject por evaluación; `:676–678` lee
baseBiologicalScore/psychDelta/ambientJitter del propio trace para construir la propuesta.
Desactivar las trazas sin separar antes esos campos rompería el selector.
Propuesta: evaluación numérica tipada y representación de diagnóstico bajo demanda.
Prueba: paridad de selección, elegibilidad, motivos y valores Inspector con diagnósticos activados/desactivados;
medición de asignaciones sin atribuir FPS no medidos.

### AI-003 — Scoring y parsing repetidos (prioridad media)

Biology `ai/IntentRegistry.java:110–116` calcula preview y adaptación antes de ordenar;
`ai/NormalizedUtility.java:634` consulta de nuevo la adaptación al evaluar la selección.
Registry vuelve a parsear TargetKey en comparaciones. No se da por probado que ambas fórmulas sean idénticas.
Propuesta: preparar targets tipados y datos reutilizables en contexto; conservar la distinción preview/evaluación
hasta probar equivalencia. Prueba diferencial que incluya incumbente, cooldown y hardInterrupt.

### AI-004 — Cupos de atención consumidos por imperceptibles (prioridad media)

Biology `ai/LocalAttention.java:20` ordena todos; `:27,31` filtra detectable después
de elegir posiciones del foco y rotación. Rechazar candidatos no rellena esos huecos en esa pasada.
Confirmado estructuralmente; la gravedad jugable requiere escenario.
Propuesta: selección parcial con presupuesto explícito de inspecciones y de candidatos perceptibles,
sin reemplazar un límite por un escaneo global. Prueba: visibles detrás de cercanos imperceptibles,
rotación justa, paridad sensorial y coste máximo.

### AI-005 — Autoridades alternativas en agregados (prioridad alta para migración)

Shores `biology/PlanktonBehavior.java:115` selecciona actividad directamente;
`biology/SpatialEcosystem.java:634` selecciona migración mediante PopulationGenetics.choose.
`reef/ReefSymbiontEntity.java:309` usa ese selector y acepta compromiso sin pasar por IntentRegistry.decide.
No implica que la genética por cohortes sea incorrecta. Se debe conservar y adaptar al arbitraje común.
Prueba: cobertura de ambas capas, conservación exacta de masa/genomas, descanso, amenaza y recarga NBT.

### AI-006 — Entrada abreviada en porosos (prioridad alta para cobertura)

Shores `ecology/PorousFilterFeeding.java:146–148` llama métodos estáticos select/execute.
No atraviesa providers, CapabilityRequirements, LifeGoalRisk ni muestreo de aprendizaje de decide.
La alimentación efectiva se paga después del pulso. Adaptador sencillo válido; requiere conexión explícita
al mismo contrato tricerebro y prueba de consecuencias una sola vez.

### AI-007 — Estados de ejecución insuficientes para el nuevo contrato (prioridad alta)

Biology `ai/GoalExecution.java` tiene VALIDATE/APPROACH/HANDLE/VERIFY/COMPLETE/FAILED y
`ai/AnimalBrain.java` resetea ejecución al cambiar compromiso. No hay estado explícito SUSPENDED/ABORTED
ni contrato de objetivo reanudable. Reutilizar watchdog y terminalidad existentes; ampliar semántica con
caducidad y compensación. Prueba: interrupción respiratoria, objetivo desaparecido, reanudación válida,
fallo terminal y cero recompensas duplicadas. Preservar +Infinity como distancia desconocida.

### AI-008 — Memoria existente con varios niveles (prioridad alta de integración)

Biology BiologicalDecisionState ya contiene AdaptiveExperience, TargetHabituation, FailedTargetMemory;
PsychologyExtension ya integra ExperienceMemory, ConductLearning, PlaceAffinities y contactos.
`PsychologyExtension.remove:790` limpia mapas por UUID; no se afirma fuga solo porque existan mapas.
Falta diseñar el episodio saliente tipado, consolidación y límites sin duplicar recompensa entre sistemas.
Prueba: fixtures antiguos, migración idempotente, episodios contradictorios, positivos/negativos y scope.

## Contratos que ya existen y se deben preservar

ForagingBody calcula aire restante y adelanto hacia superficie (`:266–291`) y marca SURFACE con
interrupt(surfaceUrgent) (`:859`). No partir de un simple umbral universal ni sustituir unidades.
BiologicalDecisionState distingue outcome medido de verificación sin recompensa.
AnimalBrain evita completar/castigar un compromiso reemplazado durante el motor.
No eliminar estos controles por introducir nuevas clases.

## Auditoría aún pendiente

Trazar eventos críticos desde daño hasta selección y movimiento para cada familia; escenas compartidas y
autoridad sobre motores; NBT completo y fixtures reales; memoria por dimensión/Anchor y descarga;
acciones reproductivas y consumo exactamente una vez; estados juveniles/larvarios y registros dinámicos.
Completar perfiles de CPU/asignaciones, build y GameTests. Los 43 registros históricos siguen abiertos
hasta su reproducción o contraste de contrato. No hay benchmark nuevo ni mejoras declaradas.

## Ampliación de auditoría: eventos y escenas

### AI-009 — Entradas de emergencia heterogéneas (prioridad alta)

MetabolicBody.hurt:1920–1953 puede llamar choose y execute(a,0) inmediatamente; su tick
vuelve a evaluar reactToAttack bajo condiciones adicionales (:472). ArticulatedBody.hurt:6312
adelanta nextDecision y puede cambiar pose/movimiento defensivo directamente. FlightBody.hurt:3185
invalida rutas y pone nextDecision=0; la decisión normal sigue pasando por su gate.
ModularBody.hurt:1093 asigna threat=1 y borra destinos; la actualización de ciclo usa mantenimiento.
Hecho: hay autoridad conductual fuera del ciclo común. No se ha probado que todos estos caminos
sean defectuosos; son adaptadores que el arbitraje debe absorber con semántica de evento.
Pruebas: ataque en cada fase de mantenimiento, durante pausa/escena y fuera de Anchor, sin doble
pago ni doble ejecución; latencia física medida separada de latencia de deliberación.

### AI-010 — Escenas coordinadas como dueñas temporales del motor (prioridad alta)

CoordinatedScene.begin:105 y tick:247 controlan sceneStop/move/act; ArticulatedBody:2554,
FlightBody:1026 y MetabolicBody:455,472 excluyen parte del motor/decisión mientras una escena corre.
La escena ya comprueba urgent al comenzar y en cada tick (:335); ForagingBody.sceneUrgent
incluye aire. No afirmar que las escenas ignoren emergencias.
Su guardado (:585) cancela coreografía en recarga pero conserva evidencia committed/detached;
act (:446 y siguientes) contiene transferencias discretas protegidas. El árbitro debe conservar
esta semántica y liberar actores/props de forma simétrica. Pruebas: interrupción antes/después
de contacto, dueño/pareja ausente, recarga y reintento sin duplicar comida, conchas ni reservas.

### Ruta específica de barnacles

SettlementFilterFeeding.tick:166–174 llama al registro de ModularFeeding y luego a AnimalBehavior.
Sus opciones y efectos son distintos al controlador cnidario general: añadir este adaptador a la
verificación horizontal y no darlo por cubierto solo porque la entidad sea ModularBody.

## Evidencia dinámica posterior al inventario

El registro real coincide con las 44 identidades del catálogo (TribrainRegistryInventoryTest),
y todas tienen preset explícito (BrainProfilesTest). Es cobertura de identidad/perfil, no de
ejecución de tres sistemas. La ronda completa actual ejecuta 617 GameTests: 580 pasan,
37 fallan; ver los dos archivos BASELINE_GAME_TEST_*. La curva y dominio de BrainProfile
están probados. Quedan contratos/contexto y cobertura de etapas/efectores antes de afirmar
auditoría/migración global completas. No se altera la política histórica para cerrar los fallos.

## CP03a — primera corrección de AI-001 conectada a producción

El mapa DECISION_CAPTURE_MAP.md distingue las seis entradas técnicas que llegan al registro
común (32 identidades), las rutas agregadas/porosas/sésiles y los auxiliares. Se precisan
las etapas de cada cnidario y la entrada separada de barnacles. No es cobertura dinámica total.

IntentRegistry ahora captura DecisionContext.BiologicalInputs una vez. LifeGoalRisk deja
de consultar al organismo por candidato; el muestreo y la información SOCIAL reciben el
mismo LearningFrame. continuationHealth usa ese snapshot. La construcción independiente
de biologicalSnapshot solicita suitability una sola vez. Las lecturas propias de los providers
no se sustituyen en este paso; tampoco se usa cache entre ciclos ni versiones ficticias.
DecisionCaptureIntegrationTest comprueba el límite de lecturas con 33 propuestas, tiempo único,
inmutabilidad, nueva captura por ciclo, umbral exacto de agua, hábitat desconocido, pausa y
persistencia en la memoria existente. AI-001 queda PARCIALMENTE RESUELTO; AI-002 a AI-010
siguen abiertos para sus adaptadores, efectos o medidas correspondientes.

Validación CP03a regenerada: cinco módulos y 1737 normales correctos. 16 focalizados:
15 aprobados y un fallo previo. 617 completos: 580 aprobados y 37 fallidos, con dos nombres
nuevos que pasan aislados en revisiones actual y previa; no se cierran ni se atribuyen.
Ver CURRENT_CASE_CONTROLS y TEST_RESULTS. AI-001 sigue parcialmente resuelto y el resto
requiere integración/medidas; los tres sistemas aún no controlan los cuerpos.

## CP03b: ejecución, escenas y origen de resultados

AI-007 avanza de contrato aislado a ActionExecution dentro de AnimalBrain. Los antiguos
pulsos vacíos de ModularFeeding, SettlementFilterFeeding, PorousFilterFeeding y caza de
FlightBody pasan a contener sus motores; ArticulatedBody corta el segundo paso si el primero
cede motor a escena/completa. La identidad no se recicla al liberar compromiso y NBT conserva
terminalidad y último ciclo ejecutado. No se declara cerrada cobertura global ni AI-009.

Se reproduce un riesgo de atribución: al sustituir un compromiso durante su motor, un éxito
antiguo con igual acción/objetivo podía completar la identidad nueva. El origen del pulso se
retiene y la API admite origen explícito para productores asíncronos. La evidencia real de
pago sigue aprendiendo, sin completar el reemplazo. Falta auditar cada productor legado.

Cuatro fixtures manuales necesitaban tiempo real de organismo: dos periodos de dieta/esqueleto,
recuperación de anémona, avance relativo del watchdog y conversión/reproducción de concha viva.
No cambia ninguna aserción. Los dos primeros pasan con código nuevo y CP03a; seis casos
que variaron en la primera suite también pasan aislados con CP03a. Falta la ronda final nueva.
