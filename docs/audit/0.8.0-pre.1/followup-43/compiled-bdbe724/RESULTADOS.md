# Taremon 0.8.0-pre.1 — checkpoint compilado bdbe724

## Entrega

Cinco JAR compilados con Java 21.0.2, Gradle 8.12, Minecraft 1.21.1, NeoForge 21.1.249 y los cinco módulos, incluido Psychology. La revisión grabada en los manifiestos es `bdbe724b52439380564945fbd1411e6627a8f89a`. Los cambios posteriores del harness de cliente son exclusivamente QA y no están empaquetados en esos JAR.

No se certifica una versión libre de errores ni se dan por resueltos los 43 pendientes.

## Correcciones incluidas

- Pupilas juveniles del sea snail: el reposo ordinario mantiene su geometría y utiliza la textura de párpados existente. La retracción completa conserva la ocultación deliberada. Los PNG abiertos/cerrados tienen idéntica alfa y difieren en dos píxeles de color. No se editaron assets.
- Cortejo impagado: si el actor pierde reservas/readiness, el controlador cancela los enlaces recíprocos y las poses pendientes en vez de retornar con la pareja enlazada. No cancela gestaciones ya pagadas ni la pareja elegida frente a un pretendiente externo.
- Fixtures: transiciones físicas reales antes de medir descanso/enterramiento; pausa antes de editar terreno; caída fuera de Anchor en chunks que sí actualizan entidades; conversión de esponja separada de su reproducción pagada; poses de barnacle comprobadas según su contrato de clips.
- QA de cliente: daño con atacante jugador (el daño genérico no activaba la misma reacción), espera de preparación real del Anchor y captura posterior a la confirmación del golpe. Este refuerzo no modifica gameplay.

## Pruebas ejecutadas

- `build` y `architectureCheck`: correctos.
- JUnit y gráficos nativos: **1.694 comprobaciones ejecutadas, 0 fallos**. Incluyen 36 pruebas gráficas optativas en JVM separadas. Las 36 omisiones del modo normal tienen ejecución equivalente; no hay omisiones sin cubrir. Los XML se incluyen para cruzar identificadores.
- Primera pasada de build: detectó una expectativa antigua que exigía esconder las pupilas en descanso. Se actualizó esa expectativa al cambio visual solicitado y se mantuvieron las comprobaciones de inmovilidad, retracción completa, UV y alfa. La segunda pasada completa es la validación verde de esta entrega.
- Integración focalizada: 45 registros seleccionados (nombres compartidos entre clases y una nueva regresión). **42 terminados: 12 pasan y 30 fallan**. Se interrumpió el caso largo de 66 animales por su coste de CPU; ese caso y los dos siguientes quedan incompletos. Salida registrada: 130. No se presenta esa ejecución como verde ni como benchmark de rendimiento.
- Se mantiene el listado completo de los 30 fallos, sus mensajes y los resultados aprobados en JSON/CSV. Algunos son contratos/fixtures anteriores; otros requieren más investigación de comportamiento. Doce aprobados no equivalen a doce bugs de producción corregidos.
- Auditoría estática: 1.276 geometrías, 25.351 huesos y 33.244 cubos, sin hallazgos de los tipos comprobados (nombres duplicados, ciclos/padres ausentes, cubos idénticos en un mismo hueso, geometría inválida y UV fuera de atlas). No demuestra ausencia de intersecciones durante animaciones.
- Recursos: 1.989 JSON analizados, 635 referencias de modelos/texturas/sonidos resueltas, sin errores de contrato. Todos los blobs del source restaurado se cotejaron con GitHub antes de compilar; no se reconstruyeron texturas por aproximación.

## Límites

El parpadeo intermitente del cuerpo del baby sea snail y su aparente propagación entre individuos siguen abiertos. Las pruebas sintéticas de capas/poses no bastan para certificar su resolución. El seguimiento del cliente se registra por separado y no sustituye una reproducción en el equipo Windows/NVIDIA del usuario con su conjunto completo de mods.

El Kariba no se abrió ni modificó. Solo se usaron mundos QA desechables. No se añadieron límites de población, multiplicadores globales, cambios de genética, guardado, dimensiones de modelos ni constantes de física. No se atribuye una mejora de FPS a esta entrega.

## Cliente gráfico ejecutado

La ejecución final terminó con salida 0 y `PRE1_CLIENT_SUCCESS saved-disconnected`: apertura de mundo QA, Inspector, golpe real del jugador con simulación activa, recarga de recursos, cambio al Nether y vuelta, desconexión y cierre del cliente. Se conservan capturas antes/después del golpe y tras la recarga. Los cuatro bebés aparecen en las capturas posteriores; esto no certifica que el fallo intermitente del usuario esté solucionado. No se grabó ni revisó una secuencia completa de todos los frames.

Antes hubo intentos fallidos por el teclado virtual/display, pantalla inicial de accesibilidad y uso incorrecto del helper síncrono de preparación en el harness. No se atribuyen esos fallos a los JAR instalables; se conserva el log del helper como evidencia de la corrección QA. La ejecución final usa la preparación normal por ticks. También se observó un aviso OpenAL de buffers durante recarga, sin excepción terminal; queda sin diagnosticar en este entorno sin dispositivo de audio físico.

## Empaquetado verificado

Se compararon también los assets instalables del source con las entradas reales de los cinco JAR y se comprobó la integridad ZIP. El resultado detallado está en packaged-assets.json; no hubo assets ausentes o modificados. Ningún JAR incluye clases del source set GameTest.
