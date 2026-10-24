# Taremon Shores 0.7.9-hotfix.3 — alimentación, ejecución y biomasa

21 de octubre de 2026 · Build `0.7.9-HOTFIX3-20261021`.

Esta entrega continúa hotfix.2 y corrige **siete causas reproducidas**. No es una certificación de que todos los reportes del ecosistema estén resueltos. La investigación de la caída puntual a 8 FPS queda cerrada por indicación del usuario. La prueba anual no se ha reiniciado.

## Correcciones

| Causa | Corrección y alcance |
| --- | --- |
| Objetivo lejano sin punto de navegación se consideraba contacto | `AnimalBehavior` calcula la separación física de las cajas del objetivo cuando falta la ruta. El controlador común puede registrar un atasco y recuperarse, en lugar de permanecer en HANDLE indefinidamente. Probado en gaviota, chonky y hagfish. Conserva el tiempo de manejo legítimo cuando ya existe contacto. No es un nuevo algoritmo de búsqueda de rutas. |
| Aire exterior tratado como una celda sellada agotada | `AtmosphericOxygen` distingue una columna abierta al cielo mediante el heightmap cargado. Además termina la búsqueda vertical local antes de elegir la primera reserva finita. El aire bajo un techo sigue siendo finito y se descuenta realmente; un animal sumergido no respira esa atmósfera. No se garantiza que explique las muertes de todas las ballenas del save. |
| Comida de gaviota relegada por organismos no comestibles | Su sensor usa la misma atención focal/rotatoria existente, con saliencia de objetivo/amenaza, alimento y congéneres. Conserva visibilidad, tamaño de presa, acceso físico, límite de percepción y consulta local. Un escenario con cuarenta organismos no comestibles comprueba que encuentra comida real y consume tejido. |
| Bocados pequeños redondeados a cero | La gaviota acumula la fracción de nutrición entre bocados y la guarda/carga. Las rutas de consumo de coral/esponja y carroña de `ArticulatedBody` reutilizan su crédito nutricional existente. No se multiplica la comida ni se modifica su coste; se deja de perder la fracción por cada bocado. |
| Simbiontes sanos impedidos de asociarse | Se elimina la prohibición por tener poca hambre y suficiente luz/minerales. Un simbionte libre puede elegir un huésped compatible en contacto, incluso sano. La elección sigue siendo Utility y la vida libre continúa; no se teletransporta desde otras celdas ni se fuerza una asociación universal. La prueba ejecuta la decisión real, el enlace de ambos UUID y la transferencia posterior de fotosintato con contabilidad de materia. |
| Raíces de algas iluminadas desde su soporte sólido | En las sondas de raíces sobre el plano de soporte se desplaza sólo la muestra de luz 1/1024 de bloque hacia el exterior. Corrige especialmente DOWN/NORTH/WEST. No desplaza vértices, no aumenta grosor, no altera UV ni texturas. Comprobación en las seis caras. No equivale a resolver toda penetración de frondas en otros bloques. |
| Código 97 compartido por partículas y pólipos | Los pólipos de coral usan códigos 109–120; el 97 vuelve a ejecutar deriva de partículas. Se añade al cálculo CPU de iluminación el movimiento real de los pétalos en sus seis caras. Una prueba de transform feedback ejecuta el shader de producción y compara sus posiciones con CPU para partículas y doce estados/orientaciones de coral, en tres instantes. Antes fallaba en la primera partícula. |

## Pruebas y límites

- Java 21, Minecraft 1.21.1, NeoForge 21.1.249; GeckoLib 4.8.4.
- Batería dirigida de 61 GameTests: los 61 aprobados; resultado final en mundo limpio conservado en `docs/validation/hotfix3/ecology3-clean-final.log`.
- Nueve pruebas unitarias/gráficas aprobadas, cero omitidas: luz de raíces en seis caras, sondas libres, iluminación de superficies, interpolación de propágulos, construcción pagada, límites del balanceo de algas y concordancia GPU/CPU.
- La búsqueda local de una fuente de agua dulce y la hidratación en su orilla pasan sin cambiar la salinidad ni inventar agua. Esto verifica un caso válido; no prueba el acceso a todas las fuentes del save.
- También se ejecutaron 126 GameTests ampliados: **112 pasan y 14 fallan**. La comparación con hotfix.2 reproduce los mismos catorce fallos anteriores, sin fallos exclusivos del candidato. Hay once nombres distintos, porque tres escenarios aparecen por dos entradas. No se omiten ni se presentan como resueltos. El JSON y ambos logs están incluidos.
- Entre esos fallos hay comprobaciones antiguas de hábitat genérico, selección social/aprendizaje, alimentación parental, rutas de cnidarios, construcción/enterramiento y colisión de larvas. Requieren separar expectativas desactualizadas de problemas de ejecución. Por ejemplo, una prueba antigua intenta completar un enterramiento mediante `tickActions`, aunque las transiciones físicas ahora avanzan en `tickTransitions`. No se cambió la IA para satisfacer arbitrariamente esas expectativas.
- Una ejecución anterior aprobó los 61 escenarios, pero se atascó al descargar chunks durante el cierre de un mundo QA acumulado y fue interrumpida. Se repite la comprobación en un mundo limpio a 20 ticks/s. La utilidad QA deja de imponer 1000 ticks/s por defecto; la velocidad del reloj Anchor no se modifica.
- La prueba gráfica usa OpenGL real mediante EGL/llvmpipe. No se ha observado esta entrega en un cliente interactivo ni se ha ejecutado otro año del save. No se anuncian FPS ni equilibrio anual.
- Modelos, PNG, animaciones y sprites permanecen idénticos a hotfix.2. El único recurso visual cambiado es el shader citado. No se cambian JARs de AnchorLib, ni se añaden bibliotecas.

## Reportes que siguen abiertos

- Supervivencia completa de ballenas, rayas, sea slugs, cucumbers y hagfish abisales; acceso efectivo a cada alimento y causa de muertes simultáneas. Las pruebas de filtración y tejido conservadas no certifican todos los estados del save.
- Gaviotas: rutas en cuevas, oscilación en oleaje y acceso a fuentes concretas. Shrimp: paradas intermitentes y salida del territorio. Gasterópodos: desniveles de dos bloques. Hagfish: preferencia bentónica/subterránea y velocidad efectiva.
- Prawn/crayfish que terminan en profundidad; perfiles ambientales y elección de destinos en los estados reportados.
- Enterramiento de bivalvos, búsqueda de sustrato de mejillones, exposición de conchas en bordes y huevos shrimp bajo sedimento con emergencia de crías. La primera construcción de concha y la falsa asfixia junto a soportes corregidas en hotfix.2 se conservan.
- Establecimiento de propágulos, crecimiento y reproducción de algas; coexistencia con organismos sésiles y ocupación visual; penetración de frondas fuera de su soporte.
- Tintado de cirros según simbionte, fenotipos de barnacle mostrados y pérdida de adherencia a paredes en escenarios con otras biomasas.
- Felicidad por alimentación, coste del pastoreo, reproducción, reciclaje, alimentación oportunista y reservas. No se han aplicado multiplicadores globales para esconder bloqueos.

La fusión de simbiontes libres dentro de una celda sigue conservando masa y cohortes. El arreglo de asociación no demuestra que explique cada desaparición reportada.

## Instalación y guardado

Sustituir el JAR anterior de Taremon Shores por `TAREMON_SHORES_PRERELEASE_0_7_9_HOTFIX_3.jar`. El ZIP incluye el conjunto compatible de dependencias; dejar una sola versión de cada mod. El crédito nutricional nuevo es un campo NBT opcional, cero en guardados anteriores. Los códigos de animación se calculan al generar el render y no requieren convertir organismos ni genomas. Las clases de pruebas e instrumentación del entorno no se incluyen en el JAR instalable.
