# Resultados y estado de aceptación

## Estado

**PRERELEASE DE AUDITORÍA — ACEPTACIÓN BLOQUEADA por la suite ampliada de integración.** No equivale a una versión estable ni a una afirmación de que estén resueltos todos los fallos ecológicos de la partida del usuario. Se entrega el código corregido, compilado y la evidencia disponible, sin convertir fallos en éxitos.

## Ejecuciones conservadas

| Ejecución | Resultado verificable |
|---|---|
| Build limpio original | Compilación y JUnit correctos; una descarga inicial HTTP 403 se resolvió repitiendo con las mismas dependencias. |
| JUnit base + nativas explícitas | 1,674 invocaciones de regresión superadas; 34 entradas condicionales del build ordinario se ejecutaron realmente en tareas nativas. |
| Build limpio anterior al hallazgo A16 | `FINAL-CLEAN-BUILD.log`: correcto. 1,688 regresiones JUnit superadas, incluyendo 36 gráficas nativas; cuatro benchmarks adicionales superados. |
| GameTest selección histórica base | 246 pruebas; diez fallos en la ejecución conservada. |
| GameTest selección histórica primera prerelease | 246 pruebas; nueve fallos. Se investigaron y corrigieron contratos/fixtures obsoletas y bloqueos reales de respiración. |
| GameTest repetición focalizada | `pre1-gametest-retained.log`: 71/71 requeridas superadas. |
| GameTest ampliado previo a A16 | 606 registradas; antes del crash: 441 éxitos, 107 fallos, tres en curso y 55 sin iniciar según el último marcador. Abortó por `Outside Anchor grid`; no se cuentan las pendientes como superadas. |
| Comparativa base ampliada | 605 registradas; ejecución interrumpida por restauración del entorno. Último marcador: 356 éxitos, 94 fallos, una en curso, 154 sin iniciar. No es una comparativa completa ni demuestra ausencia de regresiones. |
| Prueba añadida de centinelas sobre producción original | Dos fallos reproducen el alias de claves inválidas; XML `baseline-invalid-key-confirmed.xml`. Primera versión de la fixture y su corrección de contrato también registradas. |
| Cliente gráfico real, antes de A16 | Tres ciclos completos sobre una arena desechable: Inspector, crías Sea snail/ataque, macroalgas, recarga, Nether/regreso, guardado, desconexión y cierre. Último ciclo con una superficie de oleaje y una página biológica realmente asignadas. |

El recuento corresponde a invocaciones JUnit/GameTest, incluyendo parametrizaciones y wrappers existentes, no a un número de requisitos únicos. No se suma una entrada condicional omitida como un éxito y después otra vez como éxito nativo.

## Revisión anterior a A19

`FINAL-RESTORED-BUILD-2.log`: **BUILD SUCCESSFUL**, compilación limpia y **1,691 invocaciones de regresión JUnit superadas**, incluyendo 36 gráficas nativas. Desglose: Core 204; Biology 153; Psychology 52; Environment 163 ordinarias + 22 nativas; Shores 1,083 ordinarias + 14 nativas. Las 36 entradas condicionales omitidas en la tarea ordinaria se ejecutan en sus tareas específicas y no se duplican en el total.

El primer build restaurado detectó dos fallos y se conserva: uno mostró la interacción de A16 con stocks históricos y se corrigió en el loader conservando el test; el otro fue la propiedad de recursos resuelta antes de tiempo (A18). La repetición limpia anterior usó -PclientResources explícito. Tras A18, `final-default-resources-test.log` ejecuta las seis pruebas Inspector062 con el fallback predeterminado, todas correctas.

`FINAL-SENTINEL-GAMETEST.log`: **1/1 prueba requerida superada** dentro del servidor real: consultas fuera del Anchor no escanean ni crean celdas biológicas. No reemplaza la suite ampliada.

## Integración ampliada anterior a A19

**607 GameTests ejecutados completamente antes de A19: 486 superados, 121 fallidos, sin crash del servidor.** `FINAL-ALL-GAMETEST-COMPLETE.log`, duración reportada por GameTest 9.940 minutos. Gradle termina con error porque las 121 aserciones requeridas no pasan; no se oculta ese código de salida. El crash A16 no se repite. El control de scope modular ahora pasa.

Esta es la razón de mantener bloqueada la aceptación. La lista final de métodos/mensajes/fixtures está en GAMETEST_FAILURES.md y en gametest-audit.json. La comparación ampliada original quedó incompleta por interrupción; no se pueden etiquetar automáticamente los 121 como defectos heredados ni afirmar cero regresiones de IA. Hay al menos un grupo con setup de substrato no preparado, explicado mediante sus contratos en el registro; otros requieren investigación individual. No se cambian balances para hacerlos pasar.

## Revisión final tras A19

`FINAL-BUILD-GENOME-FIX.log`: compilación limpia y **1,693 comprobaciones JUnit superadas, incluidas 36 gráficas nativas**. Biology pasa de 153 a 155 tests con los dos órdenes de inicialización fría. No hay fallos ni errores en esta batería. `original-genome-init-regression.xml` registra una prueba fallida y otra superada contra el Biology 2.3.10 recibido; `genome-final-summary.json` y sus XML registran el resultado corregido.

La repetición completa de los 607 GameTests después del cambio privado A19 queda pendiente. A19 no cambia el esquema ni los cálculos de genes; la suite anterior completa y sus 121 fallos permanecen como evidencia, sin declararla ejecutada de nuevo. La aceptación sigue bloqueada por integración.

## Pruebas nuevas / ampliadas

- Recurso de concha ausente, truncado y con coordenadas no finitas; diagnóstico de ruta, caché y recuperación en recarga.
- Recuperación del renderer de conchas y publicación atómica del manifiesto de cadáveres.
- Destrucción de buffers/fences reales desde hilos externos; idempotencia, reentrada y continuidad tras fallar un callback.
- Recarga oceánica conserva la máscara recibida mientras retira sus buffers GPU.
- Invalidación de deltas de red por sesión, dimensión y Anchor.
- Fuente de texto mayor que la columna: terminación, avance Unicode y wrapping.
- Respiración profunda de ballena con salida válida y presupuesto existente; estabilidad del destino; reutilización de aire visitado y exclusión de rutas fallidas.
- Todos los índices válidos de todas las geometrías soportadas, rechazo de claves con bit inválido y percepción fuera del Anchor sin crear estado biológico.

## Gráficos y límites

Las pruebas nativas usan contextos EGL reales y comparaciones de píxeles/atributos, además de objetos GL retirados comprobables. El cliente usa GLX/Xvfb con Mesa de software y audio nulo. No es el portátil del usuario. El log incluye advertencias del entorno offline de autenticación/audio, diferenciadas de excepciones del mod.

Las capturas muestran momentos concretos; no prueban ausencia universal de z fighting en toda animación/ángulo. El análisis estructural de 1,276 geometrías, 25,351 huesos y 33,244 cubos no detectó los defectos estructurales/UV que comprueba su script; no inspecciona visualmente cada fotograma de cada fenotipo.

Los tres ciclos de cliente históricos y las mediciones de rendimiento se realizaron antes de la corrección posterior A16. Los assets y el código gráfico son los mismos. La validación posterior de esa revisión se identifica por separado en el resumen final, sin atribuir retroactivamente otra revisión a aquellos logs.

## Pendiente

Resolver/clasificar individualmente todos los fallos del conjunto ampliado, terminar la comparación base/nueva, repetir escenarios sensibles de forma aislada y validar el mundo concreto «El Kariba» desde una copia. Su original no se ha abierto ni modificado. No hay evidencia de una observación anual del ecosistema ni de una calibración completa de balances.

Las órdenes reproducibles están en INSTALL.md; el registro de fallos conserva el nombre del método, mensaje, posición y ruta de la fixture cuando se puede resolver. Las correcciones justificadas de pruebas se explican en REPORT.md; no se eliminaron pruebas ni se utilizó `@Disabled`.

## Cliente gráfico de la revisión final tras A19

`FINAL-CLIENT-FIXED-1.log` y `FINAL-CLIENT-FIXED-2.log`: **dos ciclos completos correctos** en Mesa GLX/Xvfb. Se abrió y volvió a cargar el mismo mundo desechable, con el mismo UUID de Anchor `4fb6070e-fa7e-4a1e-b46f-4905771d1bda`. Ambos registran una página biológica y una superficie de oleaje asignadas, cuatro crías de Sea snail y cuatro restos/cadáveres/esqueletos de fixture; apertura real de Inspector, ataque a una cría, recarga completa de recursos, Nether y regreso, guardado, desconexión y cierre del proceso. Las capturas y latest.log finales se conservan. Se inspeccionó visualmente la captura de arena; no se infiere equivalencia de todos los ángulos de una imagen estática.

El primer intento adicional `FINAL-CLIENT-1.log` falló por el ciclo de inicialización A19 y se conserva como fallo, no como éxito. Los dos ciclos corregidos tienen BUILD SUCCESSFUL y no repiten ese error. Los avisos de autenticación offline y audio nulo del entorno están diferenciados de excepciones del mod.

`FINAL-SENTINEL-A19.log`: la regresión de consultas fuera del Anchor se repitió con la revisión final y Biology 2.3.11: 1/1 requerida superada, cierre normal del servidor. No sustituye la repetición pendiente del conjunto ampliado.
