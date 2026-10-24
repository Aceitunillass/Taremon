# Taremon Shores — prerelease 0.7.8

Build: `0.7.8-20261020-SURFACE-AI` · Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21.

## Correcciones incluidas

### Gravedad, conchas y obstáculos

La caja global de un arrecife se utilizaba como si todo su interior fuese sólido. Además, tenía un margen de 0,12 bloques. Así podían sostenerse conchas en huecos entre ramas o sobre una superficie invisible. Se conservan las consultas espaciales locales de Minecraft, pero el contacto de organismos, conchas y restos con arrecifes se resuelve mediante sus piezas rígidas. Las rutas utilizan esas mismas piezas. La lista de piezas se conserva en caché mientras no cambien posición, orientación, soporte o estructura.

Las anémonas conservan su alcance visual y alimentario. Su cuerpo y corona determinan el volumen rígido; el barrido de los tentáculos deja de actuar como plataforma. La recuperación de cuerpos ya introducidos en obstáculos se aplica a organismos móviles apropiados, respetando enterramiento, pasajeros, pausa, chunks cargados y límites del Anchor.

Las conchas conservan su identidad y propietario. El reposo permite gravedad y corrientes. Caminar, nadar y demás esfuerzos explícitos mantienen la locomoción existente.

### IA y movimiento de crías

Las crías libres de reef echinoderm podían elegir mantenimiento o retracción de una colonia asentada. Además, el ejecutor específico borraba el destino incluso cuando la acción pertenecía al ejecutor común. Se corrigen ambas situaciones: las acciones requieren el estado biológico adecuado y las acciones comunes conservan su ruta.

La navegación acuática comprueba la necesidad de inmersión de la etapa actual, incluyendo larvas de gremios cuyos adultos viven fijados. Se añaden desvíos verticales locales y comprobados alrededor de organismos sólidos. Las tareas de transferencia a sustrato, carroña y otros destinos comunican un fallo de ruta al sistema compartido cuando no pueden iniciarse; dejan de presentar el traslado como una acción ejecutada correctamente.

La física de la fauna que usa el ejecutor metabólico integra el tiempo fraccionario del Anchor. La edad, el metabolismo y las decisiones mantienen sus relojes existentes. Esto evita alternar movimiento y espera a media velocidad sin aumentar artificialmente las velocidades biológicas.

### Transparencia y agua

El material anterior no escribía profundidad. Un animal opaco dibujado después, o una pasada posterior de agua, podía tapar una medusa, un sea slug u otra superficie translúcida aunque estuvieran delante.

Las superficies translúcidas de criaturas, crías, conchas juveniles, restos y simbiontes comparten una pasada diferida. Primero se dibujan superficies opacas y anatomía; después las superficies translúcidas, de lejos a cerca, con profundidad. Cada organismo se dibuja una vez. Los contornos luminosos se envían antes de la composición de contornos de Minecraft. Las colonias adheridas participan también en este orden. Las vistas fuera del render del mundo conservan su ejecución inmediata.

Se mantienen los colores y la transparencia intencional de los recursos. Se inventariaron 2.401 texturas de entidad, incluidas 898 con píxeles de alpha parcial, y se revisaron las rutas de material de los renderizadores. Este inventario no equivale a observar todas las combinaciones de criaturas y ángulos durante una partida.

### Barnacles y algas

Las placas operculares de los 26 fenotipos tienen un borde nativo visible de un píxel; las variantes de corona cubren su abertura correspondiente. Se mantienen los huesos y animaciones. Se regeneraron sus 26 sprites de Discoveries desde sus modelos; las otras 998 casillas del atlas de fenotipos permanecen idénticas.

El sway de las algas reduce suavemente su amplitud cerca del borde de su parcela para evitar penetrar lateralmente en bloques vecinos. El shader y su equivalente de CPU emplean la misma fórmula. Se conserva el render opaco con recorte y no se añaden consultas al mundo por frame.

### Mind

La pestaña vuelve a conectar necesidades, opciones, intención y acción mediante ramas desplegables. Cada opción puede mostrar prioridad, necesidad y efecto de la experiencia. La ejecución muestra atención y último resultado observado con frases legibles, incluidos fallos de ruta o interrupciones. Los enlaces informativos conservan sus áreas sobre el texto subrayado; los controles de desplegar son independientes. La altura y el desplazamiento se ajustan al contenido.

## Validación

- **1578 pruebas JUnit**, con cero fallos, errores u omisiones. Incluyen los tests gráficos nativos habilitados. Algunos módulos sin cambios reutilizan resultados válidos de Gradle.
- **8 GameTests requeridos: los ocho pasan.** Incluyen caída en reposo de ocho morphs con concha; conservación de identidad; pausa y tiempo fraccionario; caída por huecos del arrecife y apoyo sobre ramas reales; contacto con el cuerpo de anémonas; elegibilidad y conservación de rutas de crías libres.
- **738 muestras geométricas**, sin solapamientos coplanares de igual orientación detectados en el conjunto ensayado.
- Prueba EGL con el shader translúcido real: orden de envío invertido, agua posterior, anatomía opaca y detección del fallo anterior de escritura de profundidad.
- Auditoría de **6.392 recursos**, referencias de modelos/texturas/sonidos y cinco JAR productivos del proyecto; `architectureCheck` y build completo correctos.

El servidor de GameTests notificó el éxito de los ocho tests y quedó bloqueado al descargar chunks de sus arenas remotas durante el cierre; se interrumpió esa fase (salida 130). No se contabiliza como un cierre limpio. El replay independiente del save sí terminó con salida 0. Los primeros ensayos de contacto ayudaron a corregir las escenas de prueba: faltaba esperar a la disponibilidad de las entidades y sincronizar su indicador de pausa antes de llamar manualmente a la física.

### Save proporcionado

Se extrajo `El Kariba(4).rar` a una copia independiente. El original contenía 74 entidades guardadas. La ejecución final terminó correctamente después de la preparación normal del Anchor y **400 ticks activos**; observó 53 organismos y 27 registraron desplazamiento superior a 0,2 bloques. Los organismos sésiles o en reposo no tienen por qué desplazarse.

Las cuatro crías de reef echinoderm guardadas como libres acumularon aproximadamente 6,47, 4,10, 3,28 y 4,36 bloques de recorrido en la muestra registrada al tick 1.200, con acciones de huida o búsqueda de hábitat. La almeja inicialmente retraída cambió de posición y pasó a explorar. Otra almeja que figuraba buscando sustrato sin avanzar pasó a reposo/retracción: se verificó que la acción comunicaba correctamente la falta de ruta, no que todo destino del escenario sea alcanzable.

Los primeros ensayos terminaban antes de que acabase la preparación; se conservaron como diagnóstico y no se contabilizan como pruebas activas superadas. La ejecución completa permitió que el Anchor terminase su preparación sin eliminar organismos ni forzar su reloj productivo. El servidor de validación aceleró únicamente sus ticks de mundo para acortar la espera de la prueba.

Los registros y las observaciones resumidas están en `docs/validation/0.7.8/`. No se incluye el mundo privado en el source.

## Alcance y límites

Se probaron la simulación en servidor y escenas gráficas EGL con el shader real de Minecraft. La validación gráfica de este hotfix no incluye una sesión interactiva completa del cliente ni una medición de FPS en el ordenador del usuario. La ordenación por profundidad no resuelve matemáticamente todos los casos de volúmenes translúcidos entrecruzados. Tampoco se declara que una muestra de 400 ticks demuestre la ausencia de cualquier fallo futuro de IA.

No se añaden librerías de ejecución ni controles de población. Los cambios visuales se limitan a las correcciones descritas; no se rediseñan las especies ni sus fenotipos.

## Instalación y compilación

Sustituye los seis JAR del paquete anterior por los seis archivos de `mods/`, con Minecraft cerrado. Cliente y servidor deben utilizar el mismo paquete. No se necesita regenerar el mundo.

Versiones: AnchorLib 2.0.9, Environment 2.0.9, Biology 2.3.4, Psychology 2.0.2, Shores 0.7.8 y GeckoLib 4.8.4. El paquete incluye sumas SHA-256 y el source contiene los cambios y las pruebas.

Compilación estándar: `./gradlew -PwithPsychology build`. Las pruebas gráficas nativas requieren EGL/OpenGL y `-PnativeGraphics`. Las pruebas de juego y el replay del mundo son utilidades de validación separadas y quedan fuera de los JAR instalables.

Base técnica revisada: fuentes locales de Minecraft 1.21.1/NeoForge 21.1.249 (`EntityGetter.getEntityCollisions`, `Entity.collideBoundingBox`, `LevelRenderer.renderLevel`, `RenderLevelStageEvent`) y estados de render y shaders de esa misma versión. Se usa el código efectivo de las dependencias del proyecto para comprobar el orden de las pasadas.
