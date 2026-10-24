# Instalación, reproducción y reversión

## Instalación

**Consulta TEST_RESULTS.md antes de instalar: el estado de aceptación de esta prerelease está bloqueado por fallos pendientes de integración. Usa una copia de prueba.**

Minecraft 1.21.1, NeoForge 21.1.249, Java 21 y GeckoLib 4.8.4 externo.
Retira del perfil los cinco JAR anteriores de Taremon/AnchorLib y coloca el conjunto de esta entrega. No dejes dos versiones del mismo mod. Conserva GeckoLib y las demás dependencias de tu perfil.

- AnchorLib 2.0.11.
- AnchorLib Environment 2.0.11.
- AnchorLib Biology 2.3.11.
- AnchorLib Psychology 2.0.2 (addon opcional, incluido y compilado en el conjunto).
- Taremon Shores 0.8.0-pre.1.

No cambian los mod IDs. Los rangos declarados de dependencias aceptan este conjunto. No se distribuye GeckoLib dentro de los JAR de Taremon.

Prueba primero una copia de tu mundo y conserva un respaldo anterior. «El Kariba» no se abrió ni se modificó durante esta auditoría. Los mundos usados aquí son arenas desechables creadas por Minecraft GameTest.

Para revertir, cierra Minecraft, retira el conjunto de prerelease y repón el conjunto anterior. Ante cualquier duda sobre un guardado de prueba, recupera también su respaldo. No se ha introducido una migración ni un esquema de guardado nuevo.

## Compilación

Desde la raíz del source, con JDK 21:

```sh
bash gradlew clean build -PwithPsychology
```

Windows: `gradlew.bat clean build -PwithPsychology`.
Los cinco resultados quedan en `modules/<module>/build/libs/`. La marca `RELEASE_REVISION` enlaza esta entrega con la revisión de código auditada. Un build local modificado debe indicar su revisión mediante `-PreleaseRevision=<revision-propia>`.

## Pruebas gráficas explícitas

```sh
bash gradlew :anchorlib-environment:nativeGraphicsTest :taremon-shores:nativeGraphicsTest -PclientResources=/ruta/al/client-resources.jar
```

Requieren OpenGL/EGL y las librerías nativas correspondientes. El JAR de recursos de Minecraft puede proceder de los artefactos de NeoForm del propio build. La suite normal mantiene entradas condicionales para estas pruebas; las tareas nativas las ejecutan realmente en procesos aislados.

## Integración real de servidor

```sh
bash gradlew :taremon-shores:runGameTestServer -PgameTests -PwithPsychology -PgameTestDirectory=/ruta/desechable
```

Sin `gameTestNamespaces`, se ejecutan todas las pruebas registradas. Para una repetición focalizada, usa `-PgameTestNamespaces=namespace1,namespace2`. El catálogo `tests/gametest-namespaces.txt` enumera las namespaces detectadas; no limita el build por defecto. Usa un directorio nuevo, separado de tus partidas. Las clases GameTest no se empaquetan en los mods de producción.

## Regresión de inicialización genética

La suite normal ejecuta ambos órdenes fríos con classloaders aislados. Para reproducir específicamente el defecto sobre el JAR original adjunto (resultado esperado: falla el orden enum primero):

```sh
bash gradlew :anchorlib-biology:test --tests '*Genome17InitializationTest' -PgenomeInitBaselineJar=/ruta/AnchorLibBiology-2.3.10.jar
```

No activar esa propiedad en la comprobación normal de la prerelease. No se cambia ni se sobrescribe el JAR original.

## Medición

```sh
bash gradlew :anchorlib-environment:auditBenchmarks :taremon-shores:auditBenchmarks -PauditJfr -PwithPsychology
javac tools/validation/pre1/RetentionBenchmark.java
java -cp tools/validation/pre1 RetentionBenchmark
```

Los benchmarks tienen sus propios resultados JUnit; `auditJfr` guarda una grabación por módulo. El benchmark de retención compara la operación de listas anterior con la operación de conjuntos actual, no FPS de Minecraft.

Para perfilar una sesión real, añade `-Dtaremon.render.profile=true` a los argumentos de Java. Los contadores existentes informan cada 240 fotogramas sobre páginas, bytes subidos, probes, dibujos diferidos y vaciados. Opcionalmente usa JFR de Java 21. Mantén constantes mundo, cámara, resolución, distancia, población, temperatura del portátil y opciones gráficas al comparar.

## Protocolo de cliente desechable

`tools/validation/pre1/client.gradle` incorpora exclusivamente al entorno de desarrollo el harness `Pre1ClientAudit`. Arranca `runClient` con `-PgameTests -PwithPsychology -PauditClientDirectory=/ruta/desechable --init-script tools/validation/pre1/client.gradle`. Requiere un mundo llamado `Pre1Audit` dentro de `saves/` de ese directorio. El harness modifica esa arena, introduce organismos y cambia de dimensión; no lo ejecutes sobre una partida de juego.

Comprueba apertura, inicialización, organismos translúcidos, ataque a crías de Sea snail, Inspector, recarga, salida/regreso de dimensión, guardado, desconexión, cierre y segundo arranque. Los resultados ejecutados y pendientes se enumeran en REPORT.md, no se deducen de la existencia del harness.

## Verificación de invariantes

```sh
python tools/validation/pre1/invariants.py --baseline-source SOURCE_ORIGINAL.zip --source . --output invariants.json
python tools/validation/source_audit.py
```

El comparador no modifica el ZIP de entrada ni reescribe contratos de recursos. Los únicos recursos de producción editados son cuatro descriptores de versión del mod. El parche entregado se aplica a la raíz del source original con `git apply`.
