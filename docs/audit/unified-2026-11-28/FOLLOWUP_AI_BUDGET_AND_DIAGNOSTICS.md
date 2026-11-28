# Continuación de estabilización — 2026-11-28

Base dad1cac1ff7389365943685ae82e644744038acd. Única rama de trabajo: work/unified-stabilization.

## Cambios publicados
- 4687bb61d308455781367e732f5d7b627cc02bfe: IntentRegistry elimina ofertas exactamente iguales antes del límite por familia/global. No fusiona ofertas con distinta puntuación, gate o metadatos. Execute no repite una oferta idéntica rechazada y excluye evaluaciones no elegibles o no permitidas antes de gastar intentos. Tres regresiones: duplicados antes del límite, ofertas distintas para mismo destino, recuperación física con alternativa real. No se demuestra que los organismos del escenario largo generen esos duplicados ni que se resuelva ping-pong. Medir coste del LinkedHashSet/HashSet en el runner; no afirmar optimización de FPS.
- 428beb689470e598fff8baed71c47e7052863fa4: Decision.withChosen conserva emergencia y evaluaciones al publicar la alternativa aceptada. FlightBody ya publicaba la alternativa pero perdía la emergencia; MetabolicBody no actualizaba la evaluación elegida si aceptaba otra. Una regresión de identidad, señal y diagnóstico selected. No cambia el árbitro, costes, motores ni condiciones de emergencia.

## Evidencia
CI 46183837861 (código anterior bdf4d60): validation, focused-real-time y graphics pasaron; integration y focused-repair cancelados por concurrencia al subir nuevos cambios; kernel-comparison omitido. No confundir con una validación integral.
CI 46184503948 (código exacto 428beb6): pendiente al consultar. El commit de este informe sólo contiene docs y no dispara el flujo. El parche intermedio 4687bb6 tiene ejecución 46184427205, no usarla como evidencia del parche final.
Se comparó el diff de los dos nuevos commits: cuatro clases de producción y una clase de tests, sin cambios de recursos ni formato NBT. Cuatro tests nuevos; no ejecutados localmente.

## Pendientes
Conservar U01–U16 del PHASE_4_FINAL_REPORT.md, actualizando su evidencia únicamente con los resultados de la revisión exacta. Barnacle, oyster, oscilaciones, grooming, vuelo, cortejo, gravedad, mundo QA externo, rutas fuera del árbitro y rendimiento real no se declaran resueltos. No se creó rama nueva, no se modificó main, no se publicó JAR.
