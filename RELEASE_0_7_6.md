# Taremon Shores — prerelease 0.7.6

BUILD_ID: `0.7.6-20261020-ALGAL-MOSAIC` · Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21

## Qué incluye

Se conservan Ulva, Fucus y Palmaria y se añaden **Codium, Dictyota, Corallina y Cladophora turf**. Cada morph dispone de 26 fenotipos: 182 combinaciones en total, 104 nuevas. Codium representa ramas verdes esponjosas; Dictyota, láminas pardas bifurcadas; Corallina, césped rosado articulado; Cladophora, una tapizante verde baja. Son organismos de Taremon inspirados en esos géneros, con tolerancias amplias de juego; los umbrales no son constantes letales medidas de especies terrestres concretas.

Hay siete objetos de introducción específicos, además del objeto genérico existente. La guía incluye los cuatro morphs, sus propágulos, biología y retratos de descubrimientos. Se mantienen intactos los 77 huecos de sprites y los 688 huecos de fenotipos anteriores; se añaden 8 retratos base y 104 de descubrimiento. Ningún modelo ni textura de fauna ha cambiado.

## Parcelas reales y distribución procedural

Cada cara de bloque tiene 16 parcelas de **¼ × ¼ de bloque**; cada lado contiene cuatro píxeles nativos. En una celda de tres bloques de lado hay hasta 144 parcelas en sus nueve caras superiores si todas ofrecen soporte. El crecimiento reclama parcelas adicionales y el asentamiento necesita espacio disponible. Las plantas altas y la tapizante comparten esa ocupación, con raíces distintas, sin dibujar varias capas completas en el mismo plano.

La asignación local conserva parcelas existentes, usa semillas estables, favorece continuidad y reparte el espacio adicional entre colonias. La máscara de ocupación se guarda y se envía al cliente; simulación y render consumen la misma distribución. No aparecen entidades por hoja ni por parcela. El presupuesto es de superficie, no un límite global de población.

La biomasa actual de un guardado sobreocupado nunca se borra. Si un guardado antiguo contiene más colonias que parcelas en una sola cara, sólo caben 16 parcelas visibles allí y se limita la expansión posterior; los organismos y su masa siguen existiendo. No se promete mostrar simultáneamente cientos de colonias sobre una única cara sin superposición.

Las texturas se **recortan por UV**, no se comprimen: un texel sigue midiendo 1/16 de bloque. Las láminas carecen de grosor y de duplicados coplanares invertidos. Las bases usan rectángulos de parcelas ocupadas y las frondas contiguas se fusionan: cobertura completa de un morph alto = **9 quads**; tapizante completa = **1 quad**. Una parcela aislada usa respectivamente 3 y 1. Una mezcla fragmentada necesita más geometría que una superficie continua, pero no rellenará parcelas libres para abaratar el dibujo.

## Diagnóstico de supervivencia

La reproducción controlada de la 0.7.5 **no confirmó que la oscuridad por sí sola matase un alga marina sana en una noche**: tras 2.800 ticks oscuros, Ulva, Fucus y Palmaria conservaron salud 1. El registro de esa prueba está en `docs/validation/0.7.6/night-baseline.xml`.

Sí se identificó un error de ejecución: el catálogo de lugares de asentamiento sólo incluía superficies junto al agua. Cuando bajaba la marea, se utilizaba la ausencia de ese lugar mojado como si la roca hubiera desaparecido. La colonia recibía entonces daño severo por pérdida de soporte. Además, una celda parcialmente mojada no garantizaba que la colonia concreta estuviese sumergida.

Ahora se comprueba por separado el **soporte físico** y el **contacto local con agua**. La retención de humedad protege una exposición temporal, se recupera al sumergirse y se agota en una sequía prolongada. Quitar la roca sigue quitando el soporte. La prueba nativa de Minecraft verificó retirada del agua, mantenimiento del agarre, retorno del agua y retirada real de la roca.

La energía de mantenimiento representa una fracción de reservas orgánicas **dentro de la biomasa existente**; no añade un segundo inventario de materia. La respiración consume reservas y oxígeno reales; las reservas bajas reducen, pero no eliminan, el mantenimiento. La fotosíntesis requiere luz, agua, nutrientes y espacio para incorporar masa. Temperatura, salinidad e hipoxia continúan siendo relevantes: esto no convierte cualquier lugar en un hábitat adecuado. Los valores de reserva, humedad y depresión metabólica son calibración de juego explícita.

Las pruebas incluyen cinco ciclos de día/noche con un límite de agua ventilada declarado, emersión temporal, rehidratación, sequía prolongada, pérdida de soporte, reservas finitas, conservación de materia, saturación de superficie y guardado antiguo. No se ha abierto un save personal actual; no se atribuye a este diagnóstico toda posible mortalidad en un mundo que no se ha medido.

## Caché y precarga

La geometría local se prepara en ticks de cliente, con un máximo de cuatro celdas por pasada y un presupuesto blando de 2 ms. Ese presupuesto es cooperativo: una celda individual y la preparación de obstáculos pueden excederlo; no se promete un límite de latencia estricto. Los cambios que no modifican parcelas, color visible, posición o material reutilizan la misma malla. Una prueba realizó 100 actualizaciones fraccionarias de biomasa con una sola generación inicial; ocupar otra parcela sí la invalidó.

El vaivén permanece en el shader y se actualiza cada frame. Las mallas residentes y sus VBO se reutilizan; la precarga de CPU no elimina el coste de la primera subida a GPU. Las recargas de recursos invalidan materiales correctamente. También se protege la reutilización frente a una malla sin índices de ordenación.

No se añaden bibliotecas de ejecución. Se conservan los sistemas existentes del oleaje y la IA de fauna.

## Validación y medidas

- **1552 pruebas JUnit**, cero fallos, cero errores y cero omitidas, incluidos los tests gráficos EGL activados.
- **2 GameTests nativos nuevos completados correctamente**: marea/agarre y siete morphs compartiendo cara con persistencia. El proceso de validación se interrumpió después de los resultados porque la descarga de chunks durante el apagado del servidor quedó atascada. No se presenta esa salida como un cierre limpio de Gradle.
- Auditoría de recursos y archivos compilados: cero errores; los recursos empaquetados corresponden al source. Se modifican ocho recursos existentes y se añaden 379; no se elimina ningún recurso anterior.
- Pruebas gráficas de secuencias animadas: comparación exacta de buffers/fotogramas con el renderer de referencia usando la misma geometría actual, incluidos cambios de luz, materiales y propágulos.

Microbenchmark del render real fuera de pantalla, medianas de 40 fotogramas medidos:

| Medida por fotograma | Referencia sin la reutilización actual | Render con caché |
| --- | ---: | ---: |
| CPU | 2.068 ms | 1.427 ms |
| Asignaciones | 1,812,648 bytes | 710,696 bytes |
| Vértices subidos | 112,320 bytes | 12,096 bytes |
| GPU | 0.059 ms | 0.053 ms |

Estas medidas del host EGL no equivalen a FPS de tu ordenador ni comparan dos fondos con distinta densidad visual. Las capturas entregadas son revisiones estáticas de las mallas de producción, sin fog de gameplay; no son capturas de un cliente de Minecraft. Los CSV, XML y generadores se incluyen para reproducir y revisar las medidas.

## Migración e instalación

Conserva una copia de tu mundo y sustituye los JAR anteriores por los del paquete `mods/`; no mantengas dos versiones de Shores a la vez. Core 2.0.8, Biology 2.3.3, Environment 2.0.9, Psychology 2.0.2 y GeckoLib 4.8.4 conservan sus versiones. Shores pasa a 0.7.6. Psychology sigue siendo opcional. Cliente y servidor deben usar la misma revisión porque el snapshot de colonias incorpora la máscara de parcelas y el registro de red cambia de versión.

Los tres morphs anteriores conservan sus índices; se añaden los cuatro nuevos al final. Los campos de humedad y parcelas tienen valores de migración compatibles. La distribución se canoniza al cargar/guardar para que un Anchor pausado también pueda mostrar las algas antiguas.

Compilación estándar con Java 21: `./gradlew -PwithPsychology build`. Validación de gráficos: `./gradlew -PwithPsychology -PnativeGraphics test`. GameTests nuevos: `./gradlew -PwithPsychology -PgameTests -PgameTestNamespaces=taremon_algae076_qa :taremon-shores:runGameTestServer`. Los adaptadores de infraestructura usados en este host no forman parte del mod ni del source entregado.

## Referencias

- Fort et al. (2019), *Plant Physiology* 180:109–123. Variación de crecimiento y consumo de reservas entre día y noche en Ulva: https://pubmed.ncbi.nlm.nih.gov/30755474/ · DOI: https://doi.org/10.1104/pp.18.01513
- Reservas de carbono y floridosido en Palmaria: https://pubmed.ncbi.nlm.nih.gov/27041040/
- MarLIN, Codium tomentosum: https://www.marlin.ac.uk/species/detail/1474
- MarLIN, Corallina officinalis: https://www.marlin.ac.uk/species/detail/1364
- MarLIN, hábitat de Dictyota: https://www.marlin.ac.uk/habitats/detail/2
- MarLIN, Cladophora rupestris, crecimiento en césped y convivencia con otras algas: https://www.marlin.ac.uk/species/detail/1471

La biología real orienta formas y procesos; no justifica prometer parámetros de especie que el juego no modele.
