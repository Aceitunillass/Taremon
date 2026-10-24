# Correcciones de anatomía, materiales y contacto — prerelease 0.2.0

Los modelos conservan medidas nativas y UV 1:1. No se aplica un multiplicador global de tamaño a la fauna.

## Anatomía visible

El puente del bigote del forager fish conserva la longitud transversal anterior y tiene un píxel de grosor; las barbas colgantes conservan su longitud. Las aletas pectorales son láminas verticales orientadas hacia atrás, largas y estrechas. La cola conserva sus dos mitades de media luna animadas.

La gaviota usa un único volumen para cabeza y cuello, conectado al cuerpo mediante su articulación inferior. Se conserva el cuerpo estrecho, las alas conectadas y la anatomía propia de la cría. Las patas son planas, con una silueta de pie palmeado; se recuperan las paletas anteriores del pico anaranjado y las patas marrón grisáceas. La cola plana termina en puntas separadas.

Oyster y urchin usan ahora modelos compatibles con el atlas que selecciona su renderer. Los modelos históricos, que aún tenían coordenadas fraccionarias y un tamaño de atlas distinto, causaban la invisibilidad. Se conservan sus tiempos de animación propios y se eliminan los escalados de contracción. El razor descansa sobre un pie plano, sin pedestal alto. Los tentáculos faciales de los bivalvos salen por debajo de la fila de ojos.

Los lóbulos cefálicos de la raya se forman con láminas plegadas hacia dentro y conectadas a la cabeza, siguiendo la forma de una manta ([referencia de NOAA](https://www.fisheries.noaa.gov/species/giant-manta-ray)). Los pequeños espiráculos descansan sobre la superficie. Se conservan los ojos laterales discretos y la topología simple del cuerpo.

## Materiales y párpados

El pepino abisal dibuja primero todos los órganos opacos y después la piel translúcida. El renderer finaliza explícitamente el buffer opaco antes de la piel: cambiar de material por hueso no garantizaba ese orden. No se ha retirado el detalle de sus órganos.

El mismo orden protege los ojos del shore crab ghost frente al material translúcido del cuerpo. Sus píxeles de ojo son opacos y conservan el color propio. Los nuevos ojos tienen texturas de párpado del color de la piel; REST, SLEEP y DREAM seleccionan la textura cerrada.

Cada módulo del reef echinoderm conserva su última pose visible completa cuando se pausa el juego o la simulación. La restauración ocurre después del procesador de animaciones, incluso si este omite una actualización; los módulos no comparten entre sí una pose pausada.

## Contactos físicos

Los cadáveres y esqueletos siguen siendo entidades. Los cadáveres usan contacto y empuje suave de entidad, sin aportar una superficie sólida de bloque. Los esqueletos permiten el paso de animales y jugadores; su separación local entre restos evita acumularlos en la misma posición, respetando los bloques del mundo.

La ballena y las shrimps móviles no se convierten en obstáculos sólidos. La envolvente de la ballena sigue el cuerpo, cabeza y cola real, eliminando espacio vacío detrás de la cola y excluyendo aletas. Su longitud física adulta/juvenil es de 6.25/3.125 bloques; la geometría visual conserva siete/3.75 bloques de longitud total.

El giro visual de ballena y raya usa el mismo rumbo que sus puntos físicos de apoyo. Esto incluye hosts recién creados con la simulación pausada. Las colonias conservan sus sockets y los cangrejos que ya viajaban sobre una ballena actualizan la altura de apoyo a su superficie actual.

Se conservan las reacciones al daño sin esperar al muestreo ambiental, las defensas propias de los organismos fijados, la deriva por corrientes durante descanso/sueño y los costes graduales de sequedad al salir del agua. No se cambia el balance de materia ni la descomposición.

Los trece generadores se reconstruyen desde entradas de referencia usadas y reproducibles. La validación y sus límites se detallan en `docs/validation.md`.

## Juveniles, shell crash and attached organisms

The uploaded `crash-2026-10-17_23.29.52-client.txt` identifies a `ConcurrentModificationException` in `ShellEntity.total()`: integrated server and render thread populated the same static `HashMap`. Shell totals, construction cycles, fit profiles, juvenile limits, legacy ratios and shared geometry/support caches now use concurrent maps. Tests reproduce the old interleaving deterministically, then exercise simultaneous cold lookups of urchin, murex and six other shells. Observer-only actions also tolerate an absent Anchor.

Hosted sponges were all hidden as shell-boring tissue. Skin-hosted sponges now have an explicit synchronized visibility state; shell tissue remains represented on its real shell. Attached cnidarians use the host transform once, rather than applying their own entity rotation again. Algae use the same interpolated host yaw. The shore crab egg can place a rider on a free whale dorsal contact, reusing ordinary boarding/release behavior.

Gull flat legs now receive opaque native texels: their old source UV rectangles were entirely transparent. The head/bill assembly moves backward one native pixel. Common bivalve feet fit within shell width, cirri have separated roots, and razor face/body share a skin palette with two horizontal open-eye texels per side and closed skin lids. All deep cucumber oral tentacles remain; their planes sit in front of the mouth instead of on it.

The manta's eye and wing positions are unchanged. Its skin uses slate/charcoal countershading with a pale ventral surface; closed lids match the new dorsal palette. No geometry scaling is applied.

The adult urchin test is hollow, one native voxel thick, with flat spines: 360 construction fragments instead of 2016. A geometry-derived legacy index map transfers previous holes and living sponge tissue during NBT load. Oyster valves share a connected rear hinge, with native shaded interior texels; pearl fragments remain separate from construction totals.

Prawn/crayfish juveniles share the Chonky juvenile foundation with morph-specific eyes, palettes and flat krill-like swimmerets. The creative tab contains 33 small juvenile eggs; these are ordinary Items with explicit newborn factories, so they never replace adult spawn egg mappings. They initialize real lifecycle state and register planulae/propagules with their Anchor. The preview shows newborn resources with individual camera zoom, not equal world size. Cnidarians begin as their existing planula stages and sponge as its propagule.

The juvenile Chonky now uses the supplied 2.13.19 reference: exact open skin, 4-pixel body, planar one-pixel eyes and zero-thickness tail. Prawn/crayfish derive that approved juvenile rather than the later reconstructed Chonky. Shared pivots keep the old silhouette connected during head movement. Build 0.2.0-20261018-SURFACES appears once in the startup log and in the Shores JAR manifest. Delivery ZIPs and the included Shores JAR have distinct names.


## Ajustes solicitados: SURFACES

Manta: 26 atlas pastel diferenciados, boca oscura y cinco pares de branquias ventrales dibujados a resolución nativa. Conserva la geometría de ojos y alas. Gaviota: conjunto cabeza/pico un píxel más atrás. Bivalvos: pie plano sin unión gruesa, dentro de la base de la concha y sin heredar el descenso de la retracción. Ostra: contorno de la valva superior alineado con la inferior; cierre por defecto fuera de estados explícitos de alimentación/apertura.

La cabeza de ballena bebé mantiene el ancho del cuerpo y una unión continua, con mandíbula sin solapamiento coplanar; puntos de boca, espiráculo y hitbox corresponden a esa geometría. Mantis bebé: ojos separados por dos píxeles, unidos a sus pedúnculos. Razor limpet: paleta de tejido blando de clam desplazada suavemente hacia beige, conservando variación por cara, sombras y luces.

Reef juvenil: cuerpo de 2×2×3 píxeles, seis tentáculos planos y material opalescente translúcido, sin tinte rojo ni modulación del simbionte adulto. Nada por rutas de agua, consume zooplancton real y deriva al descansar. Solo puede fijarse cuando ha completado su desarrollo juvenil; la maduración conserva la comprobación de asentamiento. El cadáver juvenil se genera desde esta anatomía, con sus propios daños. Una prueba de servidor verifica desplazamiento, consumo, rechazo de fijación prematura y guardado.


## NATURAL: referencias y últimos ajustes

Mantas: dorsos grises, azul grisáceo y carbón, con hombros claros y vientres blancos de manchas individuales. Se conserva la boca y los cinco pares de branquias. El ojo sigue siendo negro, pequeño y lateral; la piel local es gris plateada para mantener contraste, con párpado en esa misma paleta. Referencias: https://www.mantatrust.org/mobula-birostris y https://www.floridamuseum.ufl.edu/discover-fish/species-profiles/manta-ray/ . Es una adaptación de legibilidad al estilo Minecraft, no un cambio anatómico del ojo.

El reef juvenil tiene seis apéndices laterales planos, tres por lado, con golpe de remo bilateral; no hay corona central. La cubierta opalescente translúcida envuelve un órgano digestivo inspirado en la sea butterfly y dos lóbulos claros. Se dibujan los órganos opacos antes de la piel para evitar pérdidas de píxeles al mover la cámara. Cuerpo nativo de cuatro píxeles, sin escala global. La alimentación, deriva, natación y maduración pagadas se conservan.

El conjunto del pico adulto de gaviota (incluido el pivote mandibular) sube exactamente dos píxeles; su bebé se conserva. Los 33 iconos baby son círculos de siete píxeles, como huevas, y toman las paletas de sus huevos adultos cuando existe una textura propia. Conservan sombreado, brillo y moteado; no cambia la identidad de los ítems ni el estado neonatal que crean.
