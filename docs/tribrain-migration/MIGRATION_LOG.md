# Registro de migración

## Base y auditoría

- Recuperado el source de 6b8b5e1, 11.033 blobs idénticos; respaldo verificado después de reinicio.
- CP00 documental a0a8a28 y CP01a edc7090 preservados en GitHub.
- Inventario: 44 Morph y 5 representaciones auxiliares; descubrimiento dinámico aún en validación.
- Auditoría ampliada a escenas, daño directo y ruta específica de barnacles.
- Contratos objetivo documentados en AI_ARCHITECTURE y SALIENT_MEMORY_SPEC.

## Primer contrato de perfiles (CP02a implementado y validado por unitarios)

BrainProfile debe ser inmutable, validar dominio [0,1] y derivar pesos según la curva canónica.
BrainProfiles define explícitamente los tipos actuales en Shores, sin fallback silencioso para nuevos tipos.
Todos los valores .50 son provisionales porque no se ha recuperado una calibración canónica distinta.
La implementación inicial no escribe Consciousness en NBT ni altera UtilityEngine, tasas o efectores.
Los perfiles se conectarán al contexto compartido en la fase de integración; no representan una
migración parcial de algunas especies ni una segunda autoridad de selección.

## Próximo trabajo

Completar descubrimiento de rutas/etapas dinámicas y GameTests de partida; contratos de urgencia,
ejecución y contexto, con pruebas. Integrar por familias técnicas y retirar autoridad antigua solo
tras demostrar cobertura global, conservación de consecuencias y compatibilidad de guardados.

Implementado y probado en b37b75e: BrainProfile/BrainProfiles y sus presets explícitos.
Pruebas de dominio, curva, registro real y tipo desconocido correctas. Continúa pendiente
conectar perfiles al contexto/árbitro; no se afirma que cambien ya la conducta.

## CP02b — contratos implementados

Añadidos DecisionContext, InstinctSignals, ActionArbiter, BrainPipeline y ActionExecution
en Biology, con 32 pruebas nuevas. BrainProfile admite curva configurable manteniendo
la referencia por defecto y sus invariantes. UtilityEngine/GoalExecution se reutilizan.
La captura desde cuerpos, conexión de recuerdos existentes, persistencia y reemplazo de
autoridad se realizarán en CP03/CP04: ningún organismo usa aún un segundo selector.

## CP03a — primera conexión de captura

Conectado BiologicalInputs al registro existente y al aprendizaje opcional, sin añadir
selector ni memoria. Mapa de rutas/etapas en DECISION_CAPTURE_MAP.md; CSV distingue captura
común de migración de los tres sistemas. Siete regresiones nuevas; validación completa pendiente.
Los motores, consumos, reproducción, assets, genética y esquema NBT no se modifican.

CP03a validado y revalidado tras mantenimiento: 1737 normales correctos, 16 focalizados
con un fallo conocido y 617 completos con 37 fallos abiertos. Dos nombres nuevos pasan
los controles aislados con código actual y previo; no se atribuye una corrección ni ausencia
de regresiones. Ver CURRENT_* y TEST_RESULTS; los tres sistemas todavía no gobiernan cuerpos.

## CP03b — ejecución conectada

AnimalBrain posee ActionExecution y conserva un único GoalExecution. Las ramas de alimentación,
crecimiento/acciones de cnidarios y barnacles, alimentación de esponja y caza de gaviota pasan
al callback protegido. Escenas suspenden tareas y las retiran al acabar. Se conservan todos los
cálculos biológicos y pagos committed existentes. Identidad monotónica, terminalidad y último
ciclo ejecutado persisten como metadatos opcionales compatibles con DecisionPipeline Version=1.
No se reanudan rutas suspendidas sin nueva selección tras recarga.

22 unitarios nuevos cubren deduplicación, suspensión, revalidación, errores, identidad/NBT y
atribución: un resultado antiguo no completa un compromiso nuevo con igual acción/objetivo.
La vista inmutable Result se reutiliza cuando su estado no cambia, evitando crearla en cada
lectura de control. No se atribuye mejora de CPU/FPS no medida. Cuatro GameTests nuevos pasan,
incluida una matriz de 33 tipos de cuerpo. BrainPipeline/ActionArbiter siguen pendientes.

## CP03c: repertorio defensivo verificado

Código f3354595f75e812773abe154645141a13cbece5c.1780 normales aprobados
(1570 ejecutados,210 reutilizados), cinco módulos y6383 recursos/data idénticos.
Focalizados5/6 a100TPS: los dos enterramientos defensivos y los tres casos CP03c
pasan. Sigue fallando la expectativa histórica EMERGE con comida local disponible.
No cambia ningún assert histórico. Última completa17ebd00:587/624,37 fallos,
con nombres distintos de CP03b. No atribuir el total completo a f335459.
El paquete nuevo no se pudo guardar por library_storage_limit_exceeded; source
y resultados se conservan en la rama. No se cierra CP03 ni migración global.

Controles físicos de la elección enterrada:2/2 con genética aleatoria(58fab902),
2/2 repetidos con genoma baseline(b027e7a). Consumo finito y pago de hambre/reserva
comprobados; salida física completa al faltar alimento local. Caso histórico sin
modificar sigue fallando en la ronda3 de58fab902. No se declara aprobado ni se
retoca la fisiología para cambiar ese resultado. Los33 registros reales usan árbitro;
CP03d(memoria), CP04(rutas restantes) y CP05(diag/rendimiento) siguen pendientes.
