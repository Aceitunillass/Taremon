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
