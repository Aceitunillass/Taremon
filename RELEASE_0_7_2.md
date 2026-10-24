# Taremon Shores — prerelease 0.7.2

Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21 · GeckoLib 4.8.4.
Build: **0.7.2-20261019-BIOLOGYGUIDE**.

## Inspector y wiki

- Los recuadros informativos se abren exclusivamente sobre el texto subrayado. Las filas, imágenes y huecos cercanos conservan su navegación por clic, sin activar ventanas por proximidad. También se aplica dentro de un recuadro fijado. Se conservan la fijación tras 2,5 segundos, los enlaces sucesivos y Escape.
- Anchura y altura se calculan con el texto y se limitan al espacio disponible. Los recuadros muestran una introducción; su título permite abrir el artículo completo.
- Información propia para los 40 morphs y sus etapas jóvenes: alimentación, hábitat, acciones características y curiosidades. Los límites ambientales proceden de los perfiles usados por la simulación. No existe un contador de descubrimiento de comportamientos, por lo que se muestra esa información directamente y no se inventan comportamientos pendientes.
- Formas de vida y capacidades enlazadas: marino, agua dulce, aéreo, terrestre, sésil, semisésil, colonial y colectivo. Se distingue la etapa dispersiva de la adulta cuando corresponde.
- Ulva representa el recurso compartido de macroalgas en las relaciones alimentarias. Fucus y Palmaria conservan sus fichas y perfiles propios.
- Genome muestra nombres de rasgos y ayuda anidada para los 17 loci: categorías, efecto de aumentar el valor y límites de interpretación. Se explica que Taremon es un mundo similar a la Tierra con su propia biología.
- Mind presenta intención, actividad, atención, necesidades y alternativas reales de la última decisión. Las explicaciones diferencian considerar una acción de completarla.
- History usa descripciones legibles. Iniciar una huida no se presenta como una fuga completada; fecundar una puesta no se presenta como un nacimiento. Se ocultan identificadores y detalles técnicos en la lectura normal.
- Biology elimina objetos internos, listas y telemetría del final de la ficha. Debug conserva la inspección técnica.
- Nombre visible **Sea Snail**; el identificador persistido permanece estable.

## Carga y tiempo

Las referencias del catálogo se preparan durante la inicialización, con hasta cuatro artículos por tick y un presupuesto blando de 1,5 ms. Se cargan los dos atlas estáticos y la barra muestra la preparación de la guía. El estado vivo de cada individuo sigue consultándose de forma acotada y actualizada; no se escanea toda la fauna para precargar fichas. La selección de un individuo anticipa las secciones disponibles de su ficha.

Las edades, fechas y duraciones visibles de Biology/History se expresan con el reloj del Anchor y su duración de día local. El calendario distingue una fecha absoluta de la edad de un organismo. Se verifican pausa, velocidad y distintas duraciones de día. Las medidas internas en unidades de simulación permanecen disponibles para depuración.

Se añaden páginas de ambientación enlazadas para Taremon, Local Sun, Tidal Moon y sus dos pequeños satélites. Los apodos «World’s Lantern», «Keeper of the Tides» y «Wandering Twins» pertenecen al folclore de Taremon; no modifican astronomía, mareas o mecánicas.

## Sprites

Se revisan únicamente siete retratos base: chonky shrimp, sea slug, seahorse, murex, manta adulta y cría, y mantis shrimp cría. Cambian encuadre, visibilidad de rasgos y pose de presentación del murex. Los otros 70 PNG base conservan exactamente sus bytes de 0.7.1. Continúan siendo sprites RGBA de 32×32, con contorno y distintivo de cría. Los modelos y las texturas de las criaturas dentro del mundo permanecen intactos.

Discoveries usa un segundo atlas de 1024×1024 con **688 entradas** para los fenotipos del catálogo. El resto de la interfaz continúa usando el sprite base. Los fenotipos no observados permanecen ocultos y leer una ficha no los descubre. Las entradas se generan con los recursos de producción; las variantes que no expresan una diferencia gráfica en el render actual pueden compartir apariencia. No se inventan recoloreados para aparentar diferencias inexistentes.

Se adjuntan pruebas de procedencia y herramientas de reproducción. La aceleración C++ del generador es exclusivamente una herramienta fuera del juego; no introduce una dependencia nativa en los JAR.

## Caballitos de mar

Se completa la separación de la guild Syngnathid respecto de Crab en compatibilidad, selección de crías y puesta. El macho utiliza una bolsa interna Syngnathid, con identidad de progenitores y recursos persistidos. La migración de una bolsa identificable conserva masa, identidad y nacimientos consumidos; no crea recursos ni elimina individuos. Las puestas antiguas sin progenitores identificables no se reinterpretan mediante conjeturas.

Dos GameTests con entidades reales verifican compatibilidad e incompatibilidad en ambas direcciones, generación de la bolsa paterna y conservación al guardar/cargar. Se ejecutan en un mundo de pruebas separado, sin iniciar el cliente gráfico ni modificar el save del jugador.

## Instalación

Sustituye los JAR anteriores de cada módulo por los del paquete; conserva una sola versión de cada mod. No es necesario crear un mundo nuevo.

| Módulo | Versión |
| --- | --- |
| AnchorLib Core | 2.0.6 |
| AnchorLib Biology | 2.3.2 |
| AnchorLib Environment | 2.0.8 |
| AnchorLib Psychology | 2.0.1 |
| Taremon Shores | 0.7.2 |
| GeckoLib | 4.8.4 |

## Reproducir

```sh
./gradlew -PwithPsychology assemble
./gradlew :anchorlib:test --tests '*GuideHoverTest*' --tests '*TooltipChainTest*' --tests '*PlayerObservationTextTest*' --tests '*SimulationCalendarDisplayTest*' --tests '*SimulationClockTest*'
./gradlew :taremon-shores:test --tests '*GuideCatalogTest*' --tests '*GuideSpriteContractTest*' --tests '*ReproductiveGuildTest*' --tests '*Hatching*' --tests '*MarineClockIntegrationTest*'
./gradlew -PgameTests -PwithPsychology -PgameTestNamespaces=taremon_guide072_qa -PgameTestDirectory=build/qa-072 :taremon-shores:runGameTestServer
python3 tools/validation/source_audit.py --archives
```

Para regenerar imágenes: Python, NumPy, Pillow, un compilador C++17 y el JAR de recursos de Minecraft en `TAREMON_MINECRAFT_CLIENT_JAR`. Ejecuta primero `GuideGeometryExportTest` para exportar las geometrías procedurales. Después ejecuta `tools/graphics/discovery_sprites.py base` y `tools/graphics/discovery_sprites.py variants`. No es necesario ejecutar `guide_sprites.py`: ese generador corresponde a la base histórica y sobrescribiría los encuadres de esta revisión.

La validación automatizada no sustituye una comprobación visual de la interfaz dentro del cliente. En esta revisión se inspeccionan las imágenes generadas y se comprueban los límites de interacción y los contratos de datos mediante pruebas; no se presenta como una sesión manual de juego.

## Resultado de validación

- **77 pruebas JUnit**, cero fallos, errores u omitidos: Core 44, Biology 11 y Shores 22.
- **2 GameTests requeridos**, ambos superados con entidades reales y guardado/carga.
- Comprobación de arquitectura de dependencias superada.
- **77 retratos base**, **37 proporciones de cría/adulto** verificadas y **688 posiciones** de fenotipo. Los 70 retratos no seleccionados conservan sus bytes de 0.7.1.
- **5365 recursos visuales fuera de los sprites de la guía**, idénticos a la entrega anterior.
- Contrato de recursos: **6012 recursos**, **1981 JSON** y **628 referencias** comprobadas.

Los resultados y pruebas de procedencia están en `docs/validation/0.7.2/`. Las mediciones históricas de otras versiones no se presentan como pruebas nuevas de esta entrega. No se han realizado benchmarks de FPS ni una sesión manual del cliente para esta revisión.
