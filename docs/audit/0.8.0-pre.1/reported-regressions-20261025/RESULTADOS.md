# Taremon Shores 0.8.0-pre.1 — REPORTS1

Código: `04a66034306a59b3192f2db7c97fe86e31be07d7`.
Base: `5092a7630a2a233297594bd3adc5d2b666dd4da4`.
Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21 · Gradle 8.12.

Este checkpoint corrige causas verificadas de varios reportes. No cierra toda la auditoría ni certifica que hayan desaparecido todos los tirones, congelamientos o fallecimientos.

## Correcciones de producción

| Reporte | Causa encontrada y cambio |
|---|---|
| Cabeza del baby sea snail invisible al retraerse | `BabyPose` ocultaba expresamente cabeza, ojos y sus descendientes al aplicar las poses de refugio a todos los gasterópodos. El baby sea snail conserva ahora esa anatomía visible bajo su concha transparente. El cierre del ojo sigue usando la textura de párpado. Los refugios opacos de los demás morphs conservan su comportamiento. |
| Anémonas que saltan a una concha | El requisito de contacto de `CnidarianShellGrowth.first` solo se aplicaba a las plánulas. Un pólipo móvil podía adherirse inmediatamente a una concha distante. Ahora los organismos móviles deben llegar a 0,2 bloques del punto real. La aproximación usa además la transformación mundial del socket, incluida la rotación de la concha. No se cambia el seguimiento de colonias ya adheridas. |
| Propágulos de alga que se agotan antes de establecerse | El establecimiento reutilizaba los filtros ambientales del adulto, restricciones de material de soporte y un vencimiento fijo. Se separa la posibilidad física de adherirse de la preferencia ecológica: en una celda acuática válida, las preferencias ordenan destinos, pero no impiden la adhesión. Se aceptan los materiales de soporte físicos ya detectados por el sistema y se mantiene la necesidad de una parcela libre y una ruta sin colisión. Los propágulos de macroalga dejan de expirar por el temporizador genérico. El ciclo coralino mantiene su duración existente. |
| Búsqueda repetida de los mismos soportes | Los ocho soportes examinados por celda rotan entre búsquedas para no ignorar permanentemente los restantes. Se conserva el presupuesto de dos propágulos por tick y siete celdas por búsqueda. |
| UV y coste del propágulo de alga | Cada cara de un voxel de 1/16 de bloque muestrea ahora un texel, en vez de toda la textura de 16×16. Se conservan los catorce voxeles y se omiten sus caras interiores opacas: 42 quads frente a 84. El propágulo de coral no se modifica. |
| Alimentación insuficiente del reef echinoderm | La captura acumulaba 40 ticks, pero calculaba la cantidad ingerida usando solo el último delta. Ahora usa el intervalo acumulado completo y conserva el límite de captura y el alimento finito. En el control, cuatro pasos de 10 ticks ingerían 0,02, frente a 0,08 en un paso de 40; corregido, ambas particiones ingieren 0,08. |

Los cambios de adhesión y vencimiento son cambios de comportamiento solicitados; no se presentan como optimizaciones equivalentes. La supervivencia y el crecimiento del alga adulta siguen dependiendo de su entorno. No se crean reservas ni biomasa gratis: el establecimiento conserva la masa pagada del propágulo. Se mantiene la restricción ya existente de un propágulo pendiente por progenitor.

No se han editado imágenes, modelos, genética, formato de guardado ni dimensiones físicas. La visibilidad del baby y el mapeado UV sí cambian intencionadamente para corregir los defectos descritos. Los 6.237 assets de Shores comprobados coinciden byte a byte entre source y JAR.

## Pruebas ejecutadas

Compilación completa de los cinco módulos: **BUILD SUCCESSFUL**.

| Módulo | Pruebas normales ejecutadas | Gráficas EGL ejecutadas | Fallos |
|---|---:|---:|---:|
| AnchorLib | 210 | — | 0 |
| Biology | 162 | — | 0 |
| Environment | 163 | 22 | 0 |
| Psychology | 56 | — | 0 |
| Shores | 1.098 | 14 | 0 |
| Total | **1.689** | **36** | **0** |

Las 36 pruebas que aparecen omitidas en la tarea normal son exactamente los 36 identificadores ejecutados después con contexto EGL, en JVM separadas. No quedan omisiones gráficas sin ejecución equivalente.

**Seis GameTests de integración**, repetidos después de restaurar los fixes, todos superados en mundo QA desechable:

- Anémona móvil: concha lejana rechazada; contacto físico aceptado.
- Concha rotada: socket y seguimiento conservados tras guardar/cargar.
- Propágulo pagado: llega y se establece de noche, sin duplicar masa.
- Propágulo pagado antiguo y con idoneidad adulta nula: se establece y conserva masa.
- Reef: alimentación equivalente al dividir el mismo tiempo en distintos deltas.
- Forager fish: recibe un ataque real, selecciona huida y se desplaza en ocho actualizaciones reales de entidad.

**Controles negativos:** restaurando las seis clases de producción anteriores y recompilándolas, fallan los dos nuevos tests de pose/UV y los tres casos de contacto, propágulo antiguo y alimentación. Tras restaurar los fixes vuelven a pasar. El forager no tiene un fallo nuevo reproducido por esta prueba y no se cuenta como bug corregido.

Se conserva un test previo cuyo assert exigía ocultar los ojos al retraerse. Se cambia esa expectativa explícita, porque contradecía el comportamiento que el usuario solicita para la concha transparente; el resto de pruebas de aislamiento, alpha y estado compartido se conserva. No se han desactivado tests para conseguir el resultado.

Comandos reproducibles, con Gradle 8.12 y Java 21:

```bash
gradle -PwithPsychology -PreleaseRevision=04a66034306a59b3192f2db7c97fe86e31be07d7 build :taremon-shores:nativeGraphicsTest :anchorlib-environment:nativeGraphicsTest
gradle -PwithPsychology -PreleaseRevision=04a66034306a59b3192f2db7c97fe86e31be07d7 :taremon-shores:runGameTestServer -PgameTests -PgameTestCases=mobileanemonemustreachshellbeforeattachment,reeffilteringaccountsforthewholehandlinginterval,foragerfishactuallymovesafterattackinrunninganchor,anoldpaidalgalsporecanattachbeforeadulthabitatbecomessuitable,apaidpropaguleactuallyreachesandsettlesafreeplotatnight,shellsurfacetargetmatchesrotationandattachmentreload -PgameTestIsolated=true -PqaTickRate=20 -PgameTestDirectory=/ruta/a/QA_desechable
```

Aceptar la EULA en ese directorio QA antes de ejecutar el servidor. No apuntarlo a una partida de usuario.

## Pendientes y límites

- El congelamiento intermitente del forager no se reproduce en el caso ejecutado; un desplazamiento correcto en ese caso no demuestra la ausencia del fallo reportado.
- La alimentación del reef tiene una causa corregida, pero no se ha reproducido ni explicado de forma completa el fallecimiento inmediato posterior a partos. No se ha ejecutado un año ecológico en esta ronda.
- No se han medido FPS ni tiempos de frame en el equipo o partida del usuario. La reducción de quads no demuestra que el oleaje o los giros de cámara hayan dejado de provocar lag. WaveRenderer no se modifica en esta entrega.
- La permanencia de propágulos pendientes puede aumentar su retención en zonas sin soporte accesible. Sigue pendiente medir memoria/CPU en esa situación; no se añaden límites que destruyan organismos para ocultarlo. `SessileReproduction.free` conserva una búsqueda global de propágulos que merece perfilarse antes de sustituirla por un índice.
- La adhesión requiere agua y soporte físico cargado y libre; no crea un anclaje en el aire ni atraviesa bloques. No se ha validado un recorrido de establecimiento independiente para cada una de las seis caras en esta ronda.
- No se ha realizado una observación interactiva del cliente ni se ha probado la partida actual del usuario en esta ronda. La validación gráfica ejecutada es EGL y la conductual usa servidor QA.
- Los casos de integración pendientes de la auditoría anterior no se dan por cerrados por esta batería dirigida.
- **El Kariba no se ha abierto ni modificado.**

## Instalación y entrega

El ZIP incluye los cinco JAR, este informe, el parche, hashes SHA-256, XML de las pruebas, resúmenes JSON y logs finales y del control negativo. Sustituir los JAR anteriores correspondientes, conservando las dependencias externas instaladas. Los cinco manifiestos identifican el mismo commit de código indicado arriba; no mezclar entregas por tener el mismo número de versión.

El source completo de los cinco módulos se conserva en https://github.com/Aceitunillass/Taremon; el código de esta entrega es el commit indicado arriba. No se incluyen mundos QA ni cachés en el paquete.
