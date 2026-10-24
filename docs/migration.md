# Migración desde 0.1.9-r5

No cambian los identificadores de fauna, conchas físicas, Anchor, genes, cohortes, colonias, huevos ni cadáveres. Los modelos y texturas activos conservan sus rutas. La reorganización del source no altera el formato de guardado de esos sistemas.

## Contenido retirado

- Cell Inspector antiguo: se retiran su renderizador, envío de etiquetas, registro de contenido normal y entrada creativa. Se mantiene `taremon_shores:cell_inspector` como ítem inerte de compatibilidad para inventarios antiguos. El Fauna/Ecosystem Inspector actual permanece disponible.
- Decoraciones: `clam_shell`, `mussel_shell`, `mollusk_shell`, `sea_urchin`, `murex_shell`, `banded_dye_murex`, `spiny_dye_murex`, `dog_winkle_shell`. Se retiran sus modelos, texturas, drops, sustratos y entradas creativas. Se conservan identificadores mínimos de bloque/ítem para resolver registros guardados.
- Los bloques decorativos cargados se convierten en agua fuente si eran waterlogged, o aire si estaban secos. La operación se aplaza hasta un tick normal del servidor, visita sólo secciones cuyo palette contiene decoración y procesa como máximo dos chunks por tick. No fuerza la carga de chunks. Una segunda ejecución no cambia nada.
- Los ítems retirados ya almacenados quedan inertes, con un icono vanilla de barrera. No se borran inventarios automáticamente.

Las conchas que portan, hacen crecer, intercambian o manipulan los animales son entidades distintas. Conservan geometría, recursos, identidad y comportamiento.

Esta retirada es una conversión deliberada del contenido colocado: si deseas volver a una versión anterior con las decoraciones originales, restaura la copia del mundo previa a actualizar. Las comprobaciones se realizan sobre mundos de prueba, nunca sobre el guardado original del usuario.

## Anatomía y colocación

Ballenas, hagfish normal/abisal, forager fish y gaviotas tienen geometrías nativas mayores; sus hitboxes y contactos se actualizan al cargar. No cambia su identidad guardada. Los cuerpos costeros exportados incorporan su antiguo factor de ajuste en geometría/UV y mantienen escala de renderizado uno. Se restauran caras de bivalvos y ojos de prawn/stingray.

Los huevos de fauna móvil, gaviota, cnidarios, equinodermo de arrecife y esponja admiten colocación manual en aire/tierra/agua con espacio físico disponible. Esto no convierte el medio en habitable: la gravedad, desecación y búsqueda de agua siguen funcionando. Las introducciones de recursos de celda (plancton, detritos) y los organismos representados por el sistema de sustratos conservan sus contratos de celda.

Sustituye también AnchorLib Environment por 2.0.4: evita que los pases sin niebla del sol local, corona, cielo y nubes se dibujen desde agua real o virtual. La emisión abisal mantiene su pase y oclusión propios.

La concha adulta de urchin usa ahora un test hueco de un voxel y púas planas. Al cargar conchas antiguas de 2016 fragmentos, se normaliza el progreso y se trasladan las máscaras de daño/tejido mediante un mapa geométrico de índices; no se intenta cargar una máscara antigua fuera de los límites de la geometría nueva. La bisagra de la ostra conecta ambas valvas, conservando la separación de los fragmentos de perla. Los 33 mini huevos introducen crías/plánulas/propágulos con el ciclo de vida existente.
