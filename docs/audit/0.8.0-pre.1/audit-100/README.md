# Seguimiento del adjunto de 100 propuestas — lote 1

Base: `541efbe92c900fb1f6fc7b6e6a34265ef8d091a2`. Este lote conserva los arreglos de la auditoría anterior de 227 observaciones.

`CASOS.csv` distingue los identificadores `TXT100` del adjunto de los `TAR-AUD` del PDF anterior. Son hipótesis para contrastar, no cien bugs demostrados. Ocho entradas reciben una corrección, cuatro quedan parcialmente atendidas y tres ya estaban cubiertas. La mayoría sigue pendiente; no se presenta una auditoría completa cerrada.

## Cambios de producción

- **005, 008–010:** `ShellResourceDocument` comparte validación entre geometría y soportes: objeto/array, tipo de cada vóxel y cuatro vectores de tres valores finitos. Los errores incluyen recurso, índice y campo. La falta del recurso de soportes tiene un diagnóstico explícito. No cambia transformaciones ni índices.
- **006 y 011, parcialmente:** se valida igual número de filas de soportes/geometría y se compara toda geometría empaquetada con el lector anterior. No se centraliza todavía el transformador visual de `BivalveAssemblyMotion`; esa comparación visual completa sigue abierta.
- **007:** una perforación no puede comenzar sobre una perla, incluido el retorno temprano. La selección normal de superficie no cambia.
- **013–014:** `LegacyShellScale` valida recuentos no negativos enteros, rechaza total cero y suma en `long` para evitar overflow. Es conversión de crédito histórico, **no escala visual del modelo**. Las proporciones ordinarias conservan exactamente la fórmula anterior y el caso sin metadatos sigue devolviendo uno.
- **086:** la metadata de sockets de cadáveres se valida completamente antes de publicarla. Ante entrada inválida se conserva la última lista válida y se registra un diagnóstico una vez por valor recibido. IDs, puntos, normales y clearance válidos quedan iguales. Los tests cubren el parser; falta prueba de entidad cliente completa ante paquetes malformados.
- **092, parcialmente:** se eliminan envíos fragmentados pendientes al desconectar un jugador y detener el servidor. No se borran los handlers de selección registrados por el mod. Prueba de limpieza idempotente que conserva la cola de otro jugador. No se modifica el protocolo, presupuesto de cuatro fragmentos por tick ni datos ecológicos.

## Observaciones que no justifican el cambio sugerido automáticamente

**091: no se ha probado pérdida de actualización en el consumidor actual.** `InspectorNetwork.sendVolume` consulta `OverlayNetwork.ready` antes de construir la siguiente instantánea. Así no adelanta la base delta cuando el transporte sigue ocupado. El método público `send` sí rechaza una llamada directa estando ocupado: revisar extensiones externas sigue pendiente. Conservar únicamente el último delta podría omitir cambios intermedios o descartar la geometría completa requerida para decodificarlo. No se implanta esa política sin pruebas de secuencias y latencia.

**051–053:** cada caché de clima posee su `CloudMeshPlan` final y su propia `CloudGpuMesh`; el array de parámetros no crece en ese camino. El UBO de 195 slots coincide con el shader de 780 vec4 y el máximo geométrico vigente (194 nubes más canopy). El crecimiento hipotético requiere antes cambiar ese contrato y probar la GPU.

**019:** el lector de máscara cnidaria lanza `IllegalStateException`; no convierte el error en una ocupación vacía. **071:** `sample` inicializa cuatro cohortes si no hay ninguna antes de usar `getLast`. No se modifican genética ni comportamiento basándose en estos supuestos.

## Validación y límites

Java 21.0.2, Gradle 8.12, NeoForge 21.1.249. Diez tests JUnit nuevos: esquema de geometría, coordenadas/índices empaquetados, perforación, conversión histórica, sockets y limpieza de transporte. La geometría anterior se conserva solo como referencia en test, excluida del JAR.

La primera batería detectó un error de fixture nuevo: el directorio de shell_growth contiene dos informes JSON sin geometría. Se distinguen explícitamente esos dos informes por nombre; no se ignoran errores de lectura de geometrías ni se relajan comparaciones. Después pasa la batería normal (1.682 ejecutadas, cero fallos; 36 pruebas OpenGL pendientes). La compilación final con revisión identificable se registra en `VALIDACION.json`.

No se ha ejecutado cliente ni GameTest ecológico en este lote. No se atribuye mejora de FPS ni se cierra el parpadeo del baby snail. Los fallos de integración anteriores continúan abiertos. No se abre ni modifica El Kariba; assets, animaciones, genética, formato de guardado y constantes físicas se conservan.

La matriz mantiene abiertas las propuestas de reescritura, profiling GPU, render transparente, genética, política de caché negativa y evolución del protocolo. Los resultados de unidades no sustituyen esas comprobaciones.
