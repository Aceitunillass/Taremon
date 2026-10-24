# Taremon Shores 0.7.9-hotfix.5

21 de octubre de 2026 · Build `0.7.9-HOTFIX5-20261021` · AnchorLib Biology `2.3.8`.

Continúa los reportes abiertos con correcciones localizadas de acceso al alimento, reservas, respiración y recuperación de rutas. Incluye íntegramente las correcciones de HOTFIX4. Esta entrega no declara resuelta toda la lista histórica ni demuestra el equilibrio anual del save.

## Diagnóstico y cambios

| Bloqueo comprobado | Corrección aplicada | Alcance |
| --- | --- | --- |
| La gaviota admitía presas vivas sólo si usaban el adaptador corporal articulado | Capacidad `TissueSource` para tejido finito. La percepción acepta cuerpos con alimentación compatible y capacidades acuáticas/terrestres, manteniendo tamaño, masa, visibilidad, profundidad y exclusión de aves. Las presas enterradas no se presentan como accesibles. | Amplía las oportunidades reales sin permitir comer cualquier entidad. |
| Aunque se ampliase la percepción, el ejecutor de caza seguía descartando los otros cuerpos | Picoteo por daño ordinario y el débito de tejido existente del receptor. La ingesta se abona a través del contrato `PhysicalPredator`; no se concede comida por intentar atacar. | Se comprueba con una pequeña cría de copépodo. Un pez que supera el tamaño permitido sigue siendo rechazado. |
| Rayas y otros depredadores trazaban una ruta hasta el centro de su presa; la evitación física la esquivaba antes de comer | `BodyContactApproach` calcula una posición de contacto entre las cajas reales, con un pequeño margen. Los ejecutores forrajeador y bentónico se acercan hasta el alcance de ingestión. | No se desactivan las colisiones ni se permite atravesar bloques. |
| La alternativa lateral del cuerpo metabólico cambiaba también el signo vertical según UUID | Se conserva la componente vertical del destino y sólo se elige el lado horizontal. | No cambia la velocidad base ni se fuerza salir del agua. |
| La búsqueda de aire de la ballena agotaba el presupuesto en las primeras columnas y reiniciaba siempre en ellas | Cursor incremental de 25 columnas locales, recorridas por altura, con máximo de 512 comprobaciones por solicitud. Sólo considera geometría cargada, superficie real, posiciones no fallidas y espacio para la caja corporal. | Una abertura lateral bajo techo deja de quedar permanentemente fuera de la búsqueda. No prueba que todas las muertes de ballenas estén resueltas. |
| El vuelo podía esquivar lateralmente un muro indefinidamente y seguir considerándolo progreso | El controlador mide reducción de distancia. Tras 200 unidades sin progreso informa bloqueo; el consumidor libera el objetivo tras ocho informes y conserva su memoria de rutas fallidas. | Es recuperación ante fallo, no un planificador completo de cuevas. Los blancos móviles mantienen su seguimiento. |
| Beber podía competir como una tarea ordinaria pese a deshidratación severa y agua ya localizada | `IMMEDIATE_HYDRATION` para una oportunidad de beber permitida, agua corporal ≤0,2, sin amenaza fuerte ni interrupción fisiológica. Comparte el nivel de nutrición inmediata; las interrupciones de seguridad y el tránsito de supervivencia conservan prioridad. | No crea agua, no autoriza agua salada ni suprime las comprobaciones físicas de acceso. |
| Los cuerpos bentónico, de cola y de arrecife todavía calculaban varias urgencias alimentarias sólo con hambre | La fábrica común de candidatos metabólicos incorpora `feedingNeed`, que ya considera reservas. Una comida no se declara completa con hambre baja mientras falte la reserva objetivo. | Se comprueba en cucumber normal/abisal, shore crab, seahorse y reef echinoderm. Se conservan sus dietas. |
| Un constructor que necesitaba varios fragmentos rechazaba el ciclo completo aunque pudiera pagar uno | Construye sólo el número entero de fragmentos financiados por minerales locales; devuelve lo que no se coloque. No acumula una deuda de trabajo impagado. | Prueba con murex. No equivale a corregir toda la trayectoria de crecimiento del sea snail. |
| Hagfish enterrado sólo trataba carroña como motivo alimentario urgente para emerger | Considera también la presa viva comestible ya conocida. Se explicita la capacidad de enterrarse existente. El hagfish normal tiene mayor preferencia de refugio sedimentario cuando está saciado; el abisal conserva el valor previo. | Sin percepción remota ni bonificación general de velocidad. |

## Economía, algas y conservación

Se mantienen los arreglos de HOTFIX4: saciedad coherente de bocados pagados, felicidad fraccionaria y recompensa al comer, reproducción que utiliza reservas disponibles, límites de demanda, coste vegetativo de Macroalgae, establecimiento en parcelas reales, potencial diurno, coexistencia espacial y recorte de frondas.

La reserva objetivo de forrajeo continúa en una unidad y su capacidad en cuatro. No se han aplicado multiplicadores globales de comida, reproducción, respiración, reciclaje o velocidad para ocultar bloqueos. La alimentación local probada conserva la suma de reservas y recursos. El reciclaje anterior ya contabiliza residuos y desbordamiento; no se aumenta indiscriminadamente su producción. Tampoco se eliminan organismos o biomasa por sobrepoblación.

No se modifica ningún PNG, geometría, animación, sprite ni shader respecto a HOTFIX4. No hay cambios de escala de modelos ni una reinterpretación estética de las capturas. Los cirros simbióticos ya disponen de tintado en su renderizador; falta aislar la combinación que el usuario ve blanca antes de atribuirle una corrección.

## Verificación

La evidencia reproducible está en `docs/validation/hotfix5/`:

- **222 pruebas JUnit: 138 de Biology y 84 de Shores; cero fallos, errores u omisiones.** Incluyen el controlador aéreo, contacto en 26 direcciones, economía y reproducción, cinco ciclos diurnos/nocturnos por morph de alga y regresiones de iluminación/shader mediante OpenGL real sobre EGL/llvmpipe.
- **74 GameTests requeridos aprobados en 16,97 segundos de ejecución de escenarios.** Incluyen colisión, supervivencia, movilidad, algas, simbiosis, alimentación y los siete escenarios nuevos. El servidor se atascó descargando chunks después de publicar todos los resultados; se interrumpió durante el cierre. No se presenta esa ejecución como cierre limpio.
- **33 GameTests específicos aprobados en una ejecución separada, con cierre limpio y `BUILD SUCCESSFUL`.** Comprueban alimentación/supervivencia existente y las nuevas regresiones. Sus 33 casos son un subconjunto del grupo anterior, no 33 escenarios únicos adicionales.
- Auditoría de recursos y archivos de producción: 6.392 recursos, 1.989 JSON y 635 referencias de modelos, texturas o sonidos. La auditoría final verifica los cinco JARs y la exclusión de contenido de test. El contrato cambia únicamente los dos metadatos de versión de Shores/Biology respecto a HOTFIX4.

Las pruebas específicas comprueban que la raya alcanza y consume tejido de una presa; que una gaviota obtiene nutrición real de un cuerpo metabólico pequeño; que la ballena localiza una salida lateral físicamente válida; que no se saltan las restricciones de beber; que cinco cuerpos con hambre baja pero reservas vacías buscan e ingieren recursos conservando masa; que el murex construye únicamente el fragmento pagado; y que un hagfish enterrado puede emerger por una presa conocida.

La prueba de alimentación de la gaviota utiliza una presa realmente menor que el límite de tamaño: no se rebajó ese límite para aprobarla. Una ingesta minúscula se verifica por pérdida de tejido y aumento de reservas, porque puede no completar un punto entero de hambre. La prueba de construcción usa murex porque el sea snail pide un solo fragmento por ciclo y no reproduce el bloqueo de lotes parciales.

Un escenario antiguo de simbiosis fijaba UUID de scheduling pero dejaba aleatorio el genoma que decide la conducta. Ahora usa `Genome17.baseline()` como fixture reproducible. No se fuerza la asociación en producción ni se deshabilita la prueba.

No se ha lanzado cliente interactivo ni repetido el año del save. Las pruebas del servidor usan arenas controladas, entidades reales y ejecutores de producción. No se publican FPS ni se afirma haber perfilado la subida desde el abismo. Los 14 fallos históricos del grupo ampliado de 126 recogidos en HOTFIX3 no se dan por corregidos por esta entrega.

Durante el cierre anterior se perdió el espacio temporal antes de persistir el paquete. Se recuperó HOTFIX4 verificando su SHA-256 (`0a730a5b9b0c9edf97023bf07a54cf18e7600f95f15c2878f82727106636b39e`), se reconstruyeron los cambios y se volvió a compilar y validar. Sólo se incluyen como evidencia final los resultados de esta reconstrucción.

## Migración e instalación

Minecraft **1.21.1**, NeoForge **21.1.249**, Java **21**. Sustituir conjuntamente los JARs existentes por el conjunto del INSTALL:

- Taremon Shores `0.7.9-hotfix.5`.
- AnchorLib Core `2.0.10`.
- AnchorLib Environment `2.0.10`.
- AnchorLib Biology `2.3.8`.
- AnchorLib Psychology `2.0.2`.
- GeckoLib NeoForge `4.8.4`.

No dejar dos versiones del mismo mod. Los identificadores de entidades, morphs y recursos se mantienen. Los cursores de búsqueda de respiración y de progreso aéreo son transitorios y se reconstruyen al cargar. No se necesita mundo nuevo; conservar una copia de la partida antes de actualizar.

## Pendientes que no se presentan como resueltos

- Sea snail: crecimiento sostenido hasta tamaño final, disponibilidad real de minerales y balance a largo plazo; bivalvos que no comienzan, no se entierran o no encuentran sustrato, y penetraciones en soportes/bordes concretos.
- Gaviotas: accesos específicos al agua/comida del save, navegación completa por cuevas y oscilaciones del oleaje.
- Ballenas: mortalidad simultánea, hipoxia/inanición y todos los recorridos de poca profundidad. La prueba lateral cubre una causa concreta.
- Shrimp: paradas intermitentes, madrigueras y puestas a 2–3 bloques, enterramiento/emergencia de crías y trayectorias abisales de prawn/crayfish.
- Gasterópodos ante desniveles de dos bloques; supervivencia de sea slug/cucumber/hagfish en todos los contextos; locomoción y gasto comparados del hagfish normal y abisal.
- Establecimiento de todos los propágulos y asociación de todos los simbiontes en el save; aspecto de barnacles y tintado de cirros en los fenotipos reportados.
- Pico de latencia al subir desde el abismo, que necesita perfilado de cliente.

La entrega corrige bloqueos con pruebas reproducibles; no certifica toda la simulación ni reemplaza la observación de los casos pendientes.
