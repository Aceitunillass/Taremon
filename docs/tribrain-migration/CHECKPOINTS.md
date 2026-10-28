# Checkpoints

## CP00a — source y rama recuperados

Estado: NOT_VALIDATED. Source de main `6b8b5e1` verificado: 11.033 blobs idénticos.
Este commit solo añade documentación de recuperación; no implementa IA ni cambia reglas de juego.
La revisión de este checkpoint es el commit que introduce esta sección, visible en el historial de la rama.
El build nuevo todavía no está validado. Ver BASELINE.md y STATUS.json.
Siguiente acción: resolver la preparación de Gradle; completar CP00 y auditar CP01 antes de implementar contratos.

Los siguientes checkpoints deben registrar resultados reales, SHA previo y archivos afectados.
No declarar CP01 completo solo por generar un catálogo estático: faltan pruebas dinámicas y trazado de ejecución.

## CP01a — inventario estático y hallazgos iniciales

Estado PARTIAL / NOT_VALIDATED. Predecesor a0a8a285024c49eb9dfaf2c0897ce1a63a3e2926.
44 Morph, 5 representaciones auxiliares, 33 coincidencias de entradas. Ocho hallazgos
estructurales documentados con pruebas propuestas; no ocho bugs jugables reproducidos.
Sin cambios de producción. Build sin validar, cero tests nuevos ejecutados.
El entorno temporal se reinició: toolchain y logs locales anteriores perdidos.
El ZIP CP00 se volvió a descargar y pasó SHA256, CRC y hash de los 11033 blobs.
La última salida observada del build indicaba fallo durante preparación; la causa detallada
no se recuperó. Debe repetirse, sin atribuir el fallo al código ni afirmar que es solo red.
Próxima acción: nueva preparación reproducible y completar auditoría dinámica antes de CP02.

## CP00b / CP01b — baseline recompilado y auditoría ampliada

Predecesor edc709048aa3346376087b2ff71a1ec80df6afc6. Build de cinco módulos correcto:
1693 normales +36 EGL, cero fallos, todas las 36 tareas ejecutadas, salida 0.
Los dos fallos previos de NeoForm se explican por ProcessHandle.command vacío;
adaptación exclusiva del arranque local, sin cambios de código de los mods.
Auditoría: diez hallazgos estructurales, escena/daño/barnacles trazados; contratos objetivo
y memoria saliente documentados. CP01 sigue en curso por cobertura dinámica e integración.
Siguiente acción: pruebas del registro real y perfiles inmutables; GameTests/guardados pendientes.

## CP02a candidato — primer contrato de perfiles

Predecesor ae0083036bca0fee1a6256286aad5fe2cc21882d. Estado NOT_VALIDATED_CANDIDATE.
Añadidos BrainProfile inmutable y BrainProfiles con 44 presets explícitos .50 PROVISIONAL.
Cinco pruebas nuevas: curva, dominio inválido, presets de tipos reales, tipo desconocido
y registro real contra AI_COVERAGE. No cambia aún ningún selector ni NBT de organismos.
CP01 continúa pendiente en sus comprobaciones dinámicas de etapas/efectos e integración;
se permite este contrato aditivo aislado porque no modifica decisiones ni efectos del juego.
CP02 completo requiere aún contexto, señales de emergencia, árbitro y estados de ejecución.
El baseline está resguardado en libfile_9afb9883facc819195cf1f382c7dac41.

## CP02a — contratos validados por unitarios

Código b37b75ebb5935a2d90ae58038947fcbcc1eed480. Build completo correcto.
Cinco nuevas pruebas pasan; 1698 normales acumulados (1488 reejecutados +210 Core reutilizados).
Registro runtime: 44 Morph inventariados y con perfil explícito. La selección conductual no cambia.
GameTests focalizados en preparación/ejecución; migración global y CP02 completo pendientes.

## CP02a / integración de referencia preservada

Código b37b75ebb5935a2d90ae58038947fcbcc1eed480. 7/7 focalizados a 20 TPS;
ronda completa 617 casos a 100 TPS: 580 aprobados, 37 fallidos, Gradle salida 1.
Registros completos y comparación histórica en BASELINE_GAME_TEST_*.
Perfiles unitariamente validados; integración global NO VALIDADA. CP02 completo y
migración conductual pendientes. No hay reducción de fallos atribuida a los perfiles.

## CP02b candidato — contratos ejecutables

Predecesor aada57c948a7200957b86e469062ff1f19c8dcfa. NOT_VALIDATED_CANDIDATE.
Añadidos contexto inmutable con versiones/ámbito, señales físicas y urgencias tipadas,
árbitro que reutiliza UtilityEngine, pipeline de tres funciones y ciclo explícito de
ejecución que reutiliza GoalExecution. Tests de contrato y escenarios en Biology.
No se conectan todavía a cuerpos: la autoridad conductual actual permanece única.
No cambia NBT, recursos, fisiología, escenas o aspecto. Falta validar compilación/tests.

## CP02b revisión de contratos

La primera versión fefe52d6cab49f5916cdb669d4137a9d739d18bb compiló y superó sus 25
pruebas nuevas. Se amplía antes de la integración: observaciones acotadas de percepción,
recursos y asociaciones; señales físicas críticas no degradables; curva configurable con
normalización y subconsciente positivo en C=0 y doble en C=1. Nuevas pruebas pendientes.
Los contratos permanecen desconectados del motor actual hasta completar la adaptación horizontal.

## CP02b validado por contratos

Código 02642f32ff6bf40bd0d91e9143c51bd6c2750c81; cinco módulos compilados, 1730
normales acumulados (1520 ejecutados +210 reutilizados), cero fallos; 32 nuevos.
Contexto, señales, pipeline, árbitro y ciclo de ejecución funcionales en pruebas de contrato.
Integración de organismos/NBT/escenas sigue pendiente, por tanto migración global NO VALIDADA.
Próxima acción: capturar contexto real y conectar adaptadores universales, memoria y ejecución
sin dos autoridades simultáneas; conservar baseline de 37 fallos y fixtures antiguos.

## CP03a candidato — captura biológica conectada al registro

Predecesor ab1fb485663ffa02e7736278957408c095c656ef. Primera mejora de la ruta de
producción: BiologicalInputs inmutable, captura única de hábitat/fisiología y LearningFrame
compartido por adaptación, información y continuación. Selector, motores y NBT existentes
se conservan. Mapa de rutas/etapas añadido; 32 identidades llegan al registro común,
las otras 12 y los auxiliares requieren adaptadores específicos. Siete pruebas nuevas.
Validación del commit candidato pendiente; un preflight local de Biology pasó 203 pruebas.
CP03 y migración global continúan incompletos; BrainPipeline no gobierna cuerpos aún.

## CP03a — recuperación y repetición de evidencia

Código 9c40bbe. Build anterior observado: cinco módulos, 1737 normales sin fallos,
1m46s; focalizados: 16 ejecuciones por 15 nombres, 15 aprobadas y un fallo de hábitat
DEEP_HAGFISH idéntico al baseline. Mantenimiento eliminó evidencia cruda antes de su
respaldo; los totales finales de la ronda completa se desconocen. Se recuperó el source
exacto y se repiten build/integración. No se usan registros desaparecidos como evidencia
adjunta, ni se afirma una ronda completa nueva aprobada.

## CP03a — captura validada por unitarios; integración abierta

Código 9c40bbe; source recuperado sin pérdida y evidencia regenerada. Cinco módulos,
1737 normales correctos, siete nuevos. 16 focalizados: 15 aprobados/1 fallo previo.
617 completos: 580 aprobados/37 fallidos. Dos nombres nuevos fallan en la suite pero pasan
los controles aislados de código actual y anterior: atribución inconclusa, no se cierran.
Evidencia de build ya guardada en libfile_b5f570ae72a0819193444b70379bbe9e.
CP03a conecta captura común y aprendizaje existente, no BrainPipeline ni ActionExecution
a los cuerpos. Migración completa y aprobación global de integración siguen pendientes.
Siguiente acción CP03b: scope/plazos físicos reales, vistas de memoria y único arbitraje.

## CP03b candidato — ejecución compartida y escenas

Predecesor 1047eaf272370bcfc24c9156e579a5d8672288db. AnimalBrain pasa a poseer
ActionExecution (un solo GoalExecution interno). Los motores de cnidarios/barnacles,
filtrado de esponjas y caza de gaviota se sitúan dentro del pulso protegido. Las escenas
suspenden las tareas mientras poseen el motor y las retiran al terminar, conservando
sus pagos físicos y committed/detached. Secuencia monotónica y evidencia de ciclo/terminalidad
se guardan como metadatos opcionales en DecisionPipeline Version=1; las rutas antiguas
siguen cargando. Suspensión guardada requiere nueva selección al cargar, no reproducción
ciega de una ruta/choreografía. No hay transacción atómica nueva de mundo+NBT.
21 pruebas unitarias nuevas y 4 GameTests nuevos, incluida matriz de 33 cuerpos reales.
Preflight anterior: Biology224 sin fallos y compilación de GameTests correcta; falta validar
este candidato final y sus escenarios. El árbitro/BrainPipeline continúan pendientes.

## CP03b — ejecutor conectado, integración global abierta

Código 67727b60d8cf910710dd477af9f34fa3005bba73. ActionExecution conectado a AnimalBrain,
motores auditados y escenas; NBT aditivo compatible, ciclo/terminalidad y origen de resultados.
1759 normales aprobados (22 nuevos;1549 ejecutados+210 reutilizados). Cuatro nuevos GameTests
pasan, matriz de 33 cuerpos. Focalizados21/22; completos584/621 con37 fallos requeridos.
Control completo CP03a579/617 con38 fallos; aislados de casos variables pasan en ambas revisiones.
No se declara cerrada la migración ni ausencia de regresiones. Presets/árbitro/contextos físicos
completos y rutas alternativas siguen pendientes. El build final se conserva en la versión1
de libfile_df6daa5fa2308191a6b944b4e59dd714; el paquete completo recibe su recibo al guardarse.

## CP03c reconstruido y revalidado — código17ebd00

Se recuperaron11092 blobs y todos coinciden conGitHub.
Los cinco módulos y1780 normales se ejecutaron y pasaron tras el reinicio;34 tareas
ejecutadas,19m10s incluyendo preparación fría. No es un benchmark.21 unitarios nuevos
en CP03c. Ronda624 en curso; no anticipar resultado. Gráficos36 archivados en0b3d96c.
La migración universal sigue incompleta. Ver REVALIDATED_BUILD.json y PRUNING_RECOVERY.

## CP03c: repertorio defensivo verificado

Código f3354595f75e812773abe154645141a13cbece5c.1780 normales aprobados
(1570 ejecutados,210 reutilizados), cinco módulos y6383 recursos/data idénticos.
Focalizados5/6 a100TPS: los dos enterramientos defensivos y los tres casos CP03c
pasan. Sigue fallando la expectativa histórica EMERGE con comida local disponible.
No cambia ningún assert histórico. Última completa17ebd00:587/624,37 fallos,
con nombres distintos de CP03b. No atribuir el total completo a f335459.
El paquete nuevo no se pudo guardar por library_storage_limit_exceeded; source
y resultados se conservan en la rama. No se cierra CP03 ni migración global.

Controles físicos de la elección enterrada:2/2 con genética aleatoria(58fab902),
2/2 repetidos con genoma baseline(b027e7a). Consumo finito y pago de hambre/reserva
comprobados; salida física completa al faltar alimento local. Caso histórico sin
modificar sigue fallando en la ronda3 de58fab902. No se declara aprobado ni se
retoca la fisiología para cambiar ese resultado. Los33 registros reales usan árbitro;
CP03d(memoria), CP04(rutas restantes) y CP05(diag/rendimiento) siguen pendientes.

## CP04 post-damage-dispatch source checkpoint — 2026-10-27

Following `784971143f3eb8df4d99972f72bdaec8c83ed8fd`, two small reef-host corrections were committed directly to `work/tribrain-global-ai`:

- `0f896eccb0972cb9abe5c61cd173560b9e019f67`: detach host UUID and unregister the aggregate on destructive removal independently of conditional detritus payment; prevents host links surviving after a prior mass credit or outside Anchor. Does not detach on mere chunk unload.
- `42c29e617c97385099d9cec43a7c1c024f501ec0`: only treat a loaded host as valid when the reverse host-slot UUID and Anchor match. Unloaded host continues to wait rather than detach speculatively.

Source inspection verifies the intended branches, **not** live physics or the full migration. At the last CI inspection, both new source revisions had in-progress runs (40540448424, 40540761487). Earlier run [40538286564](https://github.com/Aceitunillass/Taremon/actions/runs/40538286564) at `78497114` had successful normal and graphics jobs, failing integration. No comparison by specific GameTest name has yet been made for these new commits. See `CP04_SYMBIONT_HOST_UNLINK_2026_10_27.md` and `CP04_SYMBIONT_HOST_IDENTITY_2026_10_27.md`.

Remaining: GameTests for loaded/unloaded/changed host, death/coalescence and biomatter conservation; direct action/scenes/expiry audit; multi-actor transactions; save/restore safety; matched historical integration failures; benchmarks; eventual coverage ledger refresh. Do not mark COMPLETE or VALIDATED based on these source fixes.

## CP04 — reproductive motor preflight and CI evidence (2026-10-27)

Following reef-host checkpoints, `1a3c2d50021cf055338b2b797ddd9c17e787d16a` revalidates chosen barnacle bud sites and the donor before the physical reproductive payment; `6f453cdcd536317f24387db46f626caacf109080` refines the donor check to a single exact-partner physical predicate (avoiding repeated local entity discovery). Both source commits have dedicated CP04 notes; exact-source validation still required.

Run-log comparison for `78497114`, `0f896ecc`, `42c29e61` shows 632 GameTests in each, with 34, 34, and 39 required failures, respectively; normal validation succeeded on all three and native graphics succeeded on the first two (third pending at inspection). Differences by exact name and caveats are documented in `CP04_2026_10_27_CI_COMPARISON.md`. Do not infer five migration-caused regressions or five harmless flakes from counts alone.


## CP04 — exact runtime failures and fixture contracts (2026-10-27)

Work continued on the external AI's 6f453cdc/62a1f244 history. Source checkpoints da2cbe07 and 4e181dcc are followed by 4ef70290 (explicit activation vs manipulation accounting, real entity-tick measurement and prepared plankton habitat). Exact da2cbe07 CI ran 633 cases: 597 passed/36 failed; 4e181dcc ran 633: 600 passed/33 failed. Both normal suites passed. Counts include variable cases and do not attribute regressions.

Actual matching controls: immediate canonical shell attachment and atomic rejection passed da2cbe07; manual shell introduction/reload and aggregate starvation/mass persistence passed 4e181dcc. The complete shell scene now moves and pays; its 162 total units include one existing ShelteredRest activation plus at most 161 manipulation pulses. 4ef70290 separates those measurements without raising the manipulation budget.

A source/runtime audit corrected a previous migration claim: `SpatialEcosystem.migrate` has no call from tick and its queue has no producer, in both main 6b8b5e1 and the current branch. The new contextual destination helper is therefore not runtime coverage. Current world transport is ShoreCurrentTransport -> ConservativeTransport -> passiveTransfer, with PlanktonBehavior physical regime arbitration. Do not reintroduce active migration to make an old test pass: that would change authored ecology. `PassiveTransport012Test.allFourStocksDisperseWithoutVoluntaryRestGates` explicitly requires all four stocks to disperse independently of voluntary rest. The resting fixture now starts incoming cohorts exhausted as well, verifies refusal of paid locomotion, real reserve recovery and retained passive transport. Historical global migration counters include both physical passive and active-helper transfers.

New pending fixture checks use the real initial oxygen configuration and species/day/resilience grace and depletion durations. The cnidarian control additionally checks no early condition loss, and preserves condition loss after the actual boundary, pause, exact NBT and mass conservation. Sponge terminal stress is pre-existing deprivation near its physiological boundary with no food grant or funded reserve. The two-parent gull parcel test uses the existing supported x3 Anchor rate to allow serialized scenes plus cooldown in the unchanged wall-clock timeout; no meal/scene/cooldown duration is changed. No rates, assets, genetics, production physics or main files changed in this fixture block.

## 2026-10-28 — recovery and exact integration repair

Source `77083d2b6ea3e3b1a839202af77843ad34ab5027`; CI run `40780031679`. Native larval physical bounds are published immediately at birth; fixture corrections and independent focused repair job are described in CP04_RECOVERY_2026_10_28.md. Exact normal XML: 1,804 executed passed, 36 skipped graphics; separate native XML: 36/36 passed, zero skipped. Focused repair 7/12; real-time controls 13/14. Full integration was running when recorded. Source hashes were checked before the leased branch update. Main and user worlds unchanged. Migration NOT COMPLETE. Continue from RECOVERY_CURRENT.md and STATUS.json.

## CP04 — measured 3c589b7 and preparation/memory candidate

Run 40782778326 completed on exact source 3c589b7: ordinary build/tests, native graphics and kernel comparison jobs passed; full 622/635, focused 9/15 at requested 20 TPS, existing real-time 13/14. New competing-threat regression and complete larva/remains case pass in focused run. Full variable failures and global runtime acceptance remain open. Receipt CP04_3C589B7_VALIDATION.json. Next candidate adds actual regressions for structural preparation materialization and late-spawn HabitatMemory timestamps plus bounded fixtures. Not a completion certificate.

## CP04 — 066d9036 measured; world-height/recipient/frame candidate

Exact run 40785259004 ordinary and native graphics jobs passed; focused 13/21, original real-time 12/14. Bounded-survey, late-spawn/reload, competing-threat and gull court/nest focused cases pass. Thermal diagnostic proves repeated unscannable world-height cells; source also exposes RECEPTIVE cancelling its own accepted action. Candidate corrections and three regressions are not yet validated. Local environment became unavailable; edits reconstructed from exact GitHub source plus uniquely matched recorded replacements, with Git blob verification before update. Global authority/resumption/old-NBT/stress and external QA input remain open. No final JAR.

## CP04 — exact 066d9036 full result and strict memory-fixture reconciliation

Run 40785259004 completed:626/637 full,13/21 focused,12/14 real-time; ordinary and graphics jobs passed. Eleven exact failures remain in CLOSURE_QUEUE.csv. The following source candidate supersedes 5467c986 during CI solely to reconcile the original hundredth-improvement fixture's recorded age domain and real captured clock; no .01 comparison, continuation assert or timeout is relaxed. Do not cite the cancelled/superseded run as source validation.
