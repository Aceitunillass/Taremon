# Taremon Shores 0.8.0-pre.1 — changelog técnico

Prerelease, no versión estable. Base exacta: `Taremon_0.7.9.7_OPT_SNAIL_LAYERS_ALGAE2_SOURCE.zip`, SHA-256 `b520dbe280a7fe0c2e3a2c1b8739fed8a80c6af53cda7f43f4ccd85eaca5a966`.

## Correcciones y optimización

- Macroalgas: reutilización del conjunto de celdas seleccionadas al conservar las páginas residentes. Elimina `List.contains` cuadrático; mantiene miembros, orden de emisión, atributos de vértices, materiales y culling.
- Mareas tras recarga: `OceanClient.resourcesReloaded` retira buffers GPU conservando las máscaras y muestras incrementales. Una recarga de recursos no equivale a descargar el mundo.
- Red oceánica: invalidación de las bases de sincronización al entrar/salir, cambiar dimensión, retirar un Anchor y descargar el nivel. Impide reutilizar el estado «ya enviado» de otra sesión.
- Cola gráfica: continúa con las demás liberaciones si una falla, y después propaga la excepción original con las posteriores como excepciones suprimidas. No oculta errores.
- Cola gráfica: rechaza un cierre reentrante desde su propio callback, que antes podía entrar en un bucle sin avance.
- Fences de oleaje y nubes: `GL_WAIT_FAILED` genera un diagnóstico explícito, en vez de confundirse con una GPU ocupada. La consulta sigue siendo no bloqueante.
- Geometría de enterramiento: validación de vectores de tres coordenadas finitas. Los recursos malformados no introducen NaN en posiciones/profundidades. Los recursos válidos mantienen las mismas operaciones y resultados.
- Render de conchas: errores de recurso ausente, JSON malformado o coordenadas inválidas producen diagnóstico con ruta y una entrada vacía recuperable al recargar. No conserva una bisagra parcial.
- Cadáveres: publicación atómica del manifiesto de piezas. Una lectura fallida no deja un mapa parcial que la siguiente llamada pueda confundir con una carga correcta.
- Guía: progreso garantizado cuando un carácter es más ancho que toda la columna; respeta puntos de código Unicode y evita un salto de línea adicional por fragmentos vacíos.
- Ballenas: la búsqueda de aire completa una columna vertical antes de extenderse lateralmente, conservando el presupuesto de 512 candidatos y los mismos límites espaciales.
- Ballenas: los lugares respirados con éxito no se confunden con rutas fallidas. Los fallos reales siguen excluidos por la memoria existente.
- Ballenas: revalidación y conservación de una salida de aire útil, actualizando su altura con la marea, en vez de sustituirla en cada percepción e impedir completar el ascenso.
- Cnidarios: contrato explícito `renderBounds()`, con la misma inflación de una unidad ya usada por el renderer. La caja física no se amplía para satisfacer una prueba de presentación.

## Validación y mantenimiento

- Nuevas regresiones de recursos, publicación de manifiestos, Unicode, limpieza gráfica, fallos de fence y ciclo de sincronización.
- Nueva regresión real de Minecraft para persistencia de la salida respiratoria y exclusión de rutas fallidas.
- Migración documentada de GameTests con firmas antiguas, reloj de alimentación obsoleto y premisas incompatibles con la convivencia actual de frondas/cuerpos blandos.
- Escenario profundo de prueba dentro de la altura válida del mundo y de un Anchor 75³, en vez de colocar la ballena bajo el límite del mundo y fuera de su Anchor.
- El runner GameTest ejecuta todas las namespaces por defecto; el catálogo histórico incompleto deja de omitir pruebas silenciosamente.
- Tareas optativas `auditBenchmarks`, grabaciones JFR, comparador de invariantes y harness de cliente desechable. No forman parte del gameplay ni de los JAR de producción.
- Metadatos y documentación actuales. AnchorLib Core y Environment pasan a 2.0.11; Biology 2.3.11 y Psychology 2.0.2 conservan sus versiones de API. Los cinco binarios llevan la identidad de esta prerelease.

## Conservado

Modelos, texturas, UV, shaders, animaciones, escalas, fenotipos, genética, coeficientes fisiológicos, costes, velocidades, reservas, reproducción, celdas 3³, formatos NBT y registros. No hay controles de población nuevos. Las correcciones de respiración cambian la ejecución defectuosa de ese objetivo; no se presentan como equivalencia exacta de las trayectorias anteriores.

Los dos P0 originales ya estaban corregidos en el source recibido. Esta entrega verifica y amplía esas defensas; no atribuye de nuevo su corrección inicial a esta auditoría.

- A16 / P0: rechazar claves negativas antes de indexar la geometría. Evita que un centinela fuera del Anchor entre en el escáner espacial y aborte el servidor; conserva todos los índices de celdas válidas.
- A17 / P3: declarar el scope real de módulos en el runner GameTest conjunto, sin suprimir el control de dependencias.
- A18 / P2: resolver el JAR de recursos de Minecraft al ejecutar las pruebas, después de que NeoForm lo prepare, y diagnosticar explícitamente su ausencia. Evita un NPE en un build con caché recién creada.
- A19 / P0: eliminar el ciclo de inicialización enum/clase de Genome17 que podía hacer crashear la precarga de la guía en un cliente frío. Mismo helper, esquema, valores y NBT; Biology 2.3.11. Regresión de ambos órdenes con classloaders aislados y reproducción contra el JAR original.
