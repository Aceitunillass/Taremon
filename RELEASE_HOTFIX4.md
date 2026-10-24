# Taremon Shores 0.7.9-hotfix.4

21 de octubre de 2026 · Build `0.7.9-HOTFIX4-20261021`.

Integra el SOURCE HOTFIX3_OPT enviado y continúa los reportes de economía alimentaria y algas. No certifica que toda la lista histórica de fallos del ecosistema esté cerrada. La prueba anual y la investigación del episodio puntual a 8 FPS permanecen cerradas.

## Correcciones integradas del HOTFIX3_OPT

Se verificaron los hashes suministrados y todas las secciones del patch mediante aplicación inversa en seco contra el ZIP recibido, antes de modificarlo. La versión OPT compiló y aprobó sus tres pruebas de paridad como línea base.

- Instantáneas ordenadas e inmutables de propágulos y algas móviles, con invalidación al cambiar miembros o cargar datos.
- Reutilización de esa instantánea en reproducción; conserva cohortes, orden y presupuesto.
- Índice de captura de biología compartido por Anchor dentro de un único envío; cursores por jugador independientes.
- Consulta `movingCells`, índice temporal por UUID que conserva `findFirst`, y obstáculos calculados una vez por recepción de transferencias, también cuando la lista está vacía.
- Reutilización de luz y profundidad dentro de una actualización ecológica y conjunto constante de estados de postura del mejillón.

No se aplican la cola de celdas sucias, persistencia asíncrona ni un renderizador incremental que la propuesta OPT dejó pendientes. No hay cifras de FPS nuevas.

## Economía alimentaria y decisiones

| Causa comprobada | Cambio |
| --- | --- |
| Los bocados locales de algas, detritos y filtración del adaptador articulado daban una octava parte de saciedad que el tejido animal | `payMeal` y `receiveNutrition` usan las mismas 800 unidades de saciedad por unidad nutritiva pagada que las rutas de presas/carroña. Se conserva la escala existente de ingestión y cada dieta/eficiencia. La fotosíntesis simbiótica no se multiplica. |
| La búsqueda de comida esperaba hambre aunque faltaran reservas | `feedingNeed` incorpora la carencia de una unidad de reserva al cálculo Utility de los adaptadores articulado, forrajeador y volador. Usa su percepción y memoria existentes; no introduce alimento omnisciente. |
| Un objetivo de comida podía solicitar más masa local que la necesaria | Se limita la demanda local del adaptador articulado y del cuerpo metabólico según hambre y reserva. La masa satisface ambas simultáneamente: se usa el máximo, no la suma. No se impide la alimentación específica de crecimiento/filtración que tiene otras funciones. |
| La felicidad perdía fracciones al convertir valores normalizados a enteros cada actualización | El adaptador metabólico conserva precisión normalizada; los adaptadores enteros mantienen sus acumuladores. Se añade una relajación de confort con duración de un día del reloj Anchor, evitando usar la escasez inmediata de alimento como felicidad objetivo cero. |
| Comer apenas compensaba la felicidad | La recuperación real de hambre aporta 200 puntos por unidad normalizada recuperada, frente a 20 antes. Reducir hambre de 0,9 a 0,4 aporta 100/1000 puntos; el resultado no vuelve a premiarse a sí mismo. Es una calibración explícita y localizada. |
| La admisión reproductiva recibía reservas pero las ignoraba | Comprueba la aportación pagada existente: 0,8 materna o 0,2 paterna. No se reduce el coste de la cría ni se genera tejido gratuito. |

La reserva mantiene su capacidad máxima de cuatro unidades y un objetivo de forrajeo de una. La contabilidad existente ya recicla lo no asimilado y el desbordamiento a detritos/minerales. Se conserva, y ahora tiene pruebas de conservación con distintas eficiencias y reservas llenas. No se aplican multiplicadores globales de reciclaje, fecundidad o biomasa para esconder bloqueos. El coste energético locomotor del pastoreo no se ha recalibrado; se corrige su rendimiento alimentario.

## Algas: reproducción y espacio

- Una colonia limitada a una o dos parcelas no podía superar la exigencia de cuatro unidades para madurar. Macroalgae madura a partir de 0,625 unidades y del período reproductivo existente de 6000 unidades de reloj. Salud, energía, felicidad y soporte siguen condicionando la preparación.
- El fragmento vegetativo tiene coste específico `macroalgae_propagule_mass=0.125`, descontado del progenitor; éste retiene al menos 0,5 de biomasa. El coste genérico/coral continúa en 0,5. No se altera la tasa global de crecimiento ni de respiración nocturna.
- La elección de lugar usa potencial diurno calculado con la geometría y exposición cargadas, sin confundir noche con hábitat permanentemente oscuro. La fotosíntesis sigue usando luz real: a oscuras no crece. No se cargan chunks para buscar luz.
- El destino de llegada es una parcela real libre. Se comprueba proximidad en los tres ejes; la corriente ya no permite fijación lateral por comprobar sólo altura.
- Las frondas flexibles dejan de bloquear como un cubo sólido completo. Las dieciséis parcelas de un cuarto de bloque se reservan según terreno y piezas rígidas de esponjas, pólipos y arrecifes asentados. Las algas pueden compartir soporte con esos cuerpos cuando queda espacio.
- Las consultas usan geometría local cargada y el índice de 27 celdas vecinas. Se reutilizan las máscaras de obstrucción durante la actualización; no se calculan por frame. El refresco ecológico puede retrasar la recolocación visual tras cambiar un obstáculo.
- Las frondas se recortan a su parcela y su balanceo respeta ese rectángulo, en las seis caras. CPU de iluminación y shader usan el mismo movimiento. No cambian PNG, UV, densidad de píxel, sprites ni modelos de criaturas. Las pruebas numéricas corrigen además la pérdida de precisión al comprobar parcelas en coordenadas mundiales lejanas.
- La ocupación visual nunca elimina organismos ni biomasa: una colonia antigua demasiado densa conserva su masa. Si no queda ninguna parcela libre puede quedar oculta; no se presenta como resuelto el balance de toda distribución sobreocupada.

## Migración e instalación

Instalar conjuntamente Shores `0.7.9-hotfix.4`, AnchorLib Biology `2.3.7` y Environment `2.0.10`. El paquete también contiene Core `2.0.10`, Psychology `2.0.2` y GeckoLib `4.8.4`. Sustituir versiones anteriores de esos mods; no dejar dos JARs de un mismo mod. Minecraft 1.21.1, NeoForge 21.1.249 y Java 21.

Los identificadores de entidades, morphs y recursos se conservan. Las nuevas fracciones opcionales de bienestar tienen valor predeterminado cero; las reservas existentes se cargan. La obstrucción de parcelas es derivada y se recalcula. No se requiere crear mundo nuevo. Conservar una copia de la partida antes de actualizar.

## Evidencia y límites

La evidencia reproducible está en `docs/validation/hotfix4/`. Pasan 84 pruebas JUnit (76 de Shores y 8 de Biology), cero fallos y cero omisiones, incluidas pruebas de shader con OpenGL real y cinco ciclos diurnos/nocturnos de cada morph de alga. El contrato de recursos se actualiza únicamente para los cinco recursos deliberadamente modificados: tres metadatos de versión, el coste específico de propágulo y el shader de frondas. La integración no se ha observado en cliente interactivo ni durante un año del save; no se declara equilibrio global ni se anuncian FPS. Las pruebas gráficas ejecutan OpenGL mediante EGL/llvmpipe.

El grupo ampliado de 67 GameTests aprobó sus 67 escenarios. Su servidor se quedó descargando chunks al cerrar y fue interrumpido después del resultado final; no se presenta como cierre limpio. La ejecución separada de los 28 escenarios de alimentación/algas sí cerró con `BUILD SUCCESSFUL`.

Los cambios deliberados de coste de propágulo y preparación reproductiva requirieron actualizar tres expectativas anteriores de JUnit. No se deshabilitaron tests. Los 14 fallos históricos del grupo de 126 descritos en HOTFIX3 no se consideran resueltos por esta entrega; ese grupo completo no se repitió.

## Reportes que permanecen abiertos

Supervivencia y acceso a alimento en todos los estados del save (incluidas ballenas, rayas, slugs, cucumbers y hagfish); muertes simultáneas; gaviotas en cuevas/oleaje y fuentes concretas; paradas de shrimp y territorio; gasterópodos ante desniveles; preferencia bentónica de hagfish; destinos abisales de prawn/crayfish; enterramiento y bordes de conchas; huevos bajo sedimento y emergencia; tintado simbiótico de cirros y fenotipos de barnacle. Las correcciones actuales tienen alcance probado y no sustituyen el seguimiento de esos casos.
