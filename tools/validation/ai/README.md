# Validación y medición de IA

El benchmark mide exclusivamente la estimación numérica usada para ordenar propuestas, no el tick entero ni FPS.

1. Compila cada source con Java 21 y ejecuta `./gradlew -PwithPsychology :taremon-shores:writeValidationClasspath`.
2. Para la 0.4 utiliza su classpath y `python tools/validation/ai/run_kernel.py /ruta/test-classpath.txt detailed /ruta/baseline.json`.
3. Para la 0.5 utiliza su classpath y `python tools/validation/ai/run_kernel.py /ruta/test-classpath.txt preview /ruta/current.json`.
4. Mantén el mismo Java/heap/equipo y ejecuta secuencialmente. Compara checksum y muestras; no interpretes el resultado como aceleración del juego completo.

Cada JVM realiza 30.000 calentamientos y siete muestras de 30.000 operaciones; recoge nanosegundos de CPU del hilo, tiempo transcurrido y bytes asignados mediante ThreadMXBean. El checksum evita descartar el cálculo. Los escenarios se crean antes de medir. No se añade JMH ni otra dependencia a producción.

El observador del mundo está en `../save-ai/`; allí se explica cómo medir ticks con una copia del save. `research-manifest.json` identifica las fuentes gdx-ai consultadas sin redistribuir el código de la biblioteca.
