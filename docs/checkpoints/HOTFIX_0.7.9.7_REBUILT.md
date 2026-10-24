# Taremon Shores 0.7.9.7 — reconstrucción y correcciones adicionales

La compilación perdida no se recuperó. Esta entrega reconstruye sus cambios sobre el SOURCE 0.7.9.6 conservado (SHA256 e63eb44210868f08c27cf649a75d20b788de20d4cba04ecefa9fa8ae25040ae8). Identificador de compilación: 0.7.9.7-REBUILT-20261022. Minecraft 1.21.1, NeoForge 21.1.249, Java 21.

## Cambios reconstruidos

- Registro de genomas y perfiles genéticos inmutables compartidos por Anchor. Los estados, fracciones, nacimientos, reservas y decisiones permanecen independientes. Referencias débiles sin tabla estática global; la caché no mantiene vivos genomas sin usuarios.
- Diccionario de genomas por archivo de ecosistema: cada población conserva referencias y fracciones con sus bits originales. Lectura de formatos antiguos y del formato empaquetado de 0.7.9.6. Sin simplificar diversidad ni biomasa.
- Enviar una celda sin zooplancton ya no inicializa cuatro genomas sólo para construir su captura visual. Protocolo de conexión actualizado; cliente y servidor deben usar la misma entrega.
- Compensación de corrientes débiles al aproximarse los propágulos. El impulso sigue limitado; una corriente más fuerte puede desplazarlos.
- Pequeñas correcciones de destino ya no borran continuamente el historial de atasco del controlador aéreo.
- Digestión de presas reales en la celda física, sin esperar telemetría de hábitat. Validación del contexto antes de consumir tejido; la pausa no puede debitar una presa.
- Rechazo de claves de celda negativas y migración de antiguas claves fantasma a la celda canónica, conservando sus recursos. No se rellenan recursos durante esa reparación.
- Preparación completa de los Anchors de prueba de TurbanSlug y corrección del namespace de las pruebas de recuperación, que de otro modo quedaban excluidas.

## Cambios adicionales de esta reconstrucción

- Huevos CHONKY enterrados: consulta de condiciones acuáticas a través de hasta tres bloques granulares, también disponible para HAGFISH. Se detiene ante roca, una celda fuera del Anchor o un chunk descargado. Es una consulta local acotada, no un escaneo del mundo.
- Nacimiento de shrimp desde huevos enterrados: salida por agua accesible y validación del volumen real de la cría. Si no existe salida o espacio, el huevo y su masa permanecen en la puesta. Esto repara la eclosión enterrada; no añade por sí solo todas las decisiones de enterramiento y puesta pendientes para cada morph.
- Una referencia antigua a un cadáver retirado ya no puede extraer otra comida de su tejido.
- La aproximación de un propágulo empujado fuera del Anchor ya no intenta crear una celda inválida.
- Eliminada la creación repetida de un conjunto temporal de nombres dentro de cada factor de navegación de hábitat. El resultado del cálculo permanece igual.

## Conservación de comportamiento y arte

No se han modificado modelos, texturas, tamaño de criaturas o reglas de reproducción entre morphs. Se conservan las correcciones de barnacles y movimiento del checkpoint6. No se añaden límites de población, eliminación de organismos/biomasa ni multiplicadores globales de alimento o respiración. Las pruebas se ejecutan sobre arenas desechables; no se sobrescribe el mundo del usuario.

## Reportes abiertos

Esta entrega no declara resuelta toda la lista histórica. Siguen pendientes la supervivencia y balance prolongados de ballenas, hagfish, pepinos, slugs y gaviotas; la preferencia de fondo y su correspondencia con velocidades/animaciones; rutas aéreas complejas; enterramiento y puestas completos de todos los shrimp; ocupación visual de algas con organismos sésiles; iluminación lateral/inferior; coloración de tentáculos con simbionte; simbiosis y anclaje lateral de reef echinoderm; escalada de gastropodos; y el tirón al ascender del abismo. No se reinicia la prueba anual cancelada. Una prueba de alimentación aprobada no demuestra por sí sola la supervivencia de toda la población.

## Instalación

Sustituir los JARs correspondientes, evitando duplicados. Shores 0.7.9.7 requiere Biology 2.3.10; se incluyen Core 2.0.10, Environment 2.0.10, Psychology 2.0.2 y GeckoLib 4.8.4. Hacer copia del mundo antes de abrirlo: esta versión lee los formatos antiguos, pero para volver a 0.7.9.6 después de guardar con el diccionario es necesario restaurar la copia previa.

Las cifras de las pruebas de la compilación perdida no se reutilizan como resultados de esta reconstrucción. El resultado actual se recoge en VALIDATION_0.7.9.7.json y sus registros adjuntos una vez terminada la validación.
