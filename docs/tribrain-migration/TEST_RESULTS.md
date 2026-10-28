# Validación real del baseline

Código de partida: edc709048aa3346376087b2ff71a1ec80df6afc6 (producción idéntica a 6b8b5e1).
Java21.0.2, Gradle8.12, NeoForge21.1.249; Psychology incluido.
Build de cinco módulos y nativeGraphicsTest de Shores/Environment: salida 0,
BUILD SUCCESSFUL, 36 tareas ejecutadas, 4m44s (tiempo de build, no benchmark).

| Módulo | Normales ejecutados | Gráficos EGL | Fallos |
|---|---:|---:|---:|
| Core | 210 | 0 | 0 |
| Biology | 162 | 0 | 0 |
| Psychology | 56 | 0 | 0 |
| Environment | 163 | 22 | 0 |
| Shores | 1102 | 14 | 0 |

Total 1693 normales +36 EGL. Los 36 casos omitidos en test normal corresponden a
los ejecutados por las tareas gráficas. No se ha iniciado cliente interactivo.

Dos intentos iniciales fallaron antes de compilar mods: consulta de ruta Java vacía
en NeoFormEngine y después en ExternalJavaToolAction. La adaptación local de arranque
permitió ejecutar el baseline completo sin tocar código, tests o versiones de dependencias.
Se conservan logs, XML, hashes y manifiestos en el paquete de evidencia.

GameTests: pendientes en esta ronda; los siete y los 43 registros del handoff son evidencia histórica.
Las pruebas de perfiles nuevos se registrarán aparte; no forman parte de estas cifras.

## CP02a — contratos de perfiles y registro

Revisión de código: b37b75ebb5935a2d90ae58038947fcbcc1eed480.
Build de cinco módulos: salida 0, 1m7s, 14 tareas ejecutadas y 20 up-to-date.
Resultado acumulado normal: 1698 aprobados, cero fallos. En esta invocación se ejecutaron
1488 normales de Biology/Environment/Psychology/Shores; los 210 de Core se reutilizaron
del baseline, sin cambios de código. Las 36 gráficas corresponden al baseline anterior;
no se reejecutaron por añadir perfiles sin efectos de render. Se conservan timestamps XML.

Cinco pruebas nuevas pasaron: BrainProfileTest (2), BrainProfilesTest (2),
TribrainRegistryInventoryTest (1). El test de registro recorre los Guild/Morph reales
y coincide con las 44 identidades del CSV. No demuestra todavía cobertura del pipeline
tricerebro, etapas, emergencias o motores.

GameTests focalizados iniciados en QA/tribrain-baseline, con descarga inicial de assets
y sin saltar preparación. El resultado se registrará al terminar; aún no se da por aprobado.

## Ronda completa de integración terminada

En b37b75e: **617 GameTests completos, 580 aprobados y 37 requeridos fallidos**.
Servidor QA aislado a 100 TPS para comprobaciones semánticas; no es un benchmark.
El servidor completó 617 casos y guardó/cerró el mundo; Gradle salió con código 1.
Los siete focalizados previos pasaron a 20 TPS (salida 0). No se aumenta ningún timeout
ni se cambia ninguna aserción. BASELINE_GAME_TEST_FAILURES.csv conserva los 37 fallos.
BASELINE_GAME_TEST_SUMMARY.json contrasta nombres con los 43 registros históricos.
Hay nombres repetidos entre fixtures: no interpretar la diferencia 43→37 como seis bugs corregidos.
El stdout de la ronda completa no contiene los AUDIT_CASE_RESULT esperados; se usa
el log real del servidor, su total final y las 37 líneas LogTestReporter. No se inventan
nombres/tiempos individuales para los 580 aprobados. Logs completos en el paquete de evidencia.

Verificación binaria: respecto al baseline, solo cambian manifiestos y se añaden
BrainProfile.class, BrainProfile$InfluenceWeights.class y BrainProfiles.class. Ninguna
clase existente cambia. 6383 entradas assets/data idénticas. Ningún JAR contiene clases
QA ni HostAgent. Los cinco manifiestos apuntan a b37b75e.

## CP02b — contexto, emergencias y ciclo de ejecución

Código: 02642f32ff6bf40bd0d91e9143c51bd6c2750c81. Build de los cinco módulos termina
con salida 0; el daemon confirma BUILD SUCCESSFUL en 1m16s. El stdout del wrapper
quedó parcial durante compileJava, por lo que la evidencia conserva salida final,
resumen del daemon, XML y manifiestos: no se infiere fallo por stdout incompleto.

1730 normales acumulados, cero fallos. Biology pasa de 164 a 196 tests: **32 nuevos**
en este hito (34 tests de contratos en total contando los 2 de BrainProfile ya existentes).
Core 210 se reutilizó; Biology196, Environment163, Psychology56 y Shores1105 se
ejecutaron en este build. 1520 ejecutados +210 reutilizados =1730. Los 36 EGL y
617 GameTests corresponden a baselines anteriores y no se presentan como reejecutados
en CP02b: ninguna ruta existente usa todavía estos nuevos contratos.

Cubierto: contexto/scope/versiones/tiempo y colecciones inmutables, límites locales,
recuerdos futuros rechazados, críticos no degradables incluso C=1, imposibilidad física,
riesgos leves y aprendizaje básico C=0, curva configurable/normalizada, histéresis,
READY distinto de RUNNING, suspensión/revalidación/caducidad, terminalidad, deduplicación
de motor, reloj hacia atrás, errores explícitos y reentrancia.
No cubierto aún: mundo real usando el árbitro, NBT nuevo y transacciones de escenas migradas.

## CP03a — captura conectada y evidencia regenerada

Código 9c40bbe045bf2515bf0ae8eb0f6e39a8664c630c. Tras el mantenimiento se recuperó
source exacto y se repitió la validación completa. Build: salida 0, BUILD SUCCESSFUL,
5m50s incluyendo preparación de un cache nuevo; todas las 34 tareas ejecutadas.
Normales: Core210, Biology203, Environment163, Psychology56, Shores1105: **1737 aprobados,
0 fallos**. Las 22+14 gráficas se omiten en test normal por sus tareas EGL separadas;
no se reejecutaron en este cambio sin render. Sus 36 aprobados previos mantienen su revisión histórica.

DecisionCaptureIntegrationTest añade 7 regresiones de la entrada real IntentRegistry:
33 propuestas con una lectura explícita por escalar/hábitat/tiempo/capacidades;
misma instancia de LearningFrame para sample y tres consultas SOCIAL; reloj único;
muestra inmutable y nueva por ciclo; umbral exacto .2 de agua e interrupción intacta;
hábitat desconocido no hostil; pausa sin sample; NBT del AdaptiveExperience existente.
No añade otra memoria ni cambia Version=1 de DecisionPipeline.

Los cinco manifiestos llevan 9c40bbe. Core/Environment/Psychology/Shores cambian solo
el manifiesto frente a CP02b; Biology cambia la captura y los metadatos anidados.
Los 6383 archivos assets/data permanecen idénticos. Ningún JAR contiene QA o HostAgent.

Focalizados a 20 TPS: 15 nombres seleccionados, 16 ejecuciones por nombre compartido entre
fixtures, **15 aprobados y 1 fallido**. El fallo realhabitatandwireforfaunacnidariansandgull
repite el motivo de baseline: Real new fauna habitat DEEP_HAGFISH. Gradle salida 1.

Ronda completa nueva: **617 ejecutados, 580 aprobados, 37 fallos requeridos**, salida 1;
100 TPS, aislamiento y mundo QA desechable. Duración del servidor de tests 3.531 min;
no es benchmark. Esta vez sí hay 617 AUDIT_CASE_RESULT individuales conservados.
CURRENT_GAME_TEST_FAILURES.csv y CURRENT_GAME_TEST_SUMMARY.json mantienen la ronda nueva
sin sobreescribir el baseline. El mismo total no implica que todos los fallos sean los mismos.

Tres nombres fallan aquí y no en el baseline b37b75e: actualsafegroomispaidboundedandthreatinterruptible
(ya histórico), clamremainsfullyburiedthroughfilteringrestandpause y
paidspongepropagulereplaceshostvoxelspreservingidentity (dos nombres nuevos en las listas).
Otros tres nombres del baseline no fallan en esta ronda; no se cierran sus incidencias.

Control aislado a los mismos 100 TPS, mismos tres tests y ninguna aserción modificada:
9c40bbe pasa 3/3; código previo 02642f3 pasa 2/3 y falla grooming con su motivo conocido.
Los dos nombres nuevos pasan aislados con ambas revisiones. Quedan ABIERTOS como fallos
variables de suite completa; no se da por demostrada ausencia de regresión ni causa nueva.
CURRENT_CASE_CONTROLS.json conserva los dos controles y sus revisiones.

## CP03b candidato: primeras comprobaciones

Código de producción 127b3febf19ef1cda52e45847670c2a4ac1ec492. Cinco módulos compilan;
1758 normales acumulados, 21 nuevos en Biology. Core210 reutilizado; las otras 1548 normales
se ejecutaron. No se reejecuta EGL. Evidencia de build inicial:
Taremon_Tribrain_CP03b_Build_Evidence.zip, libfile_df6daa5fa2308191a6b944b4e59dd714,
33172740 bytes, SHA256 03c9c8afea004ff546f25baffd23751b54e8465a77eb073c84c78af70b50fb6d.

Primera ronda focalizada a 20 TPS: 22 ejecuciones, 19 aprobadas y 3 fallidas. Las cuatro
regresiones nuevas pasan: matriz de 33 cuerpos reales con NBT/ciclo único; escena de conchas
que suspende la tarea y conserva una transferencia; urgencia respiratoria que libera ambos
actores; alimentación real de esponja bloqueada durante suspensión y reanudada tras validar.
DEEP_HAGFISH conserva el fallo previo. Otras dos fallan porque sus fixtures invocaban varios
periodos de producción con dt=20 sin avanzar el reloj del organismo: el segundo periodo
se rechazaba correctamente como repetición del mismo ciclo.

Se conservó esa ronda antes de corregir preparación. ExecutionFixture.advance usa el
SimulationTime real del cuerpo y avanza la duración de cada periodo manual. Se aplica a
las dos llamadas de alimentación/esqueleto de Reef327GameTests y al bucle de recuperación
de anémona de ReportedMotionRegressionGameTests. No cambia ninguna aserción, timeout,
tolerancia, recurso ni fórmula de producción. Repetición actual: ambos casos pasan (2/2).
Control con código CP03a y esos mismos fixtures corregidos está en ejecución.

Refinamiento CP03b: la primera ronda completa con código 150666e ejecutó 621 casos:
580 aprobados/41 fallidos. Se conserva íntegra antes del refinamiento. Otras dos preparaciones
manuales imponían reloj incorrecto: missingMotorWaypoint restauraba 200/400 como tiempo
absoluto, pudiendo retroceder desde el reloj real inicial; livingShellReproduction entregaba
muchos dt=20 con reloj congelado. Ahora avanzan relativamente el SimulationTime real, sin
alterar sus comprobaciones de fallo de ruta, conversión, recursos u offspring.

Control CP03a con fixtures corregidos: 2/2 dieta/recuperación y 6/6 casos de nombres que
variaron (crayfish, fish investigation, deep hagfish, legacy sinking, living shell reproduction,
missing motor waypoint) pasan. No se atribuyen causas de los otros casos por un pase aislado.
La protección nueva de resultado antiguo/identidad nueva pasa en Biology: 225 casos, 22 nuevos.
Se repite el build/escenarios sobre la revisión final, sin ocultar la primera ronda de 41 fallos.

## CP03b final — evidencia de ejecución conectada

Código 67727b60d8cf910710dd477af9f34fa3005bba73. Build de cinco módulos: salida 0,
BUILD SUCCESSFUL en 1m28s; 12 tareas ejecutadas/22 up-to-date. **1759 normales aprobados,
0 fallos**: Biology225, Environment163, Psychology56 y Shores1105 ejecutados (1549),
Core210 reutilizado sin cambios de producción. Son **22 unitarios nuevos** respecto a CP03a.
Los 36 gráficos conservan su evidencia histórica y no se reejecutan por este cambio sin render.

Última ronda focalizada: **21/22 aprobados** a 20 TPS; solo falla el hábitat DEEP_HAGFISH
previamente registrado. Las cuatro pruebas nuevas pasan; la matriz recorre 33 tipos de cuerpo
reales y el ciclo ejecutado no se repite al recargar su NBT. Son pruebas de un contexto por
tipo, no cobertura exhaustiva de cada edad/acción. Los otros tres prueban contacto/transferencia
de concha, urgencia respiratoria de ambos roles y alimentación física de esponja suspendida.

Ronda completa final: **621 ejecutados, 584 aprobados/37 fallos requeridos**, salida 1;
100 TPS, mundo QA desechable y aislamiento; 3.889 min del servidor de tests (no benchmark).
Se conservan los 621 resultados individuales, logs, CSV y resúmenes. Los cuatro nuevos pasan.
La primera ronda de 150666e (580/621, 41 fallos) también se conserva, sin sobrescribirla.

Control completo nuevo con código CP03a 9c40bbe y las mismas correcciones de reloj de fixtures:
**579/617 aprobados, 38 fallos**, salida 1, 100 TPS y aislamiento; 4.762 min. La diferencia
617/621 incluye cuatro casos nuevos y no equivale a un conteo de bugs corregidos.
32 nombres fallidos son comunes. Tres nombres fallan solo en la ronda actual frente a ese
control: capturesmovingshelledpreywithouthovering (ya registrado antes),
builtmantisrefugestilloffersdefensewithoutaclutch y
largerdeephagfishapproachesandeatsrealcorpsethroughordinaryticks. Cuatro nombres del control
no fallan aquí; no se cierran sus incidencias. Ver EXECUTION_FULL_COMPARISON.json.

Los seis casos que cambiaron en la primera ronda pasan aislados con ambas revisiones (6/6 y6/6).
Los dos casos de mantis/hagfish también pasan en controles adicionales con código actual y
CP03a (2/2 y2/2). Los fallos de suite completa quedan abiertos y sin atribución confirmada;
no se declara ausencia de regresión por esos pases aislados.

Se verificó que **148 aserciones y todas las anotaciones GameTest/timeouts son idénticas** en
los cuatro archivos de fixtures corregidos. Solo avanza el reloj real en periodos manuales o
se sustituye una restauración absoluta que podía retroceder por avance relativo equivalente.
No se baja ninguna expectativa de recursos, movimiento, identidad, estrés, crías o guardado.
Los cinco JAR llevan 67727b6, no contienen QA/HostAgent y conservan idénticos los 6383 archivos
assets/data. No hay nuevas medidas de CPU/FPS ni cambios de tasas, genomas o física.

## CP03c: repertorio defensivo verificado

Código f3354595f75e812773abe154645141a13cbece5c.1780 normales aprobados
(1570 ejecutados,210 reutilizados), cinco módulos y6383 recursos/data idénticos.
Focalizados5/6 a100TPS: los dos enterramientos defensivos y los tres casos CP03c
pasan. Sigue fallando la expectativa histórica EMERGE con comida local disponible.
No cambia ningún assert histórico. Última completa17ebd00:587/624,37 fallos,
con nombres distintos de CP03b. No atribuir el total completo a f335459.
El paquete nuevo no se pudo guardar por library_storage_limit_exceeded; source
y resultados se conservan en la rama. No se cierra CP03 ni migración global.

Controles físicos de la elección enterrada:2/2 con genética aleatoria(58fab902),
2/2 repetidos con genoma baseline(b027e7a). Consumo finito y pago de hambre/reserva
comprobados; salida física completa al faltar alimento local. Caso histórico sin
modificar sigue fallando en la ronda3 de58fab902. No se declara aprobado ni se
retoca la fisiología para cambiar ese resultado. Los33 registros reales usan árbitro;
CP03d(memoria), CP04(rutas restantes) y CP05(diag/rendimiento) siguen pendientes.

## Exact checkpoint 77083d2 — 28 October 2026

CI run 40780031679: normal job 123139071820 passes, 1,840 XML cases total, 1,804 executed passed, 36 graphics skipped; native graphics job 123140571907 executes all 36 successfully, no skips. Focused repair job 123139072378 executes 12 cases at requested/measured pacing of 20 TPS: 7 passed, 5 failed. Real-time control job 123139072210: 13/14 passed, thermal invalidation remains failed. Full integration job 123139072205 is running at this checkpoint. No global acceptance or performance claim.
