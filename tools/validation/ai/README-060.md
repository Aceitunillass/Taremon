# Experimentos de componentes 0.6.0

Estos programas ejecutan las clases de producción de aprendizaje y fisiología. No abren Minecraft, no cargan el mundo completo y no miden FPS. Los datos de aceptación están en `docs/validation/audit-0.6.0`.

## Preparación (Java 21)

Desde la raíz del source:

```sh
./gradlew -PwithPsychology test :taremon-shores:writeValidationClasspath
```

El classpath se escribe en `modules/taremon-shores/build/validation/test-classpath.txt`. Para compilar los harness Java, utiliza ese contenido como `-cp` de javac y un directorio temporal de salida. Después añade ese directorio al classpath de java. En Windows, separa entradas de classpath con punto y coma.

```sh
mkdir -p build/experiments060
TAREMON_EXPERIMENT_CP="$(cat modules/taremon-shores/build/validation/test-classpath.txt)"
javac -proc:none -cp "$TAREMON_EXPERIMENT_CP" -d build/experiments060 tools/validation/ai/LearningExperiment.java tools/validation/ai/AlgalReplayExperiment.java
java -Xms256m -Xmx512m -cp "build/experiments060:$TAREMON_EXPERIMENT_CP" LearningExperiment current
```

LearningExperiment imprime JSON: comparación activado/desactivado, 32 semillas emparejadas, reversión a ensayo 400, recarga de memoria y benchmarks de componente. No añade epsilon aleatorio externo al modelo de producción. `baseline` solo ejecuta el benchmark compatible con 0.5.1; para compararlo, usa el classpath de una compilación independiente de aquel source, sin mezclar JARs.

AlgalReplayExperiment necesita la ruta al archivo NBT original de una copia extraída del save:

```sh
java -Xmx1G -cp "build/experiments060:$TAREMON_EXPERIMENT_CP" AlgalReplayExperiment /ruta/copia/El_Kariba/data/taremon_shores_ecosystems.dat
```

Lee el NBT, no guarda sobre él. Supone agua/soporte válidos, luz 0,3, temperatura 14 °C y profundidad 3 m; comparte los recursos reales de cada celda. No ejecuta clima, transporte, depredación o reciclaje global de cadáveres. Las comparaciones de salud son del componente controlado, no del ecosistema completo. La diferencia de CPU entre versiones no es comparable si en una mueren las plantas antes y dejan de actualizarse.

Para las pruebas nativas, utiliza un directorio de mundo NUEVO y distinto de tu partida:

```sh
./gradlew -PwithPsychology -PgameTests -PgameTestDirectory=build/qa-060-fresh :taremon-shores:runGameTestServer
```

Comprueba el número real de casos y `All 220 required tests passed`; BUILD SUCCESSFUL por sí solo no prueba que se seleccionaran casos. NeoForge filtra por namespace de plantilla: la prueba nueva de fuente mineral tiene plantilla propia para asegurar su selección. Los JAR instalables solo contienen `main`, nunca observadores o plantillas de pruebas.
