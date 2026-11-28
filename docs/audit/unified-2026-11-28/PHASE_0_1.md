# Fase 0 — Unificación selectiva (2026-11-28)
Rama de trabajo única propuesta: `work/unified-stabilization`. Base exacta: `25894585f65872e9249e1330d91a2f2d7a6e6aa4`. No es una entrega estable ni una fusión a main.

| Rama de origen | SHA | Decisión |
|---|---|---|
| main | 6b8b5e1 | Ancestro (92 commits), no reaplicar |
| reports2 | d7dacb8 | Ancestro (93 commits), no reaplicar |
| reports2-candidate | 038956a | 9 archivos biológicos/QA ya están en main; versiones posteriores de tres archivos se preservan. Excluir WaveQuadOrder experimental y su test |
| reports2-recovery | 4dbcbb2 | Igual criterio; no reintroducir ordenación de oleaje rechazada por REPORTS2 |
| checkpoint/2026-10-25-final-handoff | caa3d5b | Conservar HANDOFF histórico bajo docs/checkpoints; no tratar como instrucciones vigentes |
| review/consciousness-neutrality-2026-10-27 | 7df8626 | Tres blobs Java idénticos en base; documento actualizado en base confirma integración. No reaplicar |
| work/tribrain-global-ai | 2589458 | Base; conservar los 92 commits posteriores a main |

Comparación de blobs: los nueve archivos no relacionados con oleaje de las ramas REPORTS2 alternativas coinciden con main. En la base tricerebral, ModularFeeding, ModularBody y ReportedMotionRegressionGameTests tienen modificaciones posteriores; los otros seis coinciden con main. Las dos ramas alternativas tienen el mismo WaveQuadOrder experimental y pruebas de recuperación distintas. Main documenta su rechazo (zero wave-sort reuse); no restaurar por mera pertenencia a una rama. Los tres archivos Java de neutralidad (ActionArbiter, ActionArbiterTest, TribrainRegistryIntegrationTest) tienen SHA idéntico al de la revisión. Su documento vigente ya indica incorporación directa. Este es un ensamblaje selectivo de contenido, no una fusión de ascendencias divergentes ni una eliminación de ramas. Mantener referencias históricas hasta aceptación.

## Fase 1 — Plan de reparación
Evidencia: [CI 40832512526](https://github.com/Aceitunillass/Taremon/actions/runs/40832512526), SHA base exacta. Pasaron validation, graphics, focused-real-time y kernel-comparison. Fallaron integration (9) y focused-repair (4). No hay evidencia de compilación rota.
- BARNACLE_COLONY: falla realhabitatandwireforfaunacnidariansandgull en ambas cadencias. Trazar preflight, hábitat físico, propietario de acción, momento de muestreo. No cambiar límites ambientales.
- localizeddrillingandreactiveoysterguard: falla en ambas cadencias. Separar contacto, perforación y daño pagado; guardia sólo ante evento real. Conservar controles negativos.
- twentysimulatedminuteswithsixtysixrealanimals: exceso de cambios de gaviota. fiftyanimalperformancemeasurement: alternancia A-B-A-B de gaviota/prawn. Trazar selección, continuidad, identidad de objetivo y memoria de fallos. No rebajar asserts ni umbrales globales.
- actualsafegroomispaidboundedandthreatinterruptible: verificar propuesta elegible, coste de activación y mantenimiento e interrupción por amenaza.
- surveypersist: medir ruta, compromiso y cancelación a 60/140 ticks; no imponer vuelo por fuera del árbitro.
- realcontactcourtshippaysoneortwopersistenteggs: bucle TAKEOFF/INSPECT, comprobar contacto y geometría, reserva y NBT.
- emergedanimalsfallontodrygroundthroughordinaryticks: falla a 100 TPS pero pasa en control 20 TPS; aislar fixture y disponibilidad del mundo.
- suppliedworldpausethenx3preservesgullandkeepsserverrunning: falta mundo QA externo (13,3,-4); no falsificarlo ni eliminar el test.
- Dos errores secundarios de serialización de libro de GameTest: mensajes extensos de survey/courtship. Conservar diagnóstico completo aparte y acotar mensaje de fallo, sin alterar condición.
- Revisar rutas abiertas en CP04_2026_10_28_OPEN_ROUTE_AUDIT.md: PorousFilterFeeding/seekHost y MetabolicBody.selectSupport. Plankton: transporte pasivo real, helper activo inalcanzable; no crear locomoción por error.
- Rendimiento: comparar baseline y candidato con misma semilla, población y runner; conservar masa/biología. No afirmar FPS a partir de GameTests acelerados.
- Validación: Java 21, Gradle 8.12, architectureCheck, test, nativeGraphicsTest, GameTests aislados 100 TPS y controles 20 TPS; comparar nombres/razones. Cliente real, persistencia y mundo externo siguen siendo gates.
