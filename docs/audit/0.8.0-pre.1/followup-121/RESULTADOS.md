# Taremon 0.8.0-pre.1 — checkpoint AUDIT121

**La auditoría sigue abierta. Este paquete no certifica que el juego esté libre de errores.**

## Resultado comprobado

| Comprobación | Resultado |
|---|---:|
| Ronda completa original | 486/607 superados; 121 fallidos |
| Ronda completa actual, aislada | 566/609 superados; 43 fallidos |
| De los 121 fallos originales | 81 ahora superados; 40 aún fallidos |
| Casos adicionales fallidos en esta ronda | 3, incluidos resultados variables |
| JUnit normal + GPU nativa | 1.693 comprobaciones superadas; 0 fallos |
| GPU nativa (subconjunto anterior) | 36 ejecutadas, sin omisiones |
| Casos saltados en Test normal sin ejecución equivalente | 0 |
| Assets originales conservados byte a byte | 6.258 |
| Partida El Kariba | No abierta ni modificada |

Los 36 casos gráficos no se ejecutan en el Test normal porque requieren contexto
OpenGL; se ejecutaron después con nativeGraphicsTest, en JVM separadas. Los XML
permiten cruzar todos los identificadores: no hay saltos gráficos sin cubrir.
Los benchmarks continúan separados como en el source de base; no se manipularon
sus expectativas ni se atribuye a esta entrega una mejora de FPS.

## Correcciones reales de producción

1. **Contacto físico con agua de marea:** ArticulatedBody reconocía el agua por
   el mixin común y la descartaba después al exigir exclusivamente fluido vanilla.
   Usa ahora la comprobación física común sin cambiar dimensiones o navegación.
2. **Gestación durante escenas:** una gestación ya pagada se detenía mientras
   una interacción coordinada controlaba las acciones. Ahora continúa al delta
   real del Anchor, conservando pausa y las demás condiciones existentes.
3. **Miedo al progenitor:** una cría podía tratar como amenaza el tamaño de su
   propia madre. Se excluye solo esa señal basal; el daño aprendido sigue generando miedo.
4. **Identificación del build:** el mensaje de inicio obtiene la versión del
   ModContainer en lugar de imprimir la etiqueta antigua fija.

Las tres correcciones conductuales cuentan con controles negativos reales:
restaurando únicamente los tres comportamientos anteriores, los tres tests
fallan. La gestación se queda exactamente en 10.0 durante una escena. Con los
fixes restaurados, los tres pasan, también en la ronda completa. Se conserva
el log del control y la repetición a 20 TPS.

## Por qué 81 casos superados no son 81 bugs de producción corregidos

También había fixtures que medían antes de acabar la preparación del Anchor,
escribían bloques mientras el mundo rechazaba esa edición o mezclaban depredadores
con sus sujetos de prueba. Se corrigió esa preparación y se conservaron sus
comprobaciones de efectos reales, masa y guardado. Las capturas usan presas
compatibles con el límite de tamaño existente y el mismo delta de simulación.
Las entregas parentales esperan el contacto de su escena en lugar de asumir que
la comida se transfiere al iniciar la animación.

Se documentan ajustes de expectativas contrastados con contratos preexistentes:
saciedad por unidad nutritiva, registro completo de materiales y reskins,
pestaña de objetos activos y Moon externa, y coordenada real del espiráculo.
No se han quitado tests, aumentado sus timeouts ni relajado tolerancias para
ocultar un fallo. La selección y limpieza de QA son optativas y están excluidas
de los JAR instalables. El número registrado pasa de 607 a 609 por dos regresiones nuevas.

## Lo que falta

PENDIENTES.csv contiene los 43 fallos completos de la última ronda, con diagnóstico
o siguiente comprobación. ORIGINALES_121.csv contrasta los 121 registros iniciales.
Quedan oscilaciones de objetivos, cortejo, intercambios de concha, alimentación y
coherencia de algunos escenarios ambientales. No se han cambiado umbrales globales,
fisiología ni salinidad para convertir esos fallos en aprobados.

Tres casos antes aprobados fallan en la ronda completa. En repetición focalizada
a 20 TPS pasan la persistencia de respiración de ballena y la reacción del hagfish
fuera del Anchor; siguen abiertos por variabilidad. El cnidario fuera del Anchor
sí cae parcialmente, pero no llega al suelo dentro de la espera del test: falta
separar la disponibilidad de chunks/actualizaciones de entidad de la medida de gravedad.

## Validación y límites

Java 21.0.2, Gradle 8.12, NeoForge 21.1.249, Linux. build y ambos nativeGraphicsTest
terminan correctamente. La ronda GameTest termina con salida fallida por sus 43
casos requeridos; **esa salida no se oculta ni se presenta como un build verde de
integración completa**. El workflow GitHub deja de ignorar errores de sus tests.

La ronda de 609 usa servidor QA a 100 TPS para reducir espera de pruebas semánticas;
no sirve de benchmark de CPU ni de FPS. También se ejecutaron controles focalizados
a 20 TPS. No se volvió a abrir cliente gráfico ni se realizaron ciclos Windows de
cambio de dimensión o recarga visual en este seguimiento. La entrega anterior
contenía sus propios ciclos Linux, pero no sustituyen una validación nueva.

Las texturas, modelos, UV, shaders, animaciones y sonidos permanecen iguales. No
se cambia formato de guardado, genética, constantes de física o balance poblacional.
El fix de percepción modifica la respuesta incorrecta al progenitor, no sus
preferencias biológicas generales.

## Instalación

Usar los cinco JAR de este checkpoint juntos y retirar antes las cinco versiones
anteriores de esos módulos, conservando NeoForge/GeckoLib requeridos. Las versiones
visibles se mantienen: Shores 0.8.0-pre.1; Core/Environment 2.0.11; Biology 2.3.11;
Psychology 2.0.2. No mezclar JAR de checkpoints distintos con el mismo número de
versión; provenance.json y SHA256SUMS.txt identifican esta compilación.

El source incluye los cinco módulos, Gradle, pruebas y la documentación de auditoría.
El parche se aplica sobre Taremon_0.8.0-pre.1_SOURCE.zip (revisión declarada
191d8c6b4f6cda356a0770453d4e19620462a247). Las rondas temporales previas al reinicio
no se usan como evidencia de estos binarios reconstruidos.
