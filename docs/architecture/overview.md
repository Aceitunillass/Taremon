# Arquitectura y límites

Environment depende de Core; Biology depende de Core y Environment; Psychology depende de Biology. Shores consume Core, Environment y Biology; Psychology es un addon de ejecución opcional. Ninguna biblioteca debe importar clases del contenido jugable. `architectureCheck` comprueba estas restricciones y que los selectores principales utilizan la API común de decisiones.

En Shores se mantiene la organización por dominio:

| Paquete | Responsabilidad |
| --- | --- |
| `ecology`, `environment` | Ecosistemas persistentes, recursos, hábitats e integración ambiental |
| `entity`, `fauna`, `reef` | Entidades, comportamientos, crecimiento e interacciones |
| `biology`, `genetics` | Procesos biológicos, reproducción, conchas y expresión genética |
| `inspection`, `network`, `overlay` | Datos del inspector, protocolo y visualización de diagnóstico |
| `client` | Modelos, materiales, render, poses e interfaz del cliente |
| `audio` | Sonidos y conversaciones, incluido el lenguaje de ballenas |
| `block` | Bloques funcionales |
| `compat` | Identificadores retirados y conversión acotada de decoración antigua |

Los paquetes Java de producción y los identificadores registrados se mantienen donde son contratos existentes. No se cambia la identidad de una entidad, su UUID, su NBT ni una ruta de textura activa para ordenar el árbol del repositorio. Las bibliotecas conservan sus versiones porque sus APIs de producción no cambian.

Los recursos de Minecraft siguen la jerarquía estándar `assets/<namespace>` y `data/<namespace>`. `geo`, `animations`, `textures/entity` y sus variantes son recursos de ejecución, incluso cuando su nombre sólo se genera de forma dinámica. No deben confundirse con exportaciones de edición. El material de referencia de `art/` nunca se empaqueta en los JAR.

Los GameTests y sus estructuras viven fuera de `main`. Sólo se añaden al modelo de desarrollo de NeoForge con `-PgameTests`. Las clases de pruebas conservan nombres históricos cuando identifican regresiones: esto no crea módulos ni carpetas de producción por versión.

La limpieza parte de 0.1.9-r5. Los antiguos scripts que aplicaban parches de una versión a otra, sus paquetes, informes históricos, previews, mundos, logs y builds no forman parte del source actual. Las entregas anteriores sirven como archivo histórico; el proyecto actual contiene el código y los recursos necesarios para compilar esta versión.
