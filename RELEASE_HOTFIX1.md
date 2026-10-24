# Taremon Shores 0.7.9 — Hotfix 1

Versión instalable: **0.7.9-hotfix.1**. Identificador de build: **0.7.9-HOTFIX1-20261020**. Incluye AnchorLib Biology 2.3.6. Minecraft 1.21.1, NeoForge 21.1.249 y Java 21.

## Resultado

Se corrigen bloqueos compartidos de salida del refugio y errores de territorialidad, además de incorporar las correcciones de alimentación y asfixia verificadas durante la revisión de El Kariba(6). No se declara resuelto todo caso de inanición, desecación, ruta bloqueada o desequilibrio ecológico.

### Shrimp y gasterópodos

- Las transiciones físicas de enterrarse, retraerse, salir y esconderse en una concha avanzan aunque el objetivo anterior de Utility AI ya haya terminado. Antes, sus temporizadores estaban dentro del motor del objetivo: la protección que impide repetir una acción terminada podía congelar EMERGING y bloquear la propulsión indefinidamente. Se conserva esa protección; se separa el temporizador físico. Una regresión falló antes del arreglo y ahora comprueba chonky, mantis, prawn, crayfish, murex y sea snail.
- La exhibición territorial terminada progresa hacia el encuentro en lugar de iniciar otra exhibición una y otra vez. Esto evita gastar energía reiteradamente sin resolver la disputa.
- La publicación del territorio y la detección de intrusos consultan el mismo centro. Se conserva la prioridad existente de lugar familiar, recurso y hogar.
- La generación de nuevas disputas territoriales se desactiva con hambre aguda o peligro recordado. Se conserva la elección compartida de objetivos; no se obliga a todos a huir o buscar comida constantemente.
- La derrota retira la reclamación local durante el periodo de recuperación y utiliza la memoria y locomoción existentes para alejarse del rival. Ya no excluye al perdedor del Anchor ni lo obliga a cruzar su frontera. Al acabar el periodo local actualiza el hogar. Los saves antiguos dejan de aplicar la exclusión global, conservando pertenencia al ecosistema, necesidades y genoma.
- Prawn y crayfish mantienen su definición previa: este hotfix no les asigna la territorialidad de chonky y mantis.
- La asfixia de shrimp utiliza la anatomía física alargada, no una sección cuadrada basada en las dimensiones registradas. Se verificó que una pared adyacente no cause falsa asfixia y que la obstrucción real siga dañando. La comprobación anatómica se comparte con los hagfish, conservando su excepción de sustrato excavable.

### Correcciones anteriores de este mismo trabajo incluidas

- La ballena conserva la salida lateral elegida para respirar; el agua de su columna actual ya no reemplaza esa salida.
- El filtrado identifica la celda de la boca; la alimentación de una presa individual identifica la presa, en lugar de la celda central del cuerpo.
- La apertura física de boca sigue el tiempo del organismo, independientemente del contador de manipulación por lotes. La aproximación de lunge consulta esa fase y no desaparece automáticamente con intervalos de 60 unidades a 3×.
- Se corrige la falsa asfixia de los hagfish con su cuerpo estrecho, conservando la obstrucción real.
- La mezcla genética del plancton evita clones repetidos del array de loci y termina comparaciones que no pueden ganar. La inicialización es diferida para evitar ciclos estáticos. Una comparación diferencial de 4000 migraciones y divisiones produce el mismo NBT completo que el algoritmo anterior. No se afirma una mejora global cuantificada de FPS.

## Validación

**18 GameTests: 18 pasan, cero fallos.** Ejecutados con la versión final 0.7.9-hotfix.1 y Biology 2.3.6. Incluyen transición con objetivo terminado en seis morphs, territorio, continuidad hacia el encuentro, retirada local, hambre y peligro, migración de exclusiones antiguas, asfixia real/falsa en cuatro shrimp y dos hagfish, salida lateral de ballena y consumo real de cadáveres, zooides y medusas a velocidades 1× y 3×.

**149 pruebas unitarias dirigidas: cero errores, fallos u omitidos** (137 en Biology y 12 en Shores). Cubren cerebro, ejecución de objetivos, prioridades vitales, genética de poblaciones, retracción, reposo y territorios. Esta cifra corresponde a esta ejecución; no se presenta la batería histórica de 1595 como repetida ahora.

Se comprobó la identidad binaria de todos los recursos visuales existentes frente al SOURCE 0.7.9 entregado. Sólo cambian los metadatos de versión de dos módulos entre los recursos principales. No hay cambios de geometría, UV, texturas, escalas, sprites ni clips de animación; la fase incorrecta de apertura de boca sí se corrige en código.

El paquete contiene seis JARs: Shores, Core, Environment, Biology, Psychology y GeckoLib. Las clases de GameTest no están en el JAR instalable. Los hashes se encuentran en SHA256SUMS.txt.

## Estado de la observación anual y límites

La prueba anual queda cerrada por instrucción del usuario, sin volver a lanzarla. El último muestreo de la continuación llegó al día 8 del calendario Anchor; hubo interrupciones sin cierre normal ni nuevo informe de crash. No se completaron los 360 días y no se suman intervalos repetidos tras recuperar un guardado. Los registros se mantienen en el espacio de trabajo y se conserva el punto de control anterior.

En la muestra anterior a estas últimas correcciones seguían apareciendo inanición, desecación y asfixia. Corregir una causa reproducida no demuestra que desaparezcan todas sus posibles causas. Los seis bebés de ballena hambrientos venían guardados sin madre; las adultas sí consumieron alimento. No se inventaron madres ni se añadió comida gratis. Los hagfish ya aceptaban zooides: se verificó su ingestión, no se duplicó la dieta.

Las pruebas son dirigidas y de servidor. No equivalen a una observación anual ni a una validación visual interactiva o benchmark de FPS. No se han introducido cuotas, eliminación por sobrepoblación ni buffs de supervivencia para forzar equilibrio.

## Instalación y source

Cierra Minecraft y sustituye el paquete de seis JARs anterior por los seis archivos de mods/. No mezcles el JAR Shores anterior con HOTFIX_1 ni conserves las dos versiones de Biology. Cliente y servidor deben utilizar el mismo conjunto. No hace falta rellenar ni regenerar el mundo.

El SOURCE es completo, no un parche. Incluye las regresiones y evidencias en docs/validation/0.7.9-hotfix.1. Para repetir los GameTests: Gradle con -PwithPsychology -PgameTests -PgameTestNamespaces=taremon_mobility_recovery_qa,taremon_save6_qa y la tarea :taremon-shores:runGameTestServer. Las rutas y ajustes específicos del host de validación no son necesarios para compilar en otro equipo.
