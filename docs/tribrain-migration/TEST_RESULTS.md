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
