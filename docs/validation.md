# Validación — 0.2.0-20261018-SHELLS

Resultado final: **1400 JUnit y 71 GameTests requeridos pasados, cero fallos,
errores u omitidos**. Se compilan los cinco módulos con Java 21, Psychology
activo y comprobación de arquitectura. No se ejecutan benchmarks ni el cliente
gráfico. Los GameTests usan un directorio independiente y un mundo nuevo.

La selección de GameTests es `taremon_coordinated019_qa,taremon_reef327_qa`.
Una repetición en el directorio estándar dejó fallos de preparación de arenas
y un escenario de alimentación ordinaria; se conservan los resultados de esos
intentos en el resumen. La ejecución definitiva en otro directorio pasó los
71 tests sin modificar la IA, las corrientes ni las condiciones de éxito.
`-PgameTestDirectory=<carpeta nueva>` permite reproducir ese aislamiento.

La auditoría comprueba 5810 recursos y los cinco JAR de producción, incluyendo
1938 JSON y 628 referencias. Los JAR no incorporan clases ni estructuras de
GameTests. Las variantes de concha se comprueban para las 26 letras de alelo
en todas las rutas de edad: adulto, baby y concha baby crecida. Cada tipo tiene
cuatro patrones reales de atlas, con variación de dibujo y no solo un tinte.

Se conservan los índices y recuentos de construcción, límites juveniles, IDs,
máscaras de daño y migración del erizo. Se verifica la coincidencia de bordes
y bisagra de las tres rutas de ostra. Clam y mussel conservan su geometría y el
pigmento original a paso de texel nativo, aunque sus UV se reorganizan 1:1.

Se revisan 100 poses reales de BabyPose con tres conchas: 300 ensamblajes.
No hay solapamientos coplanares cuerpo-concha ni en las uniones exteriores de
las pinzas. La única interfaz coplanar restante es la unión interior, totalmente
oculta, entre cuerpo y abdomen. Las dimensiones de los cubos no se escalan;
las patas siguen siendo planos. El cadáver baby comparte el ajuste anatómico.

Las huevas se comprueban como geometría volumétrica, también cuando son
portadas, con caras interiores eliminadas y coordenadas/UV nativas. Los cambios
de desarrollo alteran el pigmento, conservando la forma. Las previews proceden
de los recursos y de la malla exportada por Java de producción; se renderizan
fuera de pantalla con el shader vanilla y EGL/Mesa. Cada panel tiene su zoom.
La concha snail se representa opaca solo en el diagnóstico de contacto del
hermit; su transparencia en el juego se conserva.

Los quince generadores se repiten en una copia aislada. Se corrigió además
la entrada del generador del cadáver de deep sea cucumber: ahora parte siempre
del modelo vivo y del primer tinte post mortem, evitando añadir heridas sobre
una salida ya herida. La salida corregida es byte por byte idéntica al cadáver
aprobado de URCHIN; esta corrección de herramientas no cambia su aspecto en
la entrega. Los resúmenes y la comparación JAR/source se incluyen en el paquete.
Estas comprobaciones no equivalen a observar todas las situaciones del modpack
del usuario dentro del cliente.

---

## Historial de la entrega anterior

# Validación de recursos — 0.2.0 / 20261018-URCHIN

Esta entrega sustituye nueve recursos: las dos geometrías de concha de erizo,
sus dos atlas púrpura, los dos atlas del nido y tres atlas de huevas.
Las clases Java de los cinco módulos se conservan byte por byte desde CLEAR.
El JAR de Shores lleva `Taremon-Assets: 20261018-URCHIN`; el identificador
Java de la base continúa siendo `0.2.0-20261018-CLEAR`.

Comprobado en esta entrega:

- Auditoría completa de 5770 recursos, 1938 JSON y 628 referencias.
- UV 1:1 de los erizos, pinchos de grosor cero por arriba y lados,
  sin polígonos coplanares solapados visibles en la comprobación geométrica.
- Recuentos/índices de construcción, prefijo baby y mapa de migración conservados.
- Los otros 5761 recursos de ejecución permanecen byte por byte iguales.
- Catorce generadores ejecutados: mismos datos de recursos; `remains_bounds.json`
  solo cambió el orden de claves JSON y se restauraron sus bytes originales.
- JAR con recursos idénticos al source y bytecode idéntico al JAR base.
- Preview calculada por CPU a partir de las geometrías y UV reales;
  no es una captura del juego ni un render con su shader vanilla.

No se abrió Minecraft. No se repitieron JUnit ni GameTests: el entorno no tiene
Gradle/JDK 21 y la descarga de Gradle falla con `Network is unreachable`.
No se presenta la validación histórica siguiente como ejecutada en esta entrega.

---

## Registro histórico de la base CLEAR

# Validación — 0.2.0-20261018-CLEAR

1395 JUnit y 71 GameTests requeridos pasados: cero fallos, errores u omitidos. Se ejecutan los cinco módulos con Psychology activo; los GameTests seleccionados son coordinated019 y reef327, en un mundo nuevo. No se inicia el cliente gráfico, no se mide FPS y no se modifica el mundo del usuario.

La baby mantis se comprueba contra las medidas de la referencia baby Chonky aprobada, con ojos translúcidos de tonos neutros, un único píxel gris suave en cada cara superior y límite de 16 huesos. El cuerpo blando del snail y las otras siete conchas se conservan byte por byte. La anatomía se comprueba con el cargador real de GeckoLib, proporción UV 1:1 y pares de piel abierta/cerrada. Las pruebas verifican órganos y pupilas de snail opacos, piel y ojos de mantis translúcidos, seis lóbulos del caracol, cierre de ojos, reposo, conservación del bebé mantis legacy y exclusión del runtime. La concha del caracol mantiene una cavidad y entrada reales, está conectada y no atraviesa su cuerpo. Los índices y recuentos de construcción de las ocho conchas se conservan; la concha blocky de caracol conserva sus 202 fragmentos; ocho se trasladan para cerrar el puerto trasero accidental y conservar únicamente la abertura frontal; mantiene transparencia y espiral lateral. Las conchas bivalvas y de los dos tipos de concha murex conservan sus volúmenes y huecos; las láminas decorativas no añaden fragmentos ni colisiones.

Se revisan 1820 muestras articuladas de shrimp y 200 poses larvarias reales exportadas por BabyPose, sin solapamientos coplanares del mismo sentido. Los renders EGL usan el shader vanilla de entidad translúcida y los recursos reales. Las previews muestran seis vistas de larvas, ocho prefijos juveniles de conchas y las 33 crías. Cada panel tiene su propio zoom.

Los 13 generadores se repiten en una copia aislada sin diferencias. La auditoría valida 5770 recursos y los cinco JAR de producción, sin contenido de GameTests. Se verifican los bytes de todos los recursos incorporados a los JAR y al source entregado.

Estas comprobaciones cubren recursos, materiales y mecánicas seleccionadas; no sustituyen la observación de todo el mundo con el modpack completo.
