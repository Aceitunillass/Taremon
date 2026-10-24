# Taremon Shores — hotfix 0.7.3

Build: **0.7.3-20261019-HABITATLOAD**. Minecraft 1.21.1, NeoForge 21.1.249, Java 21.

## Idoneidad de la gaviota

El escalar de la guía calculaba la puntuación de la gaviota exclusivamente a partir de la temperatura. Por eso un lugar sumergido podía recibir un 100 % aunque fuese físicamente inviable para un ave. No era una comprobación completa de su hábitat.

Ahora consulta el perfil de gaviota que utiliza la simulación e incorpora inmersión, acceso al aire, soporte y espacio para su cuerpo. La consulta reconoce tanto el agua vanilla como la capa de agua del oleaje. La profundidad se convierte de metros ecológicos a bloques y se ajusta desde el centro de la celda al punto consultado; cerca de la superficie se usa la superficie local disponible. Volar sobre agua profunda sigue siendo distinto de estar sumergida.

La consulta de referencia no busca presas alrededor del jugador: no presenta la ausencia de esa búsqueda como alimento abundante. Conserva la ponderación conservadora del perfil cuando el acceso a comida no ha sido comprobado. Tampoco prueba una ruta de navegación completa. No se modifica la temperatura del mundo, la IA, la reproducción ni los perfiles ambientales de las demás criaturas para ocultar el error de visualización.

## Carga de menús

La precarga anterior podía enviar una petición en el mismo intervalo que la pestaña activa. El servidor admite una petición de sección cada cinco ticks y podía descartar una de ellas. Sin embargo, la cola ya había retirado la sección de su lista: enviarla se confundía con haberla recibido.

Se sustituye ese mecanismo por un coordinador común de peticiones:

- Una petición pendiente de respuesta a la vez, con un intervalo mínimo entre envíos.
- Prioridad para la pestaña visible cuando faltan sus datos.
- Alternancia entre actualizar la pestaña activa y preparar las demás.
- Una sección no se da por atendida hasta recibir respuesta. Una petición sin respuesta se vuelve a intentar después de un plazo acotado.
- El calendario de envíos usa tiempo transcurrido del cliente, independiente del reloj ecológico y de la velocidad del Anchor.
- Se preparan también las páginas normales del Anchor: History, Weather, Individuals y Trends, además de las páginas disponibles del individuo seleccionado.
- Los errores de página dejan de mantener una pantalla de carga indefinida; se comunica la indisponibilidad y se permite reintentar.

Las fichas estáticas y los atlas de la wiki conservan la precarga de 0.7.2. Los datos dinámicos se preparan al seleccionar su Anchor o individuo: no se calculan fichas de todos los organismos del mundo durante la inicialización. Debug se consulta cuando se abre, sin añadir su coste a la carga normal.

Estos cambios corrigen pérdidas y competencia entre peticiones. No constituyen una medición del tiempo de respuesta del save del jugador: un servidor que avanza lentamente puede seguir tardando en responder. La captura adjunta, accesible posteriormente, muestra la gaviota en 100 bajo el agua dentro de «Strong reference fit». Confirma el caso visual del escalar; la causa se localiza en su rama de temperatura y se comprueba con pruebas dirigidas.

## Instalación

Sustituye los JAR anteriores de estos módulos, manteniendo una sola versión de cada uno. No necesitas crear otro mundo.

Core **2.0.7** · Biology **2.3.2** · Environment **2.0.8** · Psychology **2.0.1** · Shores **0.7.3** · GeckoLib **4.8.4**.

Los modelos, texturas y sprites conservan sus bytes de 0.7.2.

## Validación dirigida

**41 pruebas JUnit superadas**, sin fallos, errores ni omitidos: 25 de planificación de peticiones y protocolo, y 16 de catálogo y hábitat. Cubren peticiones perdidas, una sola petición pendiente, prioridad de la pestaña activa, preparación de las páginas del Anchor, revisiones estáticas, cambio de individuo, agua profunda, contacto superficial, vuelo sobre agua profunda y espacio bloqueado.

Se verifica también la arquitectura de dependencias y la correspondencia entre los recursos del source y los cinco JAR propios. No se atribuyen a esta revisión los GameTests o las pruebas de otras versiones conservados en el historial.
