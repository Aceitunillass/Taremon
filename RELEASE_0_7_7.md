# Taremon Shores — prerelease 0.7.7, revisión R2

Build instalable: `0.7.7-20261020-SURFACE-R2`. Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21 · GeckoLib 4.8.4. Esta revisión sustituye el paquete 0.7.7 anterior y conserva sus correcciones. No es una 0.7.8.

## Qué se ha corregido

| Problema | Causa comprobada y corrección |
| --- | --- |
| Conchas suspendidas | La caja registrada era de 1,6 × 1,4 bloques, considerablemente mayor que algunas conchas visibles. El soporte físico se obtiene ahora de los fragmentos sólidos construidos, su fenotipo, crecimiento, daños y orientación. Una almeja completa mide aproximadamente 10 × 6 × 12 píxeles de bloque. Se ignoran perlas y detalles planos al calcular el volumen de soporte. Sigue siendo una envolvente AABB, no una colisión exacta con cada triángulo. |
| Propietario de concha ausente | Un UUID sin entidad cargada podía impedir ejecutar la caída. Se conserva la identidad del propietario para una posible recarga, pero su ausencia ya no suspende la física. No se computa abandono/desaparición mientras ese vínculo está pendiente. |
| Animales con concha que dejan de impulsarse | La locomoción acuática podía conservar suspensión o reducir demasiado el hundimiento sin una acción activa. Hay un camino pasivo común para cualquier organismo de ArticulatedBody que transporte una concha: gravedad, colisiones y corriente. Respeta pausa, apoyos, enterramiento sostenido, fijación válida y transporte por otro animal. Descansar no anula la corriente. |
| Coste de transportar la concha | Se añade, a petición del usuario, un 10 % sobre el coste de locomoción para una concha completa. La proporción construida y conservada reduce ese suplemento. El redondeo se distribuye en el tiempo para evitar cobrar un punto entero adicional en cada operación. Caer o derivar pasivamente no cuenta como propulsión pagada. Los multiplicadores de esfuerzo y corriente existentes permanecen. |
| Almejas, mejillones y otros bivalvos atravesando sus conchas | Sus perfiles anteriores colocaban tejido dentro del suelo calcáreo; además, el balanceo del cuerpo no movía la concha. Se corrigen posiciones nativas por cavidad y se comparte el balanceo rígido. Las traslaciones de tejido se limitan al espacio disponible. No se escalan cubos ni texeles. La regresión geométrica comprueba almeja, mejillón, ostra, erizo y razor limpet con sus cuatro variantes de concha. |
| Z fighting en contactos entre tejido y concha | La parte volumétrica del cuerpo usa culling de caras traseras; el pie, cirros y órganos planos conservan material visible por ambas caras. La selección ocurre por hueso en una sola travesía del modelo, sin dibujarlo entero dos veces. No se convierte un plano en una lámina con grosor. |
| Retracción que no ocultaba el cuerpo en cliente | El renderer consultaba `shellId`, que no es el dato sincronizado del cliente. Ahora utiliza `completeShellVisual`, ya sincronizado. |
| Algas translúcidas | La opacidad del tejido disminuía con la biomasa. Se elimina esa reducción: los texeles de hoja son opacos y los huecos siguen siendo transparentes. El crecimiento mantiene la distribución de parcelas existente. No se repintan las algas ni se altera su supervivencia. |
| Barnacles y cirros poco legibles | Se separan las orientaciones de las láminas. Las placas operculares de las crías estaban exactamente sobre superficies del cuerpo: se aplica una separación de 1/32 de píxel de modelo, sin modificar sus dimensiones. La retracción oculta cirros en vez de dejar diminutas superficies superpuestas. Los cirros adicionales de las variantes heredadas reciben animación dependiente del reloj del Anchor. |
| Pólipos sobre conchas | La secuencia de emergencia producía dos parejas de cirros coplanares. Se corrigen sus planos en el punto anatómico de unión. El tejido opaco utiliza material cutout y conserva profundidad; las formas intencionalmente opalescentes mantienen su material propio. |
| Plánulas | Sus láminas incluían UV distintos en dos caras opuestas y coincidentes. Se conserva el arte de ambos lados y se dibuja solo la cara orientada hacia la cámara mediante culling. El mismo criterio se aplica a su cadáver. |

El resto de correcciones de la primera 0.7.7 permanece: interpolación común para entidades que no son LivingEntity, física a velocidad fraccionaria de conchas/cadáveres/nidos, oclusión de fragmentos transformados, material de piel translúcida y caché de conexiones de colonias. La documentación y evidencias de aquella entrega permanecen en `docs/validation/0.7.7/` como registro histórico; los resultados de esta revisión están en `docs/validation/0.7.7-r2/`.

## Barnacles: fenotipos exclusivamente estéticos

Se reutilizan los 26 identificadores A–Z existentes. No se crean morphs, especies funcionales, nuevas preferencias, dietas ni reglas de reproducción.

| Fenotipos | Inspiración visual |
| --- | --- |
| A–E | Balanos clásicos, con cinco líneas de cirros: natural, roja, amarilla, rosa y morada. |
| F–J | Conos intermareales escalonados y placas claras, inspirados en Chthamalus. |
| K–O | Formas sobre pedúnculo, inspiradas en Pollicipes. |
| P–T | Coronas y costillas calcáreas, inspiradas en Coronula. |
| U–Z | Placas compactas sobre tallos finos, inspiradas en Lepas. |

Son apariencias de Taremon, no implementaciones de los ciclos de vida de esos géneros de la Tierra. Los nombres describen el aspecto observado. Las formas conservan píxeles nativos; se agrupan bloques contiguos en prismas para evitar un cubo de render independiente por cada voxel. No quedan caras internas completamente cubiertas dibujadas innecesariamente.

Cada variante tiene un retrato propio de **32 × 32**, rasterizado desde su modelo y UV reales, con el contorno del sistema de sprites existente. Se actualizan únicamente sus 26 posiciones en el atlas de fenotipos: las otras 998 posiciones del atlas conservan exactamente sus píxeles. Las variantes individuales aparecen en **Discoveries** conforme al sistema de observación existente; no se sustituyen retratos generales de otras criaturas. El retrato base del barnacle se actualiza para corresponder a su variante A.

Vista de conjunto: `Taremon_0.7.7_BARNACLES.png`.

## Revisión del vídeo y límites de la evidencia

Se ha recorrido la grabación completa de 196,77 segundos mediante **394 fotogramas a intervalos de medio segundo**, con ampliaciones de las escenas relevantes. Eso cubre todo el tiempo grabado, pero no equivale a inspeccionar individualmente los 5.903 fotogramas aproximados de una grabación a 30 FPS.

Los primeros planos de aproximadamente 0:55 y 1:04 muestran tejido por debajo de las valvas. También se ha revisado la concha de aproximadamente 3:03. En otras escenas hay un propietario visible junto a la concha; no se atribuyen indiscriminadamente todas las conchas suspendidas a un UUID huérfano. La caja excesiva y el camino de locomoción pasiva son causas independientes comprobadas en código y pruebas.

El z fighting de pólipos se ha reproducido en geometría animada, incluida la emergencia alrededor de 0,615 segundos de su clip. Las advertencias «Saving world» del vídeo no se eliminan ni se atribuyen automáticamente a render o IA.

No se ha reproducido una sesión interactiva completa con el save original. No se certifica que todo posible contacto de todos los animales con cada bloque esté resuelto ni se promete una cifra de FPS a partir de pruebas sin pantalla. La transparencia entre agua y varios objetos independientes sigue dependiendo de la ordenación de Minecraft; esta revisión no introduce transparencia independiente del orden.

## Validación de esta compilación

- **1.577 tests JUnit: 0 fallos, 0 errores y 0 omitidos.** Incluyen los checks nativos de materiales, transparencia, UV, encaje de las veinte combinaciones de bivalvo/concha, coste fraccionario de transporte y los 26 retratos.
- **5 GameTests requeridos: los cinco pasaron**, incluida caída en reposo de ocho morphs con concha, conchas con propietario ausente y conservación de identidad, además de pausa y velocidad fraccionaria.
- **738 muestras geométricas: 0 casos de solapamiento coplanar de igual orientación detectados** en el conjunto comprobado. Incluyen 87 modelos en pose neutra, 165 fases de pólipo adherido y 486 muestras de barnacle.
- `architectureCheck`, build completo con gráficos nativos y auditoría de recursos/archivos compilados: correctos. Las tareas de módulos sin cambios reutilizan resultados válidos y aparecen UP-TO-DATE.

Las pruebas nativas comprueban estado real OpenGL/EGL y geometría; no son imágenes generadas. Las pruebas de servidor utilizan entidades, fluidos y colisiones reales en un mundo desechable. La instrumentación QA existente acelera ese mundo a 1.000 ticks/s; las velocidades del Anchor se fijan explícitamente en las aserciones.

El servidor de GameTest volvió a detenerse en la descarga de chunks tras completar correctamente las cinco pruebas. Se interrumpió después con SIGINT, salida 130. Por ello se certifican las aserciones completadas, **no un cierre limpio de ese servidor QA**. El registro conserva esta limitación.

Las referencias visuales de prueba se actualizaron solamente para los 26 modelos de fenotipo de barnacle que el usuario pidió cambiar. Los demás modelos mantienen su contrato previo. La prueba del renderer de biomasas compara geometría y framebuffer contra una ruta sin caché que incorpora la política opaca intencional de las algas; no se exige conservar su antigua transparencia defectuosa.

No se han añadido bibliotecas de ejecución. El compilador C++ usado para rasterizar sprites es una herramienta fuera de línea y no se incluye como dependencia del mod. No se han introducido controles de población ni modificaciones de decisión de Utility AI.

## Instalación y reproducción

Cierra Minecraft y sustituye los seis JAR anteriores por los seis incluidos en `mods/`. No mezcles dos versiones del mismo mod. Cliente y servidor necesitan el mismo paquete. El identificador del log debe ser **`0.7.7-20261020-SURFACE-R2`**; permite distinguir esta entrega del primer paquete 0.7.7.

El SOURCE contiene todos los módulos, tests, herramientas y los resultados de validación. El build estándar es `./gradlew -PwithPsychology -PnativeGraphics build`; requiere Java 21. No contiene las herramientas especiales del contenedor ni su agente de compatibilidad.

Para repetir la comprobación de superficies: `OPENBLAS_NUM_THREADS=1 python tools/graphics/surface_r2_qa.py`. Para reconstruir las apariencias: `python tools/assets/barnacle_phenotypes.py`. Ejecuta primero `./gradlew :taremon-shores:test --tests '*GuideGeometryExportTest'` para exportar la geometría de guía necesaria. Los retratos se reconstruyen con `tools/graphics/barnacle_portraits.py`, apuntando `TAREMON_MINECRAFT_CLIENT_JAR` a los recursos vanilla 1.21.1. Las herramientas emplean los recursos reales del proyecto.

## Referencias de inspiración visual

- Marine Biological Association, MarLIN: [Lepas anatifera](https://www.marlin.ac.uk/species/detail/2058).
- Marine Biological Association, MarLIN: [Pollicipes pollicipes](https://www.marlin.ac.uk/species/detail/43).
- MarLIN BIOTIC: [Chthamalus montagui](https://biotic.marlin.ac.uk/data/species/4198) y [Chthamalus stellatus](https://biotic.marlin.ac.uk/data/species/4199).
- WoRMS: [Coronula diadema](https://www.marinespecies.org/aphia.php?id=106236&p=taxdetails).

Estas referencias orientan placas y siluetas. No convierten los nuevos aspectos cosméticos en reproducciones biológicas exactas de esas especies.
