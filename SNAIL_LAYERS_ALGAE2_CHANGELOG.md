# 0.7.9.7 OPT — Snail layers / algae rebalance 2

Base exacta: Taremon_0.7.9.7_OPT_BABY_ALGAE_SOURCE.zip, entrega anterior. Se conservan las correcciones anteriores de recursos geométricos, descarga de GPU y macroalgas.
Identificador del JAR: `0.7.9.7-OPT-SNAIL-LAYERS-ALGAE2-20261023`.

## Vídeo revisado

Grabación de pantalla 2026-10-23 104752.mp4: 30,634646 segundos, 30 FPS, 1918 × 1078. Revisados los 30 segundos mediante fotogramas secuenciales a dos por segundo, además de la captura adjunta. Se observan ojos/cuerpo que dejan de verse mientras la concha sigue visible, cambios al mover la cámara y después del golpe inicial. La evidencia es compatible con rechazo de profundidad entre entidades transparentes; no basta con limpiar los huesos compartidos.

## Renderizado de crías con anatomía interna y concha transparente

Problema del código: la concha y el cuerpo se encolaban como entidades independientes y se ordenaban por sus distintos centros. Una concha podía dibujarse primero y escribir profundidad. Los ojos y órganos opacos se dibujaban después, dentro de la pasada del cuerpo, y podían ser rechazados aunque debieran verse a través de la concha. El orden podía cambiar con la cámara, la posición o el movimiento posterior a un golpe.

Cambios:

- Se emite primero la anatomía opaca de todas las crías transparentes y después sus superficies translúcidas. Los ojos/órganos ya no dependen de si una concha se dibujó antes.
- El cuerpo y su concha adherida comparten distancia e identificador de ordenación. Dentro de ese grupo, cuerpo primero y concha después. Una concha libre o manipulada conserva su ordenación independiente.
- Un grupo con contorno luminoso se envía completo en el límite temprano de contornos. La anatomía de los demás individuos se prepara una sola vez y no se duplica en el límite posterior.
- Se mantienen las texturas, geometrías, alfa, sombreadores y escritura de profundidad frente al agua. La retracción y el cierre de ojos previstos no se sustituyen por otra animación.
- Los eventos Pre/Post de GeckoLib, las capas adicionales, nombres, correas y efectos reproductivos se mantienen una vez por individuo. Se conserva la cancelación del evento Pre y se reutiliza su transformación para la pasada de piel.
- El perfil de tiempo de dibujo incluye la nueva fase de anatomía. No se copian mallas ni se guarda un modelo por individuo; las referencias de las pasadas se limpian al terminar el frame y en descarga.

La regresión EGL reproduce la pérdida del interior dibujando primero una cubierta transparente que escribe profundidad; el orden corregido debe coincidir píxel a píxel con la referencia correcta. Incluye dos individuos, inversión del orden de envío y límites de contornos. Es una reproducción del fallo de capas en GPU, no una prueba interactiva del cliente completo del usuario.

## Ajuste solicitado de nutrición y reproducción de macroalgas

| Parámetro de macroalgas | Antes | Ahora |
|---|---:|---:|
| Tiempo de madurez, ticks de simulación | 6000 | 2800 |
| Ciclo reproductivo a idoneidad 1, ticks de simulación | 6000 | 2400 |
| Salud mínima para reproducirse | 0,70 | 0,55 |
| Energía mínima | 0,55 | 0,35 |
| Bienestar mínimo | 0,50 | 0,25 |
| Nutrientes para alcanzar el 50 % de aprovechamiento | 20 | 10 |
| Coste mineral por unidad de biomasa fotosintética | 0,20 | 0,15 |
| Biomasa pagada por propágulo | 0,125 | 0,125 |
| Tejido mínimo que conserva la colonia | 0,50 | 0,50 |

La tasa base de crecimiento no cambia. Con 10 unidades de minerales, la limitación nutricional pasa de 1/3 a 1/2; con 40 pasa de 2/3 a 4/5. El coste por biomasa baja un 25 %, equivalente a un 33,3 % más de biomasa por la misma cantidad de minerales cuando estos limitan la producción. La fijación externa implícita de carbono/agua sigue registrada en ProducerFlux; no se presenta como materia creada por reciclaje.

Las mejoras se aplican a macroalgas. Se mantienen los parámetros de corales, fitoplancton, zooplancton y fauna. Las algas siguen necesitando madurez, masa pagada, soporte, agua para liberar propágulos y un entorno adecuado. No producen biomasa por fotosíntesis en oscuridad total ni se elimina la competencia por recursos.

El periodo reproductivo se consulta desde la misma función para acumulación, liberación, ficha e inspector. La afinidad nutricional coincide en metabolismo, diagnóstico e idoneidad. Las partidas existentes conservan su progreso; su visualización se limita a 0–1 con el nuevo periodo. No se añade ni cambia ninguna clave de guardado. Los nuevos valores por defecto pueden configurarse por el mecanismo de tasas existente.

## Pruebas y límites

Ver TEST_RESULTS.md. La prueba controlada con oxígeno ventilado y 10 unidades de minerales mantenidas como frontera produjo el primer propágulo pagado a los 7580 ticks para los siete morphs, partiendo de una colonia con masa 1 y sin forzar madurez, reservas ni progreso. Es una condición de contorno explícita, no una promesa de esa frecuencia en cualquier ecosistema cerrado.

Se actualiza únicamente la expectativa numérica de `ProducerRebalanceTest.macroalgaeUsesOwnRateAndCost` para el cambio de afinidad y coste solicitado. Se mantienen las aserciones exactas y las pruebas de conservación; no se deshabilitan casos ni se relajan tolerancias.

Pendiente de confirmación: reproducir el vídeo con un cliente interactivo y la instalación exacta del usuario. No se ha abierto ni modificado El Kariba. No se afirma una medición de FPS de su equipo.
