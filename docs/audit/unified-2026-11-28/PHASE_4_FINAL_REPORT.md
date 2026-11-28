# Fase 4 — Auditoría final de la integración selectiva (2026-11-28)

**Resultado: checkpoint parcial, no apto para main.** La revisión de cambios propios ha terminado; la estabilización integral solicitada y la auditoría línea a línea del proyecto no están completadas.

## Historial verificable
- Base: 25894585f65872e9249e1330d91a2f2d7a6e6aa4.
- Fases 0/1: a3df8cd68e15f93156545e106d8c54968ee2b135 (plan y handoff histórico).
- Fase 2: 5dfb90338817172b2559e242722ff05d171017e9 (árbitro y diagnóstico survey).
- Fase 3: bdf4d6002c5e37b53f7627b1bade4ab5696c3371 (hotfix de diagnóstico de cortejo, controles de elegibilidad/emergencia y CI).
- CI de código exacto: https://github.com/Aceitunillass/Taremon/actions/runs/46183837861, en ejecución en el momento de redactar. El commit de este informe sólo añade documentación; el workflow ignora docs/**.

## Revisión estática de los cambios propios
Se compararon ambos árboles Git recursivos, no truncados: 11.171 blobs en base y 11.173 en el hotfix. Diferencias exactamente en siete rutas, sin eliminaciones: dos documentos nuevos, un workflow, una clase Java de producción, un test unitario y dos clases GameTest. Recursos src/main/resources intactos. No cambios de genética, física, anatomía, NBT, IDs o límites poblacionales. Java por módulo (incluye pruebas): anchorlib 145, environment 199, biology 127, psychology 27, shores 690; 1.188 en total. El cotejo de hashes de todos los archivos no implica haber leído las 1.188 clases.

- UtilityEngine.select: el recorrido descendente sobrescribía current con duplicados posteriores de menor valor. Se retiene la primera propuesta elegible/permitida que coincide con el compromiso. Los umbrales, ranking, histéresis y prioridad de emergencia no se modifican. Se añaden dos regresiones para mínimo compromiso, margen de cambio, candidato inviable y emergencia. El efecto en gaviota/prawn no se ha demostrado; no afirmar que los GameTests de oscilación estén reparados.
- D23ArchitectureGameTests: conserva condición de persistencia del vuelo; desplaza JSON completo al log si falla. El resultado biológico sigue abierto.
- GullGameTests: conserva condición, plazo de 1100 ticks y aserciones de masa/NBT; limita mensaje del libro y registra diagnóstico a 1090 ticks si aún no hay nido. Si falla antes de ese tick, puede no aparecer el diagnóstico tardío: revisar en CI. No se ha reparado el comportamiento de cortejo.
- Workflow: añade rama unificada a push; CI iniciado. No se desactivaron pruebas ni se modificaron comandos, tasas, tolerancias o timeouts.
- No se detectaron otras modificaciones accidentales en los árboles. No se garantiza ausencia de errores de compilación o runtime en el parche nuevo.

## Puertas abiertas
| ID | Problema | Evidencia y aceptación |
|---|---|---|
| U01 | Barnacle habitat | Fallaba en ambos jobs anteriores; comprobar hábitat físico/ejecución y pasar caso a 20 y 100 TPS |
| U02 | Oyster guard | Fallaba en ambos; probar aproximación/perforación sin guardia antes de daño real |
| U03 | Cambios de acción | Gaviota >20 por ventana; mantener test estricto, reproducir y atribuir causa |
| U04 | Ping-pong | Alternancia de destinos en gull/prawn; confirmar o descartar relación con duplicados y resolver causas restantes |
| U05 | Acicalamiento | Comprobar selección, pago y amenaza en actualsafegroomispaidboundedandthreatinterruptible |
| U06 | Vuelo | surveypersist sigue sin prueba verde de comportamiento |
| U07 | Cortejo | realcontactcourtshippaysoneortwopersistenteggs sigue sin prueba verde |
| U08 | Gravedad | emergedanimalsfallontodrygroundthroughordinaryticks variable según cadencia; reproducir con carga equivalente |
| U09 | Mundo externo | suppliedworldpausethenx3preservesgullandkeepsserverrunning requiere copia QA auténtica; no fabricar |
| U10 | Autoridad incompleta | PorousFilterFeeding.seekHost/MetabolicBody.selectSupport: migrar selección de destino, validar efectos pagados, no confundir física pasiva |
| U11 | Plankton | Helper activo inalcanzable; aclarar cobertura, mantener transporte conservativo |
| U12 | Persistencia | Cobertura por etapa, resumption, escenas, NBT, referencias entre Anchor/chunks |
| U13 | Rendimiento | Mismo runner, semilla y población; kernel anterior no equivale a FPS/TPS real. Medir antes/después sin rebalancear |
| U14 | Arquitectura y recursos | Auditoría línea a línea de los cinco módulos, Inspector, entorno y render pendiente |
| U15 | Diagnóstico QA | Confirmar que ambos errores de serialización de libro desaparecen sin silenciar los fallos originales |
| U16 | Nuevo parche | Obtener resultados de CI de bdf4d6002c5e37b53f7627b1bade4ab5696c3371; comparar nombres/razones; si aparecen regresiones, conservarlas en un nuevo checkpoint autorizado |

## Bloqueos y límites
git ls-remote del contenedor falla con Could not resolve host: github.com. Java 21 disponible, pero no hay checkout ni dependencias de Gradle/NeoForge en este entorno. Lectura y escritura remota mediante GitHub permitieron comparar y publicar commits, no ejecutar una build local. CI del parche estaba in_progress; no se declaran pruebas nuevas superadas. No se ha utilizado la partida del usuario. No se han eliminado ramas ni incorporado a main. La unificación es selectiva de contenido; no es merge de todos los padres divergentes.

## Cierre
Conservar esta rama como único destino de trabajo futuro, sin borrar fuentes históricas. No publicar JAR ni fusionar a main hasta resolver puertas abiertas, confirmar CI y completar la auditoría técnica. El informe es el cierre del checkpoint, no una certificación de que se hayan completado todos los requisitos originales.
