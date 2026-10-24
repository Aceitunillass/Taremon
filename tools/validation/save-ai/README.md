# Observador de El Kariba (desarrollo)

No se incluye en los JAR de producción. Registra decisiones sin ordenar actividades a la fauna.
Usar siempre una copia del save; la ejecución guarda el mundo al salir.

Desde la raíz del source, con Java 21:

```sh
./gradlew -PgameTests -PwithPsychology -I tools/validation/save-ai/observe.gradle -PauditRunDirectory=/ruta/a/directorio-de-prueba -PauditTrace=/ruta/a/traza.jsonl :taremon-shores:runServer
```

El directorio de prueba debe contener la copia del save como `world/`, `eula.txt` con el acuerdo de licencia aceptado y `server.properties` con `level-name=world`. El observador carga el área de chunks -3..3 de ambos ejes, suficiente para el Anchor de este save, y finaliza tras 2.400 ticks. Cada 20 ticks registra las necesidades, posición, hábitat y propuestas de todos los organismos cargados. Las muestras con un Anchor preparando el terreno no se usan para juzgar movimiento.

Las trazas de la auditoría y resúmenes están en `docs/validation/audit-0.5.0`. El save no se redistribuye con el mod.

Esta versión añade `.metrics` (CPU del hilo de servidor y del proceso, duración por tick, asignaciones del hilo y heap) y `.heap` (heap usado después de una GC explícita final). La GC sólo se solicita al finalizar la observación; no forma parte del mod ni del intervalo medido. Las trazas/JSON se escriben después de registrar el coste del tick.

Para comparar versiones utiliza copias independientes del mismo save, el mismo Java, heap, mods y propiedades; ejecuta una a continuación de otra. Separa la preparación y el calentamiento de la simulación activa. La configuración del paquete se registró con `-Xms512m -Xmx2G`. No ejecutes compilaciones u otros benchmarks simultáneamente.
