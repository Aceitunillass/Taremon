# Taremon Shores 0.7.9.6 OPT – corrección de compilación y pruebas (TESTFIX)

## Evidencia externa recibida del ordenador Windows (22/10/2026)

- `COMPILACION_LOGS/compilar_wrapper_1.log`: `BUILD SUCCESSFUL` con `clean assemble`. Generados los cinco JAR de AnchorLib, Environment, Biology, Psychology y Shores.
- `COMPILACION_LOGS/pruebas.log`: `:taremon-shores:test FAILED` con **1.059 tests, 7 failed, 8 skipped**. Los otros cuatro módulos terminaron sus tareas de test.
- **No hay error `compileJava`**. Los avisos de APIs obsoletas no detienen el build.
- `RESULTADO.txt` original confirma `JAR: 5` y `Tests: FALLIDOS`.

## Correcciones sin modificar gameplay

Único archivo modificado de producción: `modules/taremon-shores/src/main/java/com/taremon/shores/client/BiologyClient.java`.

- Se corrige el atajo de presentación de biomasa que confundía `+0.0f` con `-0.0f`. El cálculo original `Math.max(0, ...)` normaliza el cero negativo: el atajo vuelve a ejecutarse exclusivamente cuando devuelve exactamente el mismo objeto y los mismos bits que la ruta original. El test de comparación de bits `Beta3245GeometryParityTest.signedZeroAndPendingPresentationPreserveBaselineBits` NO se ha modificado.

### Pruebas reparadas sin cambiar lógica productiva

1. `Expansion326Test`: `Path.relativize(...).toString()` utiliza `\` en Windows; convertir la ruta de recursos a `/` para GeckoLib y para el cargador de assets.
2. `BiologyTest`: el propósito es garantizar que madurez sin biomasa suficiente no libera descendencia. Con el coste actual de la macroalga (0,125), la biomasa inicial (1) ya es suficiente; establecer explícitamente biomasa 0 para comprobar el bloqueo por recursos, luego biomasa 4 y progreso insuficiente para comprobar que no se reproduce espontáneamente.
3. `SecondBatchTest`: la masa de los propágulos puede ser 0,125 (macroalga) o 0,5 (otros): comprobar conservación exacta de la masa real pagada, no una constante para todas las especies.
4. `Prerelease01Test`: el requisito de conservación de caras nativas no impide caras nuevas. Se verifica que TODAS las caras antiguas y coordenadas UV se conserven byte a byte y en orden, aunque existan nuevas placas.
5. `BiologyCorrectionTest`: algunos vértices flexibles están en pivotes de desplazamiento 0. La base y los extremos siguen anclados, y se exige que al menos uno de los vértices interiores se anime.
6. `Wip12ReproductionTest`: adaptación a la reserva actual exigida por `AnimalReproduction`: hembras 0,8; machos 0,2; juveniles siempre bloqueados. No se cambian sus reglas.

Los 7 tests fallidos se encontraban presentes en el source 0.7.9.6 original. La implementación productiva asociada a los cinco fallos históricos también es idéntica en original y OPT. Las actualizaciones de pruebas están justificadas por las reglas presentes, no por cambios nuevos de producción.

### Script Windows

`COMPILAR_TAREMON_0796.ps1` devuelve código de error 2 tras producir registros y JAR si algún test falla. Antes imprimía advertencia pero retornaba éxito, confundiendo a ejecutores externos.

## Evidencia y límites

- Auditoría sintáctica local con `JavacTask.parse()` Java 21: **1.095 archivos `.java` parseados y 0 errores**.
- **No se ha ejecutado Gradle/JUnit en este contenedor** (sus dependencias del desarrollo NeoForge no están disponibles aquí). En particular, no se afirma que ahora estén los 1.059 tests en verde. Pueden aparecer más fallos una vez resueltos los primeros.
- Las pruebas y el gameplay deben contrastarse con la ejecución Windows: `gradlew.bat --no-daemon --console=plain -PwithPsychology architectureCheck test` y `gradlew.bat --no-daemon --console=plain -PwithPsychology assemble`.
- JAR compilados anteriores del ordenador (los recibidos en `TAREMON_0796_OPT_JARS.zip`) corresponden al código **sin esta corrección** de cero negativo. No deben sustituirse en una partida principal sin reconstruir.
- No se ha modificado la partida guardada `El Kariba` ni ningún recurso de juego.
