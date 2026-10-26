# Rendimiento

No hay benchmark nuevo de CPU, asignaciones, GC, TPS o FPS de la arquitectura tricerebro.
Los tiempos de Gradle/preparación no son medidas del rendimiento del juego.
Los hallazgos de cálculos repetidos y asignaciones JSON son estructurales; aún no cuantifican una mejora.

Antes de CP05: conservar seed, snapshots y población; medir percentiles por decisión/sensor,
asignaciones, GC, TPS y guardado. Comparar mismos workloads y separar las decisiones deliberadamente
distintas de cualquier cambio fisiológico. No alterar tasas, biomasa o física para obtener una mejora.

## CP03a: evidencia estructural, sin benchmark

La prueba instrumentada de IntentRegistry entrega 33 propuestas y comprueba una sola lectura
explícita de hábitat, tiempo, hambre, energía, felicidad, salud, amenaza, hidratación,
capacidades e interrupción en la infraestructura común. El coste de estas lecturas ya no
escala por candidato en LifeGoalRisk. Los providers y getters compuestos pueden mantener
sus propias consultas; no se afirma una sola lectura global del mundo ni mejora medida
porcentual de CPU/asignaciones, TPS o FPS. Las rutas alternativas siguen pendientes.

## CP03b

ActionExecution reutiliza su vista Result inmutable cuando estado/fase/motivo no cambian,
evita crear esa vista en cada lectura del control y conserva un único GoalExecution por
compromiso. No se mide aquí su efecto de asignaciones, CPU o FPS. El filtrado de esponja
mantiene una transferencia de resultado por periodo de alimentación; no se altera el
presupuesto de sensores, población, biomasa, tasas ni física para mejorar un benchmark.
Los 3.889/4.762 minutos son tiempos de suites semánticas a100 TPS, no rendimiento del juego.
