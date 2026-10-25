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
