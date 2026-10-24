# Auditoría técnica — Taremon Shores 0.8.0-pre.1

**Aceptación bloqueada:** la revisión final compila y supera 1,693 comprobaciones JUnit, pero la ejecución de 607 GameTests previa a A19 termina con 121 fallos (486 pasan). Se entrega avance compilado, no una auditoría cerrada.

Estado de validación y cifras finales: consultar TEST_RESULTS.md y PERFORMANCE.md de esta misma entrega. Esta es una prerelease; no se promete ausencia absoluta de defectos ni una tasa de FPS en hardware no utilizado.

## Fuente, alcance y método

Se partió exclusivamente del SOURCE SNAIL_LAYERS_ALGAE2 adjunto, verificado por SHA-256. Se congeló una copia base y se creó la rama `release/0.8.0-pre1`. La compilación y pruebas base se ejecutaron antes de evaluar los cambios; se conservaron logs incluso de los intentos fallidos. Un primer build falló al descargar dos dependencias JUnit (HTTP 403); la repetición con las mismas versiones resolvió las descargas y compiló sin tocar producción ni debilitar pruebas.

Inventario inicial: 645 archivos Java de producción, 373 Java de pruebas unitarias y 99 Java de GameTest, distribuidos en cinco módulos. El informe de inventario incluye rutas, hashes, imports, líneas e indicadores de ciclo de vida/concurrencia/recursos. Es un inventario y un cribado automatizado, **no una afirmación de lectura manual de todas sus líneas**.

La revisión detallada se concentró en los contratos y consumidores de render, recursos, descarga, sincronización, cachés, selección de objetivos y persistencia, extendiéndose a los cinco módulos. Las pruebas ejecutadas proporcionan cobertura adicional; no equivalen a recorrer exhaustivamente todos los ecosistemas posibles ni a observar un año de «El Kariba».

## Dependencias y propiedad del estado

| Módulo | Responsabilidad y dependencias | Propiedad / revisión |
|---|---|---|
| Core | Geometría 3D, tiempo, identidad, Utility API, índices, protocolo de inspección y overlays | Cálculo genérico; estado de servidor por consumidor y presentación por cliente. `architectureCheck` comprueba la dirección de imports. |
| Environment | Core; terreno, fuentes, clima, hidrología, cielo, oleaje y GPU | Mundo/Anchor en servidor; mallas y colas GPU en render; descargas e invalidaciones explícitas. |
| Biology | Core y Environment; genoma 17, metabolismo, memoria, locomoción y reproducción | Estado individual/poblacional en simulación; diccionario de genomas local al guardado. Sin cambios de reglas en esta entrega. |
| Psychology | Biology; aprendizaje, recuerdos, contactos y afinidades | Addon opcional; memoria acotada por organismo. Compilado y probado; no se reescribió un sistema sin defecto demostrado. |
| Taremon Shores | Consume los anteriores y GeckoLib 4.8.4 | Organismos, interacción, presentación, guía, inspector y persistencia del ecosistema. |

En los caminos examinados, los payloads se aplican mediante el trabajo encolado del cliente/servidor correspondiente. Las colas de Environment distinguen reset lógico y retirada GPU; no se mezclaron para evitar reentradas durante iteración de superficies. Las poses GeckoLib siguen siendo individuales aunque se reutilicen definiciones/recursos. No se añadió acceso a Level, poses mutables ni OpenGL desde trabajadores.

## Hallazgos corregidos

P0 = crash nativo/corrupción; P1 = bloqueo funcional grave; P2 = defecto funcional/rendimiento acotado; P3 = mantenimiento/contrato de pruebas.

| ID | Nivel | Evidencia y causa | Intervención / prueba |
|---|---|---|---|
| A01 | P1 | Una recarga borraba máscaras incrementales oceánicas mientras el servidor podía seguir considerándolas enviadas. | Retirar solo buffers en recarga; prueba con objetos OpenGL reales conserva máscara y elimina buffer. |
| A02 | P2 | La base estática de deltas podía sobrevivir a sesión/dimensión/Anchor y omitir un primer estado completo. | Invalidación por eventos de jugador, retirada de Anchor y descarga. Cuatro regresiones de alcance/idempotencia. |
| A03 | P2 | `residentCells.keySet().retainAll(selected)` hacía búsquedas lineales por celda. | Reusar el mismo HashSet de selección ya necesario. Benchmark aislado, entradas idénticas y pruebas GPU de atributos/píxeles. |
| A04 | P1 | Un callback de liberación fallido impedía ejecutar los posteriores de su cola. | Completar la cola y propagar el error original con suprimidos. Regresión de orden, fallo y recuperación. |
| A05 | P1 | `shutdown()` reentrante mientras `draining` podía girar sin poder vaciar la cola. | Rechazo explícito de cierre desde un callback. La regresión conserva ejecución de las retiradas restantes. |
| A06 | P2 | `GL_WAIT_FAILED` se trataba como timeout normal y podía ocultar un error del driver. | Poll compartido no bloqueante con diagnóstico de fallo. Regresión EGL inyecta deliberadamente una fence retirada. |
| A07 | P1 | Vectores JSON no finitos podían introducir NaN en geometría/profundidad. | Validación de tres coordenadas finitas; casos ausente, truncado y NaN. Profundidades válidas conservadas exactamente. |
| A08 | P1 | El renderer de conchas podía abortar con un recurso/pack incompleto. | Error con ruta, caché vacía y recuperación en recarga; no se elimina geometría válida. |
| A09 | P2 | El manifiesto de cadáveres se publicaba antes de terminar de parsearse; tras fallar, otra llamada veía éxito parcial. | Mapa local y publicación inmutable solo al completar; prueba de dos fallos consecutivos y recuperación. |
| A10 | P1 | Un carácter más ancho que toda la columna podía repetir un salto de línea sin consumir texto. | Avance por punto de código Unicode y exclusión de tokens vacíos. Tests de columna 0/1/7 y carácter suplementario. |
| A11 | P1 | El barrido respiratorio distribuía 512 candidatos entre alturas y columnas; desde profundidad no alcanzaba pronto la salida vertical existente. | Completar columna antes de expandir lateralmente, manteniendo dominio y presupuesto. GameTest profundo dentro de cubo 75³. |
| A12 | P1 | La búsqueda de aire rechazaba visitas exitosas y no distinguía ese dato del bloqueo de ruta. | Consultar `routes.blocked`, no `routes.recent`. Regresión reutiliza aire seguro y excluye fallos. |
| A13 | P1 | Una nueva percepción cambiaba de salida aunque la anterior siguiese útil, dificultando completar el ascenso. | Retener salida con revalidación de agua, exposición y colisiones; seguir altura real de marea. GameTests de ascenso, tormenta y recarga. |
| A15 | P2 | La selección predeterminada de namespaces excluía pruebas que permanecían compiladas en el source. | El modo sin filtro ejecuta todas; catálogo ampliado a holders y namespaces explícitas. Se conserva la selección inicial en los resultados. |
| A14 | P3 | Un GameTest usaba caja física donde el renderer ya añadía margen de presentación. | API `renderBounds()` conserva exactamente ese margen; test utiliza el contrato de render. No aumenta la dureza física. |

Los A11–A13 son correcciones de ejecución de IA. Su resultado intencionado es que una ballena complete la respiración que antes podía bloquearse. No se califican como optimizaciones con trayectorias idénticas. No cambian consumo, capacidad de aire, metabolismo, velocidad, tamaño, genética ni recompensa.

## Crash adicional descubierto al ampliar la cobertura

**A16 — P0: centinelas negativos se interpretaban como celdas válidas.** `CellKey3D` utiliza 63 bits y todas sus claves válidas son no negativas. `AnchorGeometry.index(-1)` ignoraba el bit superior y devolvía el índice de las coordenadas (-1,-1,-1). `SpatialEcosystem.request` lo aceptaba mediante `grid.containsCell`, pero `BiologyStore.cell` lo rechazaba. La percepción de un mejillón fuera del Anchor alcanzó esa discrepancia y abortó el servidor durante la batería ampliada. La traza y crash report se conservan.

Se rechazan las claves negativas en la entrada de `AnchorGeometry.index`, antes de decodificarlas. No se suprime la excepción en BiologyStore ni se crea biomasa en una celda incorrecta. Dos regresiones JUnit comprueban centinelas y todas las claves de todas las geometrías soportadas; una regresión GameTest comprueba que la percepción espacial inválida no escanea ni crea estado. Las pruebas nuevas reproducen el defecto contra la producción original. La repetición completa detectó una interacción con la recuperación histórica de stocks: el loader validaba un alias negativo antes de convertirlo a su clave canónica. Se hizo explícita esa conversión únicamente al leer las filas antiguas de `Cells`, conservando su recuperación exactamente una vez. El test previo `ghostCellStocksAreRecoveredExactlyOnce` permanece intacto y se añadió cobertura con coordenadas firmadas, tres geometrías, fitoplancton, detritus y doble recarga; no cambia el formato guardado. La primera versión del test suponía erróneamente que `cellAt` devolvía -1 fuera del volumen; se corrigió la fixture para exigir su contrato real de excepción y se repitió la comprobación. Ambos intentos quedan registrados.

**A17 — P3: scope de arranque modular incorrecto en la suite conjunta.** La prueba Core esperaba por defecto solo Core, mientras el runner de Shores carga las cinco librerías. El runner declara ahora el conjunto de módulos realmente solicitado, incluyendo Psychology solo cuando está habilitado. Se conserva la misma aserción que rechaza módulos no solicitados.

**A18 — P2: resolución prematura del JAR de recursos para tests.** Al reconstruir las herramientas con caché vacía, Gradle evaluaba `cached.isFile()` antes de que NeoForm descargase el cliente. La propiedad quedaba ausente aunque el fichero ya existiera al ejecutar los tests; el test del reloj fallaba con NPE. El fallback se resuelve ahora en `doFirst`, después de sus dependencias, y proporciona un diagnóstico explícito si aún falta el fichero. `-PclientResources` sigue teniendo prioridad. No se modifica el test del reloj ni sus verificaciones de assets vanilla.

## A19 — P0: ciclo de inicialización de Genome17

La repetición del cliente frío encontró un crash al precargar la guía: `GuideCatalog.title` accede primero a `Genome17.Locus`. Sus constantes llamaban al método estático `names` de la clase externa. Eso inicializaba `Genome17.SCHEMA`, que a su vez solicitaba `Locus.values()` antes de que el enum hubiese publicado `$VALUES`. El resultado era `ExceptionInInitializerError` por NPE. Los arranques anteriores habían cargado primero la clase externa y no activaban ese orden.

Se trasladó el mismo helper privado al propio enum, eliminando ese ciclo. No se cambiaron constantes, orden de loci, categorías, mutación, alelos, esquema, valores ni serialización. Biology pasa a 2.3.11 por esta corrección técnica. Dos regresiones usan classloaders aislados para probar ambos órdenes fríos y verificar igualdad de schema, valores y NBT. El mismo test se ejecutó contra el JAR Biology 2.3.10 recibido y reprodujo el fallo en el orden enum primero; la evidencia se conserva. No se altera el test para evitar esa comprobación.

La ejecución completa de 607 GameTests precede a A19; los resultados posteriores a esta corrección se enumeran separadamente. No se atribuye retroactivamente esa ejecución a otra revisión.

## P0 recibidos: verificación, no duplicación

El camino de fallo descrito corresponde al InputStream nulo de `getResourceAsStream` al solicitar una geometría inexistente. La traza histórica facilitada no incluye el argumento `kind`, por lo que no permite identificar con certeza una única ruta de aquel crash. El código y sus regresiones muestran el riesgo de solicitar el prefijo `baby_` para morphs sin concha; la ruta construida es `/assets/taremon_shores/shell_growth/<kind>.json` y el diagnóstico actual la imprime completa. El source recibido ya comprobaba nulo, diagnosticaba la ruta, conservaba un resultado vacío inmutable y evitaba solicitar `baby_` a esos morphs. Se verificaron todos los recursos dinámicos de conchas adultas/crías y su enterramiento; se amplió la defensa frente a contenido malformado.

El crash OpenGL original procedía de liberar sync/buffers desde Server thread durante unload. El source recibido ya transfería propiedad a una cola ejecutada con hilo/contexto gráfico válidos, retiraba identificadores lógicos de forma idempotente y tenía hooks de Minecraft/Window antes de destruir el contexto. Se verificaron cierres desde worker/servidor, falta temporal de contexto, doble cierre, buffers persistentes, fences, nubes y separación entre colas. No se sustituyó esto por capturar e ignorar una excepción.

## Auditoría transversal y límites de intervención

| Área | Revisión / evidencia | Resultado y límite |
|---|---|---|
| Macroalgas | BiologyRenderer/GeometryCache/Lighting/Client, AlgalGeometry, páginas, reservas e invalidación; comparativas nativas. | Reuso estático y culling ya existían. Se corrigió el coste cuadrático restante; no se reducen frondas o densidad. |
| Transparencia y GeckoLib | TranslucentCreaturePass, CreatureRenderer, materiales juveniles, Shell/Cnidarian/Reef/Carcass y callbacks. | Se conserva preparación opaca antes de piel y shell, orden de grupos, outlines y límites de batch. Sin agrupaciones especulativas. |
| Recursos | JSON, referencias dinámicas, texturas/UV, huesos/padres/cubos, shaders y empaquetado. | Comparación byte a byte de assets. El análisis estructural no demuestra ausencia de toda intersección animada. |
| Adherencias y restos | AttachedColonyRenderIndex, ModularBody, SkinColonies y CarcassEntity; tests de transporte, contactos y persistencia. | Índice incremental ya presente. No se congeló la separación de esqueletos ni se desactivaron contactos sin una invalidación equivalente demostrada. |
| Plancton/genética | PlanktonColony, BiomassInspection, tablas/registro de genomas, Genome17/GeneticProfile, IDs, inspección y NBT. | Caché de IDs y diccionario ya presentes. No se agregaron cohortes ni se alteró el consumo de RNG. |
| Ambiente/Anchor | Geometría, topología, eventos, sampling, estado estructural, fuentes, superficies, presión y transporte. | Celdas 3³ y reglas preservadas. No se aplicó un nuevo solver ni se repartieron mutaciones del mundo a workers. |
| IA/ecología | UtilityEngine, NormalizedUtility, presupuestos, progreso/memoria de rutas, necesidades, reproducción y ejecutores. | Corrección focal de respiración; cobertura viva por los distintos gremios en GameTest. No es una calibración anual de toda la cadena trófica. |
| Inspector/guía | Cachés, request scheduling, overlays, rich text, tooltip chain, identidad/observaciones y precarga. | Corrección de texto estrecho; apertura real del Inspector y pruebas de protocolo/guía. No se rediseñó la interfaz. |
| Memoria/cachés | Propiedad, limpieza de mundo, mapas acotados, diccionarios y salida GPU; JFR de benchmarks. | Medidas reproducibles en este entorno. No se afirma una cifra de VRAM o memoria total del portátil. |
| Build/dependencias | Cinco módulos, rangos, registros, arquitectura, fixtures y separación gameTest/producción. | Sin bibliotecas nuevas; GeckoLib externo; misma revisión declarada en todos los binarios. |

## Migraciones justificadas de pruebas

La primera ejecución real de la selección histórica (246 pruebas) detectó fallos que no aparecían en JUnit. La copia base también falló: los logs anteriores se conservan. No se eliminó ni deshabilitó ningún test. Se descubrió además que la lista histórica no seleccionaba todas las namespaces: el build de esta prerelease usa por defecto selección exhaustiva, y se registran por separado las ejecuciones de la selección histórica y de la ampliada.

- Tres pruebas seguían invocando por reflexión `separation(int)` o `physicalSupport(int)`, aunque las firmas actuales son `double`. Se actualizaron firma y argumento; se mantuvieron las aserciones de contacto, deriva y coste.
- La prueba de inflow cambiaba `handling` para simular cierre, pero la apertura actual depende de `age - actionSince`. Se controló ese reloj real y se mantuvieron transferencia y conservación de masa.
- La prueba de colonia confundía alcance visual con dureza del cuerpo blando. Se hizo explícito el alcance de presentación ya usado por el renderer.
- El test de frondas conservaba una prohibición antigua de asentarse sobre algas. El código actual permite desplazar frondas flexibles y reserva espacio visual; la prueba conserva el bloqueo por cuerpo de coral y ahora llega a ejecutarlo.
- El test de cardumen exigía que subiese el bienestar neto pese a otros costes. Se compara con un clon fisiológico no añadido al mundo, sin compañía, con copia de recursos/genoma/estado: comprueba el beneficio causal, además de las aserciones anteriores de percepción y ruta.
- El test profundo situaba al animal bajo la altura mínima del mundo y fuera del Anchor legacy. Se situó una arena 75³ a altura válida; no se relajó la exigencia de encontrar una superficie a más de 32 bloques.

El benchmark de biología también pasó de UUID aleatorios a UUID de fixture fijos, añadiendo SHA-256 del NBT final. La misma fixture se usa con producción base intacta y producción nueva; no se modifican sus aserciones para ocultar diferencias.

Se conservaron los fallos previos y las repeticiones focalizadas para distinguir reparación del harness de corrección de producción. Las migraciones no añaden un método obsoleto a producción ni alteran reglas para satisfacerlo.

## Compatibilidad e invariantes

No se añadieron campos NBT, cambios de schema, renombrados de mod/entity IDs ni conversión de datos biológicos. Las correcciones de destino respiratorio usan estado transitorio que ya existía. Se mantienen tablas genéticas, huevos, larvas, reservas, IDs y relaciones de hospedaje. Las pruebas de NBT/UUID/biomasa y GameTests de entidades/Anchors forman parte de la validación ejecutada.

El comparador `invariants.py` y la auditoría de recursos registran cada diferencia con la entrada. Solo cambian cuatro descriptores de versión en recursos de producción; todos los assets artísticos y los archivos de balance se conservan. La actualización del contrato de hashes se limita a esos cuatro descriptores, sin refrescar texturas o geometrías para esconder un fallo.

No se accedió al mundo original «El Kariba». La compatibilidad de ese ejemplar concreto y sus plugins adicionales queda pendiente de una copia disponible en el equipo objetivo; no se infiere de una arena nueva.

## Optimización aplazada con motivo

- No deduplicar por contenido las 731 agrupaciones de recursos idénticos: rutas diferentes pueden recibir overrides independientes y tener semántica distinta.
- No compartir poses mutables de GeckoLib entre individuos ni eliminar la fase opaca de crías transparentes.
- No eliminar más `endBatch` ni reordenar materiales transparentes sin prueba visual equivalente.
- No reducir escaneos de separación de esqueletos mediante un «ya está quieto» sin invalidación de nuevos vecinos/colisiones.
- No compactar más las cohortes ni cambiar IDs/orden de iteración/RNG sin demostrar idéntica herencia y observación.
- No paralelizar Level, poses o GL: no hay un beneficio medido que justifique una nueva arquitectura asíncrona en esta intervención.

Estos puntos permanecen visibles; no se presentan como optimizaciones implementadas ni como defectos confirmados.
